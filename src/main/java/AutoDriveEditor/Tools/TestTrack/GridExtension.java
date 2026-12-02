package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.Tools.TestTrack.LanePlacer.Variant;
import AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle;
import AutoDriveEditor.Tools.TestTrack.TestCourses.Course;

import java.awt.geom.Point2D;
import java.util.*;

/**
 * A two-way shortcut grid added around a test track already in a network, joined to it only at
 * the lanes' starts and ends and the parking bays.
 * <ul>
 *   <li>Horizontal roads: one below row 0, one between each pair of rows, one above the last.</li>
 *   <li>Vertical roads in each row's band: in every gap between two columns, east of the last
 *       column, and west of the first one from row 1 up (row 0 starts with the parking bays, next
 *       to the hub). Each meets the horizontal roads at both ends by two two-way slip arcs, so
 *       every turn stays under AutoDrive's 80 degrees.</li>
 *   <li>One-way connectors (shortest arc-and-straight paths, {@link Dubins}): from both
 *       directions of the verticals beside a lane into its start; from its end into both
 *       directions of those verticals and of the horizontal road above its row; from the
 *       verticals into each bay's Align node, and from each bay's door out to them.</li>
 * </ul>
 * A lane's end gets outgoing links only, its start incoming ones only, so an end is still
 * reached through its lane alone. Existing nodes other than those starts, ends and bay nodes are
 * not touched. Built in the layout's local frame, placed on the map like the track.
 */
public final class GridExtension {

    /** Radius of the grid's own slip arcs. */
    public static final double FILLET = 10;
    /** Radius of the connectors' arcs. */
    public static final double CONNECTOR_RADIUS = 10;
    /** A connector joins a grid road this far along it from the node it serves. */
    public static final double OFFSET = 25;
    /** Two joints on one grid road stay this far apart; a joint stays this far from a road end. */
    public static final double JOINT_GAP = 5, END_CLEARANCE = 6;
    /** The vertical west of the first column, from row 1 up, this far west of it: between the spine's west bends and the spur's slip arc. */
    public static final double WEST_OFFSET = 20;
    /** The verticals east of the last column, alternately, past the spine's east bends. */
    public static final double EAST_OFFSET_EVEN = 15, EAST_OFFSET_ODD = 30;

    /** What the extension made: the new nodes in id order, and the existing nodes it linked to. */
    public static final class Result {
        public final List<MapNode> added;
        public final Set<MapNode> edited;
        /** The connectors, as node chains (first to last in driving order), for tests. */
        public final List<List<MapNode>> connectors;

        Result(List<MapNode> added, Set<MapNode> edited, List<List<MapNode>> connectors) {
            this.added = added;
            this.edited = edited;
            this.connectors = connectors;
        }
    }

    // a straight grid road: horizontal at y = c from a to b (east), or vertical at x = c from a to b (north)
    private static final class Road {
        final boolean horizontal;
        final double c;
        double a, b;
        final List<Double> joints = new ArrayList<>();

        Road(boolean horizontal, double c, double a, double b) {
            this.horizontal = horizontal;
            this.c = c;
            this.a = a;
            this.b = b;
        }

        Point2D at(double s) { return horizontal ? new Point2D.Double(s, c) : new Point2D.Double(c, s); }

        // the nearest free joint to the wanted position, within the road
        double joint(double want) {
            double lo = a + END_CLEARANCE, hi = b - END_CLEARANCE;
            want = Math.max(lo, Math.min(hi, want));
            for (int k = 0; k < 400; k++) {
                double s = want + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * 1.0;
                if (s < lo || s > hi) continue;
                boolean free = true;
                for (double j : joints) if (Math.abs(j - s) < JOINT_GAP) free = false;
                if (free) {
                    joints.add(s);
                    return s;
                }
            }
            throw new IllegalStateException("no free joint on a grid road near " + want);
        }
    }

    // a one-way connector between a grid road joint and an existing node, local poses
    private static final class Connector {
        final Point2D from, to;
        final double[] fromHeading, toHeading;
        final MapNode node;
        final boolean intoNode;

        Connector(Point2D from, double[] fromHeading, Point2D to, double[] toHeading, MapNode node, boolean intoNode) {
            this.from = from;
            this.fromHeading = fromHeading;
            this.to = to;
            this.toHeading = toHeading;
            this.node = node;
            this.intoNode = intoNode;
        }
    }

    /** A column of the track: its x extent (local) and its course, or null for the parking bays. */
    static final class Column {
        final double left, right;
        final Course course;

        Column(double left, double right, Course course) {
            this.left = left;
            this.right = right;
            this.course = course;
        }
    }

    /** A row of the track: its spine, its lowest and highest point, its columns west to east. */
    static final class Row {
        final double spineY;
        double bottom = Double.POSITIVE_INFINITY, top = Double.NEGATIVE_INFINITY;
        final List<Column> columns = new ArrayList<>();

        Row(double spineY) { this.spineY = spineY; }
    }

    private GridExtension() {}

    /**
     * The track's rows and columns, found from its destinations in the network: each course's
     * column from its start ({@link TestTrackLayout#courseBox}); row 0's parking column between
     * the hub's joint and the first course; the bays' depth and height from the garages.
     */
    static List<Row> rows(Placement placement, Map<String, MapNode> markers) {
        TreeMap<Long, Row> byY = new TreeMap<>();
        for (Course c : TestCourses.all()) {
            Point2D s = local(placement, need(markers, c.startMarker()));
            double[] box = TestTrackLayout.courseBox(c);
            double spine = s.getY() - box[4];
            Row row = byY.computeIfAbsent(Math.round(spine * 100), k -> new Row(spine));
            row.columns.add(new Column(s.getX() + box[0], s.getX() + box[1], c));
            row.bottom = Math.min(row.bottom, spine + box[2]);
            row.top = Math.max(row.top, spine + box[3]);
        }
        Point2D hub = local(placement, need(markers, TestCourses.HUB));
        Row first = byY.firstEntry().getValue();
        if (Math.abs(first.spineY - hub.getY()) > 0.01) throw new IllegalStateException("the hub is not on row 0's spine");
        double joint = hub.getX() + TestTrackLayout.LOOP_RADIUS / Math.sin(Math.toRadians(TestTrackLayout.LOOP_ANGLE)) + TestTrackLayout.LOOP_RADIUS;
        double courses = Double.POSITIVE_INFINITY;
        for (Column c : first.columns) courses = Math.min(courses, c.left);
        first.columns.add(new Column(joint + TestTrackLayout.TRUNK, courses - TestTrackLayout.GAP, null));
        for (ManoeuvreVehicle v : TestCourses.parkingVehicles()) {
            Point2D g = local(placement, need(markers, TestCourses.parkMarker(v)));
            first.bottom = Math.min(first.bottom, g.getY());
            first.top = Math.max(first.top, g.getY() + ParkingBays.below(v) + ParkingBays.above(v));
        }
        List<Row> rows = new ArrayList<>(byY.values());
        for (Row r : rows) r.columns.sort(Comparator.comparingDouble(c -> c.left));
        return rows;
    }

    private static Point2D local(Placement p, MapNode n) { return p.local(new Point2D.Double(n.x, n.z)); }

    /**
     * @param network the whole network, ids 1..n in order, the track's markers on it
     * @return the new nodes (ids n + 1…) with their links; the edited existing nodes have their new links already
     */
    public static Result extend(Placement placement, List<MapNode> network, double y) {
        Map<String, MapNode> markers = new HashMap<>();
        for (MapNode n : network) if (n.hasMapMarker()) markers.put(n.getMarkerName(), n);
        Map<MapNode, List<MapNode>> preds = new HashMap<>();
        for (MapNode a : network) for (MapNode o : a.outgoing) preds.computeIfAbsent(o, k -> new ArrayList<>()).add(a);
        List<Row> rows = rows(placement, markers);
        int n = rows.size();
        double xEast = Double.NEGATIVE_INFINITY;
        for (Row r : rows) for (Column c : r.columns) xEast = Math.max(xEast, c.right + TestTrackLayout.CONNECTOR);

        double[] hy = new double[n + 1];
        hy[0] = rows.get(0).bottom - 12.5;
        for (int k = 1; k < n; k++) hy[k] = (rows.get(k - 1).top + rows.get(k).bottom) / 2;
        hy[n] = rows.get(n - 1).top + 12.5;

        // the verticals of each band, west to east
        List<List<Road>> verticals = new ArrayList<>();
        for (int r = 0; r < n; r++) {
            List<Column> cols = rows.get(r).columns;
            List<Road> vs = new ArrayList<>();
            if (r >= 1) vs.add(new Road(false, cols.get(0).left - WEST_OFFSET, hy[r] + FILLET, hy[r + 1] - FILLET));
            for (int i = 0; i + 1 < cols.size(); i++) {
                vs.add(new Road(false, (cols.get(i).right + cols.get(i + 1).left) / 2, hy[r] + FILLET, hy[r + 1] - FILLET));
            }
            vs.add(new Road(false, xEast + (r % 2 == 0 ? EAST_OFFSET_EVEN : EAST_OFFSET_ODD), hy[r] + FILLET, hy[r + 1] - FILLET));
            verticals.add(vs);
        }
        // the horizontals, long enough for every slip arc on them
        List<Road> horizontals = new ArrayList<>();
        for (int k = 0; k <= n; k++) {
            double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
            Road h = new Road(true, hy[k], 0, 0);
            for (int r : new int[]{k - 1, k}) {
                if (r < 0 || r >= n) continue;
                for (Road v : verticals.get(r)) {
                    h.joints.add(v.c - FILLET);
                    h.joints.add(v.c + FILLET);
                    lo = Math.min(lo, v.c - FILLET);
                    hi = Math.max(hi, v.c + FILLET);
                }
            }
            h.a = lo - 2 * END_CLEARANCE;
            h.b = hi + 2 * END_CLEARANCE;
            horizontals.add(h);
        }

        List<Connector> connectors = new ArrayList<>();
        for (int r = 0; r < n; r++) {
            List<Column> cols = rows.get(r).columns;
            for (Column col : cols) {
                Road left = null, right = null;
                for (Road v : verticals.get(r)) {
                    if (v.c < col.left) left = v;
                    if (v.c > col.right && right == null) right = v;
                }
                List<Road> sides = new ArrayList<>();
                if (left != null) sides.add(left);
                if (right != null) sides.add(right);
                if (col.course != null) {
                    MapNode start = need(markers, col.course.startMarker()), end = need(markers, col.course.endMarker());
                    double[] sh = heading(placement, start, start.outgoing.get(0));
                    double[] eh = heading(placement, end.incoming.get(0), end);
                    Point2D s = placement.local(new Point2D.Double(start.x, start.z)), e = placement.local(new Point2D.Double(end.x, end.z));
                    for (Road v : sides) {
                        connectors.add(into(v, s.getY() - OFFSET, true, start, s, sh));
                        connectors.add(into(v, s.getY() + OFFSET, false, start, s, sh));
                        connectors.add(outOf(v, e.getY() + OFFSET, true, end, e, eh));
                        connectors.add(outOf(v, e.getY() - OFFSET, false, end, e, eh));
                    }
                    Road above = horizontals.get(r + 1);
                    connectors.add(outOf(above, e.getX() + OFFSET, true, end, e, eh));
                    connectors.add(outOf(above, e.getX() - OFFSET, false, end, e, eh));
                } else {
                    for (ManoeuvreVehicle vehicle : TestCourses.parkingVehicles()) {
                        MapNode garage = need(markers, TestCourses.parkMarker(vehicle));
                        MapNode door = door(garage), align = align(door, preds);
                        double[] ah = heading(placement, align, align.outgoing.get(0));
                        double[] dh = heading(placement, garage, door);
                        Point2D ap = placement.local(new Point2D.Double(align.x, align.z)), dp = placement.local(new Point2D.Double(door.x, door.z));
                        for (Road v : sides) {
                            connectors.add(into(v, ap.getY() - OFFSET, true, align, ap, ah));
                            connectors.add(into(v, ap.getY() + OFFSET, false, align, ap, ah));
                            connectors.add(outOf(v, dp.getY() + OFFSET, true, door, dp, dh));
                            connectors.add(outOf(v, dp.getY() - OFFSET, false, door, dp, dh));
                        }
                    }
                }
            }
        }

        // nodes: grid roads first, then their slip arcs, then the connectors
        Builder b = new Builder(placement, network.size(), y);
        for (Road h : horizontals) b.chain(place(h), LinkType.TWO_WAY);
        for (int r = 0; r < n; r++) {
            for (Road v : verticals.get(r)) {
                b.chain(place(v), LinkType.TWO_WAY);
                for (double turn : new double[]{-90, 90}) {
                    b.chain(LanePlacer.place(new LaneShape(v.c, v.a, 0, -1).arc(FILLET, turn), Variant.SAFE), LinkType.TWO_WAY);
                    b.chain(LanePlacer.place(new LaneShape(v.c, v.b, 0, 1).arc(FILLET, turn), Variant.SAFE), LinkType.TWO_WAY);
                }
            }
        }
        Set<MapNode> edited = new LinkedHashSet<>();
        List<List<MapNode>> chains = new ArrayList<>();
        for (Connector c : connectors) {
            LaneShape path = Dubins.path(c.from.getX(), c.from.getY(), c.fromHeading[0], c.fromHeading[1],
                    c.to.getX(), c.to.getY(), c.toHeading[0], c.toHeading[1], CONNECTOR_RADIUS);
            if (path == null) throw new IllegalStateException("no connector path to node " + c.node.id);
            List<Point2D> pts = new ArrayList<>(LanePlacer.place(path, Variant.SAFE));
            List<MapNode> chain = new ArrayList<>();
            if (c.intoNode) {
                pts.remove(pts.size() - 1);
                for (Point2D p : pts) chain.add(b.node(p));
                chain.add(c.node);
            } else {
                pts.remove(0);
                chain.add(c.node);
                for (Point2D p : pts) chain.add(b.node(p));
            }
            for (int i = 0; i + 1 < chain.size(); i++) LinkKinds.set(chain.get(i), chain.get(i + 1), LinkType.ONE_WAY);
            edited.add(c.node);
            chains.add(chain);
        }
        return new Result(Collections.unmodifiableList(b.nodes), edited, chains);
    }

    private static List<Point2D> place(Road r) {
        LaneShape s = r.horizontal ? new LaneShape(r.a, r.c, 1, 0) : new LaneShape(r.c, r.a, 0, 1);
        s.straight(r.b - r.a);
        double[] st = new double[r.joints.size()];
        for (int i = 0; i < st.length; i++) st[i] = r.joints.get(i) - r.a;
        return LanePlacer.place(s, Variant.SAFE, Double.NaN, st);
    }

    // from the road, driving forward (east / north) or backward, into the node
    private static Connector into(Road road, double want, boolean forward, MapNode node, Point2D p, double[] h) {
        double s = road.joint(want);
        return new Connector(road.at(s), dir(road, forward), p, h, node, true);
    }

    // from the node into the road, joining it driving forward or backward
    private static Connector outOf(Road road, double want, boolean forward, MapNode node, Point2D p, double[] h) {
        double s = road.joint(want);
        return new Connector(p, h, road.at(s), dir(road, forward), node, false);
    }

    private static double[] dir(Road r, boolean forward) {
        double f = forward ? 1 : -1;
        return r.horizontal ? new double[]{f, 0} : new double[]{0, f};
    }

    // the local unit heading from a to b
    private static double[] heading(Placement p, MapNode a, MapNode b) {
        Point2D la = p.local(new Point2D.Double(a.x, a.z)), lb = p.local(new Point2D.Double(b.x, b.z));
        double dx = lb.getX() - la.getX(), dy = lb.getY() - la.getY(), l = Math.hypot(dx, dy);
        return new double[]{dx / l, dy / l};
    }

    private static MapNode need(Map<String, MapNode> markers, String name) {
        MapNode n = markers.get(name);
        if (n == null) throw new IllegalStateException("no destination " + name + " in the network");
        return n;
    }

    /** A bay's door: the garage's Reverse + one-way link leads to it. */
    static MapNode door(MapNode garage) {
        for (MapNode o : garage.outgoing) if (LinkKinds.kindOf(garage, o) == LinkType.REVERSE_PLUS_ONE_WAY) return o;
        throw new IllegalStateException("garage " + garage.id + " has no door");
    }

    /**
     * A bay's Align node: back from the door along the reverse line to the turnaround, then back
     * along the one-way straight to the node where the entry curves meet.
     */
    static MapNode align(MapNode door, Map<MapNode, List<MapNode>> preds) {
        MapNode cur = door;
        while (true) {
            MapNode prev = null;
            for (MapNode p : preds.getOrDefault(cur, Collections.emptyList())) if (LinkKinds.kindOf(p, cur) == LinkType.REVERSE) prev = p;
            if (prev == null) break;
            cur = prev;
        }
        // cur is the turnaround
        while (true) {
            List<MapNode> fwd = new ArrayList<>();
            for (MapNode p : cur.incoming) if (LinkKinds.kindOf(p, cur) == LinkType.ONE_WAY) fwd.add(p);
            if (fwd.size() != 1) return cur;
            cur = fwd.get(0);
        }
    }

    // new nodes, deduplicated by position, ids after the network's
    private static final class Builder {
        final Placement placement;
        final int base;
        final double y;
        final List<MapNode> nodes = new ArrayList<>();
        final Map<String, MapNode> byPosition = new HashMap<>();

        Builder(Placement placement, int base, double y) {
            this.placement = placement;
            this.base = base;
            this.y = y;
        }

        MapNode node(Point2D local) {
            String key = Math.round(local.getX() * 1000) + ":" + Math.round(local.getY() * 1000);
            MapNode n = byPosition.get(key);
            if (n == null) {
                Point2D w = placement.world(local);
                n = MapNode.createMapNode(base + nodes.size() + 1, w.getX(), y, w.getY(), MapNode.NODE_FLAG_REGULAR, false);
                nodes.add(n);
                byPosition.put(key, n);
            }
            return n;
        }

        void chain(List<Point2D> pts, LinkType type) {
            MapNode prev = null;
            for (Point2D p : pts) {
                MapNode n = node(p);
                if (prev != null) LinkKinds.set(prev, n, type);
                prev = n;
            }
        }
    }
}
