package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.Classes.Curves.CatmullRom;

import java.awt.geom.Point2D;
import java.util.*;

/**
 * Plans the resample of the selected paths (spec 2026-12-01-resample-path, section 3): the nodes
 * with a role stay (anchors), and the nodes between two anchors are replaced by new ones placed by
 * {@link AdaptiveSpacing} on a centripetal Catmull–Rom curve through the old nodes. Pure: the
 * network is read, never changed.
 * <p>
 * A node is an anchor when it ends its path (junction, dead end), carries a marker, has a flag
 * different from a neighbour on the path, sits where the link type or direction changes, turns by
 * {@link #CORNER_DEGREES} or more (a corner: the curve is split there), or bounds the selection.
 * A loop with no such node keeps its first one.
 */
public final class PathResampler {

    /** An old node turning at least this much keeps its corner. */
    public static final double CORNER_DEGREES = 45;
    /** A road beyond a path end within this angle of the path sets the curve's tangent there. */
    public static final double ROAD_DEGREES = 30;
    /** Old nodes within this height of the heightmap lie on the ground. */
    public static final double GROUND_TOLERANCE = 0.3;
    /** Arc-length samples per old link, at least (AdaptiveSpacing's default is the floor of a span). */
    static final int SAMPLES_PER_LINK = 64;

    /** The terrain height at a world position; NaN where it is unknown. */
    public interface Terrain {
        double heightAt(double x, double z);
    }

    private PathResampler() {}

    /**
     * @param terrain the heightmap, or null without one
     */
    public static ResamplePlan plan(Collection<MapNode> network, Collection<MapNode> selection, double maxSpacing, Terrain terrain) {
        return plan(network, selection, maxSpacing, terrain, AdaptiveSpacing.MAX_TURN_DEGREES);
    }

    /**
     * As {@link #plan(Collection, Collection, double, Terrain)}, keeping every new turn under
     * {@code maxTurnDegrees} (the Target speed setting, see {@link AutoDriveEditor.Classes.Util_Classes.TargetSpeed}).
     */
    public static ResamplePlan plan(Collection<MapNode> network, Collection<MapNode> selection, double maxSpacing, Terrain terrain, double maxTurnDegrees) {
        Set<MapNode> selected = Collections.newSetFromMap(new IdentityHashMap<>());
        selected.addAll(selection);
        PathWalk walk = new PathWalk(network);
        Set<MapNode> walked = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<MapNode> used = Collections.newSetFromMap(new IdentityHashMap<>());
        List<ResamplePlan.Span> spans = new ArrayList<>();
        int paths = 0;
        for (MapNode start : selection) {
            if (!walked.add(start)) continue;
            PathWalk.Path path = walk.fromNode(start);
            walked.addAll(path.nodes);
            List<ResamplePlan.Span> found = new Chain(walk, path.chain, selected, terrain, maxTurnDegrees).spans(maxSpacing);
            if (found.isEmpty()) continue;
            paths++;
            for (ResamplePlan.Span s : found) {
                used.add(s.first);
                used.add(s.last);
                used.addAll(s.removed);
            }
            spans.addAll(found);
        }
        int skipped = 0;
        for (MapNode n : selected) if (!used.contains(n)) skipped++;
        return new ResamplePlan(spans, paths, skipped);
    }

    /** The type and direction of one link along the path. */
    private static final class Key {
        final LinkType type;
        final boolean forward;

        Key(LinkType type, boolean forward) {
            this.type = type;
            this.forward = forward;
        }

        static Key of(MapNode a, MapNode b) {
            MapNode[] o = LinkKinds.oriented(a, b);
            if (o == null) return null;
            LinkType type = LinkKinds.kindOf(o[0], o[1]);
            return new Key(type, type == LinkType.TWO_WAY || o[0] == a);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key && ((Key) other).type == type && ((Key) other).forward == forward;
        }

        @Override
        public int hashCode() { return type.hashCode() * 2 + (forward ? 1 : 0); }
    }

    /** One path, laid out as points P[0..L-1] (a loop repeats its first point at the end) and links K[i] = P[i] to P[i+1]. */
    private static final class Chain {
        final PathWalk walk;
        final Set<MapNode> selected;
        final Terrain terrain;
        final double maxTurnDegrees;
        final List<MapNode> p;
        final Key[] k;
        final boolean[] anchor, corner;
        final boolean loop;

        Chain(PathWalk walk, List<MapNode> chain, Set<MapNode> selected, Terrain terrain, double maxTurnDegrees) {
            this.walk = walk;
            this.selected = selected;
            this.terrain = terrain;
            this.maxTurnDegrees = maxTurnDegrees;
            int n = chain.size();
            loop = n > 3 && chain.get(0) == chain.get(n - 1);
            List<MapNode> c = new ArrayList<>(loop ? chain.subList(0, n - 1) : chain);
            int m = c.size();
            int links = loop ? m : m - 1;
            Key[] keys = new Key[Math.max(0, links)];
            for (int i = 0; i < links; i++) keys[i] = Key.of(c.get(i), c.get((i + 1) % m));
            boolean[] structural = new boolean[m], sharp = new boolean[m];
            for (int i = 0; i < m; i++) {
                MapNode node = c.get(i);
                boolean hasPrev = loop || i > 0, hasNext = loop || i < m - 1;
                if (!hasPrev || !hasNext) {
                    structural[i] = true;
                    continue;
                }
                MapNode prev = c.get((i - 1 + m) % m), next = c.get((i + 1) % m);
                Key before = keys[(i - 1 + links) % links], after = keys[i];
                boolean turns = AdaptiveSpacing.turnDegrees(pt(prev), pt(node), pt(next)) >= CORNER_DEGREES;
                sharp[i] = turns;
                structural[i] = node.hasMapMarker() || node.flag != prev.flag || node.flag != next.flag
                        || before == null || !before.equals(after) || turns;
            }
            boolean[] anchors = structural.clone();
            for (int i = 0; i < m; i++) {
                if (!selected.contains(c.get(i))) continue;
                for (int d = -1; d <= 1; d += 2) {
                    int j = i + d;
                    if (loop) j = (j + m) % m;
                    else if (j < 0 || j >= m) continue;
                    if (!selected.contains(c.get(j)) && !structural[j]) anchors[i] = true;
                }
            }
            if (loop) {
                int r = 0;
                while (r < m && !anchors[r]) r++;
                if (r == m) {
                    r = 0;
                    anchors[0] = true;
                }
                p = new ArrayList<>(m + 1);
                k = new Key[m];
                anchor = new boolean[m + 1];
                corner = new boolean[m + 1];
                for (int i = 0; i <= m; i++) {
                    int src = (r + i) % m;
                    p.add(c.get(src));
                    anchor[i] = anchors[src];
                    corner[i] = sharp[src];
                    if (i < m) k[i] = keys[src];
                }
            } else {
                p = c;
                k = keys;
                anchor = anchors;
                corner = sharp;
            }
        }

        List<ResamplePlan.Span> spans(double maxSpacing) {
            List<ResamplePlan.Span> result = new ArrayList<>();
            int size = p.size();
            if (size < 2) return result;
            // one spline per piece between corners (and the chain's ends); corners are anchors
            int pieceStart = 0, previous = 0;
            CatmullRom spline = spline(0, pieceEnd(0));
            for (int i = 1; i < size; i++) {
                if (!anchor[i]) continue;
                if (previous != 0 && corner[previous]) {
                    pieceStart = previous;
                    spline = spline(previous, pieceEnd(previous));
                }
                ResamplePlan.Span span = span(previous, i, spline, pieceStart, maxSpacing);
                if (span != null) result.add(span);
                previous = i;
            }
            return result;
        }

        private int pieceEnd(int from) {
            int i = from + 1;
            while (i < p.size() - 1 && !corner[i]) i++;
            return i;
        }

        private CatmullRom spline(int from, int to) {
            List<Point2D> points = new ArrayList<>(to - from + 1);
            for (int i = from; i <= to; i++) points.add(pt(p.get(i)));
            int last = p.size() - 1;
            Point2D before, after;
            if (from == 0 && loop && !corner[0]) before = pt(p.get(last - 1));
            else if (from == 0 && !loop) before = outerRoad(p.get(0), p.get(1));
            else before = CatmullRom.reflect(points.get(0), points.get(1));
            if (to == last && loop && !corner[last]) after = pt(p.get(1));
            else if (to == last && !loop) after = outerRoad(p.get(last), p.get(last - 1));
            else after = CatmullRom.reflect(points.get(points.size() - 1), points.get(points.size() - 2));
            return new CatmullRom(points, before, after);
        }

        // the node beyond a path end that continues the path within ROAD_DEGREES, or the reflection
        private Point2D outerRoad(MapNode end, MapNode second) {
            double dx = second.x - end.x, dz = second.z - end.z;
            double best = ROAD_DEGREES + 1e-9;
            MapNode road = null;
            for (MapNode o : walk.neighbours(end)) {
                if (o == second) continue;
                double vx = end.x - o.x, vz = end.z - o.z;
                if (vx == 0 && vz == 0) continue;
                double angle = Math.toDegrees(Math.abs(Math.atan2(vx * dz - vz * dx, vx * dx + vz * dz)));
                if (angle <= best) {
                    best = angle;
                    road = o;
                }
            }
            return road != null ? pt(road) : CatmullRom.reflect(pt(end), pt(second));
        }

        private ResamplePlan.Span span(int s, int e, CatmullRom spline, int pieceStart, double maxSpacing) {
            List<MapNode> interior = new ArrayList<>(p.subList(s + 1, e));
            for (MapNode n : interior) if (!selected.contains(n)) return null;
            MapNode first = p.get(s), last = p.get(e);
            if (interior.isEmpty() && !selected.contains(first) && !selected.contains(last)) return null;
            Key key = k[s];
            for (int i = s; i < e; i++) if (k[i] == null || !k[i].equals(key)) return null;

            int links = e - s;
            int minSegments = 1;
            if (first == last) minSegments = 3;
            else if (!interior.isEmpty() && (first.outgoing.contains(last) || last.outgoing.contains(first))) minSegments = 2;
            int per = Math.max(SAMPLES_PER_LINK, (AdaptiveSpacing.DEFAULT_SAMPLES + links - 1) / links);
            int samples = per * links;
            AdaptiveSpacing.Path path = spline.span(s - pieceStart, e - pieceStart);
            List<Point2D> points = AdaptiveSpacing.intermediates(path, maxSpacing, minSegments, samples, maxTurnDegrees);
            if (interior.isEmpty() && points.isEmpty()) return null;

            List<double[]> created = heights(path, points, s, links, per, maxSpacing);
            int flag;
            if (!interior.isEmpty()) flag = interior.get(0).flag;
            else if (key.type == LinkType.TWO_WAY) flag = MapNode.isSubprio(first.flag) || MapNode.isSubprio(last.flag) ? MapNode.NODE_FLAG_SUBPRIO : MapNode.NODE_FLAG_REGULAR;
            else flag = MapNode.isSubprio((key.forward ? last : first).flag) ? MapNode.NODE_FLAG_SUBPRIO : MapNode.NODE_FLAG_REGULAR;
            return new ResamplePlan.Span(first, last, interior, created, key.type, key.forward, flag);
        }

        // each new point's height: the ground where the old link lay on it, else the old heights
        // interpolated by arc length along the old link it falls on
        private List<double[]> heights(AdaptiveSpacing.Path path, List<Point2D> points, int s, int links, int per, double maxSpacing) {
            int samples = per * links;
            double[] xs = new double[samples + 1], zs = new double[samples + 1], cum = new double[samples + 1];
            for (int i = 0; i <= samples; i++) {
                Point2D q = path.at(i / (double) samples);
                xs[i] = q.getX();
                zs[i] = q.getY();
                if (i > 0) cum[i] = cum[i - 1] + Math.hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1]);
            }
            List<double[]> created = new ArrayList<>(points.size());
            int j = 0;
            for (Point2D q : points) {
                double reach = cum[j] + 2 * maxSpacing + 1, bestD = Double.MAX_VALUE;
                int best = j;
                for (int i = j; i <= samples && cum[i] <= reach; i++) {
                    double d = Math.hypot(xs[i] - q.getX(), zs[i] - q.getY());
                    if (d < bestD) {
                        bestD = d;
                        best = i;
                    }
                }
                j = best;
                int link = Math.min(links - 1, best / per);
                MapNode o1 = p.get(s + link), o2 = p.get(s + link + 1);
                double c0 = cum[link * per], c1 = cum[(link + 1) * per];
                double f = c1 > c0 ? (cum[best] - c0) / (c1 - c0) : 0;
                double y = o1.y + f * (o2.y - o1.y);
                if (terrain != null && onGround(o1) && onGround(o2)) {
                    double ground = terrain.heightAt(q.getX(), q.getY());
                    if (!Double.isNaN(ground)) y = ground;
                }
                created.add(new double[]{q.getX(), y, q.getY()});
            }
            return created;
        }

        private boolean onGround(MapNode n) {
            double ground = terrain.heightAt(n.x, n.z);
            return !Double.isNaN(ground) && Math.abs(n.y - ground) <= GROUND_TOLERANCE;
        }
    }

    private static Point2D pt(MapNode n) { return new Point2D.Double(n.x, n.z); }
}
