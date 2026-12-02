package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.Classes.Util_Classes.TurnLimit;
import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.Classes.Curves.CatmullRom;

import java.awt.geom.Point2D;
import java.util.*;

/**
 * Plans a "Merge into two-way" (spec 2026-12-01-merge-parallel-one-ways): the two selected one-way
 * lanes are replaced by one two-way path along their midline, its nodes placed by
 * {@link AdaptiveSpacing} as Resample places them. Pure: the network is read, never changed.
 * <ul>
 *   <li>Ends (3.4): the merged path ends at the lanes' common end node; or, when the network
 *       already leads from the node one lane starts at to the node the other arrives at, at one of
 *       them; or else at one of them with the other merged into it.</li>
 *   <li>Inner anchors (3.5): junctions with a side road and nodes with a marker move onto the
 *       midline, at their projection; anchors closer than {@link #ANCHOR_MERGE} along it merge.</li>
 *   <li>The curve (3.3) is a centripetal Catmull–Rom spline through the end nodes, the anchors,
 *       a midpoint every {@link #MID_STEP} (none near the ends, so the curve eases into them) and
 *       the corners the two lanes share, where it is split.</li>
 * </ul>
 */
public final class LaneMerger {

    /**
     * The midline is averaged over this distance on each side (by arc length) before it is used:
     * the jitter of a recording leaves the raw midpoints a few decimetres off, and a junction
     * projected on them would sit off the curve, kink it and bunch the new nodes around it.
     */
    public static final double SMOOTHING = 3.0;
    /** Inner anchors closer than this along the midline become one node. */
    public static final double ANCHOR_MERGE = 1.0;
    /** The midline is kept as one midpoint every this many metres. */
    public static final double MID_STEP = 2.0;
    /** Near an end, midpoints within this distance of the end node are dropped, so the curve eases into it (2 x the gap). */
    public static final double BLEND = 2 * LaneMatcher.MAX_GAP;
    /** On short lanes the easing at each end takes at most this share of the midline, so the middle keeps its shape. */
    public static final double BLEND_SHARE = 0.25;
    /** A route between the two end nodes of one end, outside the lanes: at most this many links. */
    public static final int ROUTE_LINKS = 3;

    public static final String TWO_MARKERS = "merge_lanes_refuse_two_markers";
    public static final String FLAGS = "merge_lanes_refuse_flags";

    private LaneMerger() {}

    public static LaneMergePlan plan(Collection<MapNode> network, Collection<MapNode> selection, double maxSpacing,
                                     PathResampler.Terrain terrain, TurnLimit turnLimit) {
        PathWalk walk = new PathWalk(network);
        LaneSelection lanes = LaneSelection.of(walk, selection);
        if (lanes.refusalKey != null) return LaneMergePlan.refused(lanes.refusalKey, Collections.emptyMap());
        List<MapNode> a = lanes.lanes.get(0).nodes, b = lanes.lanes.get(1).nodes;

        Set<MapNode> selected = identitySet();
        selected.addAll(selection);
        boolean secondary = false;
        Integer rest = null;
        for (List<MapNode> lane : Arrays.asList(a, b)) {
            for (MapNode n : lane) {
                if (!selected.contains(n) || n.flag >= MapNode.NODE_FLAG_SPECIAL_NODE) continue;
                secondary |= MapNode.isSubprio(n.flag);
                int r = n.flag & ~MapNode.NODE_FLAG_SUBPRIO;
                if (rest == null) rest = r;
                else if (rest != r) return LaneMergePlan.refused(FLAGS, Collections.emptyMap());
            }
        }
        int flag = (rest == null ? MapNode.NODE_FLAG_REGULAR : rest) | (secondary ? MapNode.NODE_FLAG_SUBPRIO : 0);

        LaneMatcher.Match match = LaneMatcher.match(a, b, terrain);
        if (match.refusalKey != null) {
            Map<String, String> args = new HashMap<>();
            args.put("{gap}", String.format(Locale.ROOT, "%.1f", match.gap));
            args.put("{length}", String.format(Locale.ROOT, "%.0f", match.length));
            args.put("{lane}", String.valueOf(match.lane));
            return LaneMergePlan.refused(match.refusalKey, args);
        }
        return new Planner(walk, lanes, a, b, match, terrain, maxSpacing, turnLimit, flag).plan();
    }

    private static final class Knot {
        final double s, x, y, z;
        final boolean ground;
        final MapNode node;
        final boolean corner;

        Knot(double s, double x, double y, double z, boolean ground, MapNode node, boolean corner) {
            this.s = s;
            this.x = x;
            this.y = y;
            this.z = z;
            this.ground = ground;
            this.node = node;
            this.corner = corner;
        }

        Point2D pt() { return new Point2D.Double(x, z); }

        double[] xyz() { return new double[]{x, y, z}; }
    }

    private static final class Planner {
        final PathWalk walk;
        final LaneSelection lanes;
        final List<MapNode> a, b;
        final LaneMatcher.Match match;
        final PathResampler.Terrain terrain;
        final double maxSpacing;
        final TurnLimit turnLimit;
        final int flag;
        final Set<MapNode> laneNodes = identitySet();
        final Map<MapNode, Set<MapNode>> laneLinks = new IdentityHashMap<>();
        final List<double[]> mids;
        final double[] cum;
        final List<MapNode[]> merges = new ArrayList<>();
        // kept end nodes that move halfway between the two end nodes: dead ends no road holds in place
        final Map<MapNode, double[]> endMoves = new LinkedHashMap<>();
        int endsMerged;

        Planner(PathWalk walk, LaneSelection lanes, List<MapNode> a, List<MapNode> b, LaneMatcher.Match match,
                PathResampler.Terrain terrain, double maxSpacing, TurnLimit turnLimit, int flag) {
            this.walk = walk;
            this.lanes = lanes;
            this.a = a;
            this.b = b;
            this.match = match;
            this.terrain = terrain;
            this.maxSpacing = maxSpacing;
            this.turnLimit = turnLimit;
            this.flag = flag;
            laneNodes.addAll(a);
            laneNodes.addAll(b);
            for (List<MapNode> lane : Arrays.asList(a, b)) {
                for (int i = 0; i + 1 < lane.size(); i++) laneLinks.computeIfAbsent(lane.get(i), k -> identitySet()).add(lane.get(i + 1));
            }
            mids = smooth(match.midpoints());
            cum = arc(mids);
        }

        // each midpoint replaced by the mean of the midpoints within SMOOTHING of it along the midline
        private static List<double[]> smooth(List<double[]> raw) {
            int n = raw.size();
            double[] c = arc(raw);
            double[][] sum = new double[n + 1][3];
            for (int i = 0; i < n; i++) for (int k = 0; k < 3; k++) sum[i + 1][k] = sum[i][k] + raw.get(i)[k];
            List<double[]> out = new ArrayList<>(n);
            int lo = 0, hi = 0;
            for (int i = 0; i < n; i++) {
                while (c[i] - c[lo] > SMOOTHING) lo++;
                while (hi + 1 < n && c[hi + 1] - c[i] <= SMOOTHING) hi++;
                // the window shrinks to stay centred near the ends, so the ends do not move inwards
                int half = Math.min(i - lo, hi - i), from = i - half, to = i + half, count = to - from + 1;
                double[] m = new double[3];
                for (int k = 0; k < 3; k++) m[k] = (sum[to + 1][k] - sum[from][k]) / count;
                out.add(m);
            }
            return out;
        }

        private static double[] arc(List<double[]> points) {
            double[] c = new double[points.size()];
            for (int i = 1; i < points.size(); i++) {
                c[i] = c[i - 1] + Math.hypot(points.get(i)[0] - points.get(i - 1)[0], points.get(i)[2] - points.get(i - 1)[2]);
            }
            return c;
        }

        LaneMergePlan plan() {
            MapNode startKeeper = end(a.get(0), b.get(b.size() - 1), a.get(0));
            MapNode endKeeper = end(b.get(0), a.get(a.size() - 1), a.get(a.size() - 1));
            if (startKeeper == null || endKeeper == null) return LaneMergePlan.refused(TWO_MARKERS, Collections.emptyMap());

            // inner anchors, projected on the midline, grouped when they face each other
            List<Object[]> projected = new ArrayList<>();
            Set<MapNode> seen = identitySet();
            for (List<MapNode> lane : Arrays.asList(a, b)) {
                for (int i = 1; i + 1 < lane.size(); i++) {
                    MapNode n = lane.get(i);
                    if (!isAnchor(lane, i) || !seen.add(n)) continue;
                    projected.add(new Object[]{n, project(n.x, n.z)});
                }
            }
            projected.sort(Comparator.comparingDouble(o -> ((double[]) o[1])[3]));
            List<Knot> knots = new ArrayList<>();
            Set<MapNode> anchors = identitySet();
            Map<MapNode, double[]> moves = new LinkedHashMap<>();
            List<Knot> anchorKnots = new ArrayList<>();
            int groups = 0;
            for (int i = 0; i < projected.size(); ) {
                int j = i + 1;
                while (j < projected.size() && ((double[]) projected.get(j)[1])[3] - ((double[]) projected.get(j - 1)[1])[3] < ANCHOR_MERGE) j++;
                List<MapNode> group = new ArrayList<>();
                for (int k = i; k < j; k++) group.add((MapNode) projected.get(k)[0]);
                MapNode keeper = keeper(group, group.get(0));
                if (keeper == null) return LaneMergePlan.refused(TWO_MARKERS, Collections.emptyMap());
                double[] at = null;
                for (int k = i; k < j; k++) if (projected.get(k)[0] == keeper) at = (double[]) projected.get(k)[1];
                for (MapNode n : group) if (n != keeper) merges.add(new MapNode[]{n, keeper});
                anchors.addAll(group);
                // placed on the curve below, once the midpoints are known
                anchorKnots.add(new Knot(at[3], at[0], at[1], at[2], at[4] > 0, keeper, false));
                groups++;
                i = j;
            }

            // corners both lanes share, facing each other
            List<Knot> corners = new ArrayList<>();
            for (MapNode ca : corners(a)) {
                if (anchors.contains(ca)) continue;
                MapNode best = null;
                double bestD = LaneMatcher.MAX_GAP;
                for (MapNode cb : corners(b)) {
                    double d = Math.hypot(ca.x - cb.x, ca.z - cb.z);
                    if (!anchors.contains(cb) && d <= bestD) {
                        bestD = d;
                        best = cb;
                    }
                }
                if (best == null) continue;
                double x = (ca.x + best.x) / 2, z = (ca.z + best.z) / 2;
                double[] at = project(x, z);
                boolean near = false;
                for (Knot k : anchorKnots) near |= Math.abs(k.s - at[3]) < ANCHOR_MERGE;
                for (Knot k : corners) near |= Math.abs(k.s - at[3]) < ANCHOR_MERGE;
                if (near) continue;
                boolean ground = onGround(ca) && onGround(best);
                corners.add(new Knot(at[3], x, height(x, z, (ca.y + best.y) / 2, ground), z, ground, null, true));
            }
            knots.addAll(corners);

            // the midline, one point every MID_STEP, none near the end nodes or corners
            // the easing at each end: 2 x the gap, but never more than a quarter of a short midline,
            // else every midpoint would be dropped and the path would be the chord between the end nodes
            double blend = Math.min(BLEND, BLEND_SHARE * cum[cum.length - 1]);
            Knot startAt = endKnot(0, startKeeper), endAt = endKnot(0, endKeeper);
            double next = 0;
            for (int i = 0; i < mids.size(); i++) {
                if (cum[i] < next) continue;
                next = cum[i] + MID_STEP;
                double[] m = mids.get(i);
                if (Math.hypot(m[0] - startAt.x, m[2] - startAt.z) < blend) continue;
                if (Math.hypot(m[0] - endAt.x, m[2] - endAt.z) < blend) continue;
                boolean near = false;
                for (Knot k : corners) if (Math.abs(k.s - cum[i]) < Math.max(MID_STEP, match.width(i))) near = true;
                if (near) continue;
                knots.add(new Knot(cum[i], m[0], height(m[0], m[2], m[1], match.onGround(i)), m[2], match.onGround(i), null, false));
            }
            // never a bare chord between the two end nodes: the middle of the midline stays on the curve
            boolean anyMid = false;
            for (Knot k : knots) anyMid |= k.node == null && !k.corner;
            if (!anyMid && corners.isEmpty() && anchorKnots.isEmpty()) {
                int i = 0;
                while (i + 1 < mids.size() && cum[i] < cum[cum.length - 1] / 2) i++;
                double[] m = mids.get(i);
                knots.add(new Knot(cum[i], m[0], height(m[0], m[2], m[1], match.onGround(i)), m[2], match.onGround(i), null, false));
            }
            knots.sort(Comparator.comparingDouble(k -> k.s));
            knots.add(0, endKnot(Double.NEGATIVE_INFINITY, startKeeper));
            knots.add(endKnot(Double.POSITIVE_INFINITY, endKeeper));
            moves.putAll(endMoves);

            // each inner anchor goes onto the curve the path follows without it, so it adds no kink
            // there; the midpoints a step around it make way for it
            List<Point2D> curve = dense(knots);
            for (Knot k : anchorKnots) {
                Point2D on = nearest(curve, k.x, k.z);
                double y = height(on.getX(), on.getY(), k.y, k.ground);
                moves.put(k.node, new double[]{on.getX(), y, on.getY()});
                knots.removeIf(m -> m.node == null && !m.corner && Math.abs(m.s - k.s) < MID_STEP);
                knots.add(new Knot(k.s, on.getX(), y, on.getY(), k.ground, k.node, false));
            }
            knots.sort(Comparator.comparingDouble(k -> k.s));

            List<LaneMergePlan.Span> spans = spans(knots, startKeeper, endKeeper);

            Set<MapNode> kept = identitySet();
            kept.add(a.get(0));
            kept.add(a.get(a.size() - 1));
            kept.add(b.get(0));
            kept.add(b.get(b.size() - 1));
            kept.addAll(anchors);
            List<MapNode> removed = new ArrayList<>();
            Set<MapNode> once = identitySet();
            for (List<MapNode> lane : Arrays.asList(a, b)) {
                for (MapNode n : lane) if (!kept.contains(n) && once.add(n)) removed.add(n);
            }
            List<MapNode[]> unlinks = new ArrayList<>();
            for (List<MapNode> lane : Arrays.asList(a, b)) {
                for (int i = 0; i + 1 < lane.size(); i++) unlinks.add(new MapNode[]{lane.get(i), lane.get(i + 1)});
            }
            return LaneMergePlan.of(Arrays.asList(a, b), spans, removed, moves, merges, unlinks, flag, groups, endsMerged);
        }

        // one end (3.4): `in` is where traffic entered the lanes, `out` where it left them; the kept node, null when two markers would merge
        private MapNode end(MapNode in, MapNode out, MapNode fromA) {
            if (in == out) return in;
            MapNode keeper = keeper(Arrays.asList(in, out), fromA);
            if (keeper == null) return null;
            if (route(in, out)) return keeper;
            merges.add(new MapNode[]{keeper == in ? out : in, keeper});
            endsMerged++;
            // two dead ends: no road leaves either, so the kept one moves halfway, where the midline
            // starts, instead of pulling the path towards one lane
            if (!keeper.hasMapMarker() && onlyLanes(in) && onlyLanes(out)) {
                endMoves.put(keeper, new double[]{(in.x + out.x) / 2, (in.y + out.y) / 2, (in.z + out.z) / 2});
            }
            return keeper;
        }

        private boolean onlyLanes(MapNode n) {
            for (MapNode o : walk.neighbours(n)) if (!laneNodes.contains(o)) return false;
            return true;
        }

        // the node a group keeps: the one with a marker, else the one with most neighbours, else `preferred`; null for two markers
        private MapNode keeper(List<MapNode> group, MapNode preferred) {
            MapNode marked = null;
            for (MapNode n : group) {
                if (!n.hasMapMarker()) continue;
                if (marked != null) return null;
                marked = n;
            }
            if (marked != null) return marked;
            MapNode best = preferred;
            for (MapNode n : group) if (walk.neighbours(n).size() > walk.neighbours(best).size()) best = n;
            return best;
        }

        // the curve through the knots, sampled finely, as a polyline
        private List<Point2D> dense(List<Knot> knots) {
            List<Point2D> points = new ArrayList<>(knots.size());
            for (Knot k : knots) points.add(k.pt());
            List<Point2D> out = new ArrayList<>();
            if (points.size() < 2) return points;
            CatmullRom spline = new CatmullRom(points, CatmullRom.reflect(points.get(0), points.get(1)),
                    CatmullRom.reflect(points.get(points.size() - 1), points.get(points.size() - 2)));
            for (int seg = 0; seg < spline.segments(); seg++) {
                for (int i = 0; i < 32; i++) out.add(spline.at(seg, i / 32.0));
            }
            out.add(points.get(points.size() - 1));
            return out;
        }

        private static Point2D nearest(List<Point2D> polyline, double x, double z) {
            double best = Double.MAX_VALUE;
            Point2D at = polyline.get(0);
            for (int i = 0; i + 1 < polyline.size(); i++) {
                Point2D p = polyline.get(i), q = polyline.get(i + 1);
                double dx = q.getX() - p.getX(), dz = q.getY() - p.getY(), l2 = dx * dx + dz * dz;
                double t = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - p.getX()) * dx + (z - p.getY()) * dz) / l2));
                double fx = p.getX() + t * dx, fz = p.getY() + t * dz, d = Math.hypot(x - fx, z - fz);
                if (d < best) {
                    best = d;
                    at = new Point2D.Double(fx, fz);
                }
            }
            return at;
        }

        // an end node's knot, at its new place when it moves
        private Knot endKnot(double s, MapNode n) {
            double[] at = endMoves.get(n);
            if (at == null) return new Knot(s, n.x, n.y, n.z, onGround(n), n, false);
            return new Knot(s, at[0], at[1], at[2], false, n, false);
        }

        // a drive from `from` to `to` outside the lanes, at most ROUTE_LINKS links and twice the gap long
        private boolean route(MapNode from, MapNode to) {
            Deque<Object[]> queue = new ArrayDeque<>();
            queue.add(new Object[]{from, 0, 0.0});
            Map<MapNode, Double> best = new IdentityHashMap<>();
            best.put(from, 0.0);
            while (!queue.isEmpty()) {
                Object[] e = queue.poll();
                MapNode u = (MapNode) e[0];
                int links = (Integer) e[1];
                double length = (Double) e[2];
                if (links >= ROUTE_LINKS) continue;
                for (MapNode v : u.outgoing) {
                    if (laneLinks.getOrDefault(u, Collections.emptySet()).contains(v)) continue;
                    if (laneNodes.contains(v) && v != to) continue;
                    double d = length + Math.hypot(v.x - u.x, v.z - u.z);
                    if (d > LaneMatcher.MAX_TAIL) continue;
                    if (v == to) return true;
                    Double seenLength = best.get(v);
                    if (seenLength != null && seenLength <= d) continue;
                    best.put(v, d);
                    queue.add(new Object[]{v, links + 1, d});
                }
            }
            return false;
        }

        private boolean isAnchor(List<MapNode> lane, int i) {
            MapNode n = lane.get(i);
            if (n.hasMapMarker()) return true;
            for (LaneSelection.Lane l : lanes.lanes) if (l.crossed.contains(n)) return true;
            for (MapNode o : walk.neighbours(n)) if (o != lane.get(i - 1) && o != lane.get(i + 1)) return true;
            return false;
        }

        private List<MapNode> corners(List<MapNode> lane) {
            List<MapNode> c = new ArrayList<>();
            for (int i = 1; i + 1 < lane.size(); i++) {
                MapNode p = lane.get(i - 1), n = lane.get(i), q = lane.get(i + 1);
                if (AdaptiveSpacing.turnDegrees(pt(p), pt(n), pt(q)) >= PathResampler.CORNER_DEGREES) c.add(n);
            }
            return c;
        }

        // the closest point of the midline: {x, y, z, s along the midline, 1 when both lanes lie on the ground there}
        private double[] project(double x, double z) {
            double best = Double.MAX_VALUE;
            double[] at = null;
            for (int i = 0; i + 1 < mids.size(); i++) {
                double[] p = mids.get(i), q = mids.get(i + 1);
                double dx = q[0] - p[0], dz = q[2] - p[2], len2 = dx * dx + dz * dz;
                double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - p[0]) * dx + (z - p[2]) * dz) / len2));
                double fx = p[0] + t * dx, fz = p[2] + t * dz, d = Math.hypot(x - fx, z - fz);
                if (d < best) {
                    best = d;
                    boolean ground = match.onGround(i) && match.onGround(i + 1);
                    at = new double[]{fx, p[1] + t * (q[1] - p[1]), fz, cum[i] + t * (cum[i + 1] - cum[i]), ground ? 1 : 0};
                }
            }
            if (at == null) {
                double[] p = mids.get(0);
                at = new double[]{p[0], p[1], p[2], 0, match.onGround(0) ? 1 : 0};
            }
            return at;
        }

        // the terrain where both lanes lay on it, else the lanes' mean height
        private double height(double x, double z, double lanes, boolean ground) {
            if (terrain != null && ground) {
                double g = terrain.heightAt(x, z);
                if (!Double.isNaN(g)) return g;
            }
            return lanes;
        }

        private boolean onGround(MapNode n) {
            if (terrain == null) return false;
            double g = terrain.heightAt(n.x, n.z);
            return !Double.isNaN(g) && Math.abs(n.y - g) <= PathResampler.GROUND_TOLERANCE;
        }

        private List<LaneMergePlan.Span> spans(List<Knot> knots, MapNode startKeeper, MapNode endKeeper) {
            int last = knots.size() - 1;
            // spline pieces, split at the corners
            List<Integer> breaks = new ArrayList<>();
            breaks.add(0);
            for (int i = 1; i < last; i++) if (knots.get(i).corner) breaks.add(i);
            breaks.add(last);
            List<CatmullRom> pieces = new ArrayList<>();
            for (int p = 0; p + 1 < breaks.size(); p++) {
                int from = breaks.get(p), to = breaks.get(p + 1);
                List<Point2D> points = new ArrayList<>();
                for (int i = from; i <= to; i++) points.add(knots.get(i).pt());
                // a moved end has no road beyond it: its tangent comes from the path itself
                Point2D before = from == 0 && !endMoves.containsKey(startKeeper) ? SpanSampler.outerRoad(walk, startKeeper, points.get(1), laneNodes)
                        : CatmullRom.reflect(points.get(0), points.get(1));
                Point2D after = to == last && !endMoves.containsKey(endKeeper) ? SpanSampler.outerRoad(walk, endKeeper, points.get(points.size() - 2), laneNodes)
                        : CatmullRom.reflect(points.get(points.size() - 1), points.get(points.size() - 2));
                pieces.add(new CatmullRom(points, before, after));
            }
            List<LaneMergePlan.Span> spans = new ArrayList<>();
            int u = 0;
            for (int v = 1; v <= last; v++) {
                if (knots.get(v).node == null) continue;
                List<double[]> created = new ArrayList<>();
                int x = u;
                while (x < v) {
                    int p = 0;
                    while (breaks.get(p + 1) <= x) p++;
                    int p0 = breaks.get(p), y = Math.min(v, breaks.get(p + 1));
                    AdaptiveSpacing.Path path = pieces.get(p).span(x - p0, y - p0);
                    int links = y - x, per = SpanSampler.samplesPerLink(links);
                    int minSegments = knots.get(u).node == knots.get(v).node && links == v - u ? 3 : 1;
                    List<Point2D> points = AdaptiveSpacing.intermediates(path, maxSpacing, minSegments, per * links, turnLimit);
                    created.addAll(heights(path, points, knots, x, links, per));
                    if (y < v) created.add(knots.get(y).xyz());
                    x = y;
                }
                Knot first = knots.get(u), lastKnot = knots.get(v);
                spans.add(new LaneMergePlan.Span(first.node, first.xyz(), lastKnot.node, lastKnot.xyz(), created));
                u = v;
            }
            return spans;
        }

        // each new point's height, interpolated by arc length between the knots around it (the terrain where both lay on it)
        private List<double[]> heights(AdaptiveSpacing.Path path, List<Point2D> points, List<Knot> knots, int s, int links, int per) {
            int samples = per * links;
            double[] xs = new double[samples + 1], zs = new double[samples + 1], c = new double[samples + 1];
            for (int i = 0; i <= samples; i++) {
                Point2D q = path.at(i / (double) samples);
                xs[i] = q.getX();
                zs[i] = q.getY();
                if (i > 0) c[i] = c[i - 1] + Math.hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1]);
            }
            List<double[]> created = new ArrayList<>(points.size());
            int j = 0;
            for (Point2D q : points) {
                double reach = c[j] + 2 * maxSpacing + 1, bestD = Double.MAX_VALUE;
                int best = j;
                for (int i = j; i <= samples && c[i] <= reach; i++) {
                    double d = Math.hypot(xs[i] - q.getX(), zs[i] - q.getY());
                    if (d < bestD) {
                        bestD = d;
                        best = i;
                    }
                }
                j = best;
                int link = Math.min(links - 1, best / per);
                Knot k1 = knots.get(s + link), k2 = knots.get(s + link + 1);
                double c0 = c[link * per], c1 = c[(link + 1) * per];
                double f = c1 > c0 ? (c[best] - c0) / (c1 - c0) : 0;
                double y = height(q.getX(), q.getY(), k1.y + f * (k2.y - k1.y), k1.ground && k2.ground);
                created.add(new double[]{q.getX(), y, q.getY()});
            }
            return created;
        }
    }

    private static Point2D pt(MapNode n) { return new Point2D.Double(n.x, n.z); }

    private static Set<MapNode> identitySet() { return Collections.newSetFromMap(new IdentityHashMap<>()); }
}
