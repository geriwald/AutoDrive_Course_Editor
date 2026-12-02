package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.Tools.TestTrack.LanePlacer.Variant;
import AutoDriveEditor.Tools.TestTrack.TestCourses.Course;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.*;

/**
 * Lays the test network out in a local frame (x east, y north, metres), before it is placed on
 * the map.
 * <ul>
 *   <li>Rows of columns, one column per course, {@link #GAP} apart. Under each row runs a two-way
 *       spine; the spines are one serpentine road, joined by bends at alternate ends.</li>
 *   <li>The hub is a one-way turning loop at the west end of row 0's spine.</li>
 *   <li>Each lane starts at the top of a one-way spur fed from the spine by two slip arcs, one per
 *       direction; its end continues into a one-way return road that comes back down beside it
 *       and joins the spine by two slip arcs again.</li>
 *   <li>The parking bays sit on row 0's spine next to the hub: garages below it, turnarounds above.</li>
 *   <li>Between the hub and the bays, two two-way slip arcs lead off row 0's spine to the access
 *       road's start, heading south; the builder runs the access road from there to the shop.</li>
 * </ul>
 * AutoDrive leaves a node only by a link that turns 80 degrees or less from the link it arrived
 * by (ADGraphManager:prepareWayPoints), so every junction here is made of slip arcs, never a
 * square corner. The return roads are one-way so that a lane's end is reached only through the
 * lane. Every road node is placed like a safe lane ({@link LanePlacer}).
 */
public final class TestTrackLayout {

    /** Radius of the slip arcs between the spine and a spur or a return road. */
    public static final double FILLET = 12;
    /** Radius of the other bends of the roads. */
    public static final double BEND = 12;
    /** The shortest spur, spine to lane start. */
    public static final double MIN_SPUR = 24;
    /** A return road runs out this far past the lane end before it turns, and stays this far clear of the lane. */
    public static final double RUN = 6, CLEAR = 6;
    /** Free space between two columns, and between two rows. */
    public static final double GAP = 25;
    /** Room west of the first column for the spine's west bends and the hub's joint. */
    public static final double TRUNK = 40;
    /** Room east of the widest row for the spine's east bends. */
    public static final double CONNECTOR = 15;
    /** The hub loop: its radius, and the angle its legs make with the spine. */
    public static final double LOOP_RADIUS = 12, LOOP_ANGLE = 30;
    /** Free space kept around the whole network in its area. */
    public static final double MARGIN = 10;
    public static final double BAY_GAP = 6;
    /** The longest link of a road. */
    public static final double ROAD_SPACING = SafeSpacing.MAX_SPACING;

    /** A chain of links of one type, and the destinations on some of its nodes (by index). */
    public static final class Chain {
        public final List<Point2D> points;
        public final LinkType type;
        public final Map<Integer, String> markers;

        Chain(List<Point2D> points, LinkType type, Map<Integer, String> markers) {
            this.points = Collections.unmodifiableList(points);
            this.type = type;
            this.markers = Collections.unmodifiableMap(markers);
        }

        Chain(List<Point2D> points, LinkType type) { this(points, type, new TreeMap<>()); }
    }

    /** A parking bay's input for the reverse parking planner. */
    public static final class Bay {
        public final ManoeuvreVehicle vehicle;
        public final Point2D garage, turnaround;
        public final String marker;

        Bay(ManoeuvreVehicle vehicle, Point2D garage, Point2D turnaround) {
            this.vehicle = vehicle;
            this.garage = garage;
            this.turnaround = turnaround;
            this.marker = TestCourses.parkMarker(vehicle);
        }
    }

    /** What a bay needs along and across the spine: how far its curves reach each way along it, its garage below, its turnaround above. */
    public static final class BaySpec {
        public final ManoeuvreVehicle vehicle;
        public final double reach, below, above;

        public BaySpec(ManoeuvreVehicle vehicle, double reach, double below, double above) {
            this.vehicle = vehicle;
            this.reach = reach;
            this.below = below;
            this.above = above;
        }
    }

    public final List<Chain> chains;
    public final List<Bay> bays;
    /** The hub destination's position. */
    public final Point2D hub;
    /** Where the access road starts, heading south (local), below row 0's spine. */
    public final Point2D accessStart;
    /** The access junction sits this far east of the hub's joint on the spine. */
    public static final double ACCESS_OFFSET = 20;
    /** Everything, with {@link #MARGIN} around it. */
    public final Rectangle2D bounds;
    public final int rows;

    private TestTrackLayout(List<Chain> chains, List<Bay> bays, Point2D hub, Point2D accessStart, Rectangle2D bounds, int rows) {
        this.accessStart = accessStart;
        this.chains = Collections.unmodifiableList(chains);
        this.bays = Collections.unmodifiableList(bays);
        this.hub = hub;
        this.bounds = bounds;
        this.rows = rows;
    }

    // one column, relative to its spur (x = 0) and its spine (y = 0)
    private static final class Unit {
        double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        final List<Chain> chains = new ArrayList<>();
        // where its roads join the spine
        final List<Double> stations = new ArrayList<>();
        List<BaySpec> bays;
        List<Double> bayX;
        double base;

        void include(Point2D p) {
            minX = Math.min(minX, p.getX());
            maxX = Math.max(maxX, p.getX());
            minY = Math.min(minY, p.getY());
            maxY = Math.max(maxY, p.getY());
        }

        void add(Chain c) {
            chains.add(c);
            for (Point2D p : c.points) include(p);
        }

        double width() { return maxX - minX; }
    }

    /** The squarest layout of the courses and bays. */
    public static TestTrackLayout build(List<Course> courses, List<BaySpec> bays) {
        TestTrackLayout best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (TestTrackLayout l : candidates(courses, bays)) {
            double w = l.bounds.getWidth(), h = l.bounds.getHeight();
            double score = Math.max(w, h) * 1e6 + w * h;
            if (score < bestScore) {
                bestScore = score;
                best = l;
            }
        }
        return best;
    }

    /** Every distinct layout the row width can give, from one column per row to a single row. */
    public static List<TestTrackLayout> candidates(List<Course> courses, List<BaySpec> bays) {
        List<Unit> units = new ArrayList<>();
        if (!bays.isEmpty()) units.add(parkingUnit(bays));
        for (Course c : courses) units.add(courseUnit(c));
        double total = 0, widest = 0;
        for (Unit u : units) {
            total += u.width() + GAP;
            widest = Math.max(widest, u.width());
        }
        List<TestTrackLayout> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (double w = widest; w <= total + 1e-9; w += 5) {
            List<List<Unit>> rows = rows(units, w);
            StringBuilder key = new StringBuilder();
            for (List<Unit> row : rows) key.append(row.size()).append(',');
            if (seen.add(key.toString())) out.add(place(rows));
        }
        return out;
    }

    /**
     * A course's column relative to its start: {left, right, bottom, top} from the start's x and
     * from its spine's y, and the spine's distance below the start.
     */
    public static double[] courseBox(Course c) {
        Unit u = courseUnit(c);
        return new double[]{u.minX, u.maxX, u.minY, u.maxY, u.base};
    }

    private static Unit parkingUnit(List<BaySpec> bays) {
        Unit u = new Unit();
        u.bays = bays;
        u.bayX = new ArrayList<>();
        double x = 0;
        for (BaySpec b : bays) {
            if (!u.bayX.isEmpty()) x += BAY_GAP;
            x += b.reach;
            u.bayX.add(x);
            u.include(new Point2D.Double(x - b.reach, -b.below));
            u.include(new Point2D.Double(x + b.reach, b.above));
            x += b.reach;
        }
        u.include(new Point2D.Double(0, 0));
        return u;
    }

    private static Unit courseUnit(Course c) {
        Unit u = new Unit();
        List<Point2D> lane0 = c.nodes();
        double laneMaxX = Double.NEGATIVE_INFINITY;
        for (Point2D p : lane0) laneMaxX = Math.max(laneMaxX, p.getX());
        double base = MIN_SPUR;
        LaneShape back = returnShape(c.shape.end(), base, laneMaxX);
        double lift = MIN_SPUR_DESCENT - (back.end().y - FILLET);
        if (lift > 0) {
            base += lift;
            back = returnShape(c.shape.end(), base, laneMaxX);
        }
        back.straight(back.end().y - FILLET);
        u.base = base;

        List<Point2D> lane = new ArrayList<>();
        for (Point2D p : lane0) lane.add(new Point2D.Double(p.getX(), p.getY() + base));
        Map<Integer, String> markers = new TreeMap<>();
        markers.put(0, c.startMarker());
        markers.put(lane.size() - 1, c.endMarker());
        u.add(new Chain(lane, LinkType.ONE_WAY, markers));

        // the spur: a slip arc from each direction of the spine, then up to the lane's start
        u.add(road(new LaneShape(-FILLET, 0, 1, 0).arc(FILLET, -90)));
        u.add(road(new LaneShape(FILLET, 0, -1, 0).arc(FILLET, 90)));
        u.add(road(new LaneShape(0, FILLET, 0, 1).straight(base - FILLET)));
        u.stations.add(-FILLET);
        u.stations.add(FILLET);

        // the return road, then a slip arc into each direction of the spine
        u.add(road(back));
        double xr = back.end().x;
        u.add(road(new LaneShape(xr, FILLET, 0, -1).arc(FILLET, -90)));
        u.add(road(new LaneShape(xr, FILLET, 0, -1).arc(FILLET, 90)));
        u.stations.add(xr - FILLET);
        u.stations.add(xr + FILLET);
        return u;
    }

    /** The return road needs this much straight descent at least before its slip arcs. */
    private static final double MIN_SPUR_DESCENT = 2;

    // from the lane's end (the lane starting at y = base): run out, turn east, clear the lane, turn south
    private static LaneShape returnShape(LaneShape.Pose end, double base, double laneMaxX) {
        LaneShape s = new LaneShape(end.x, end.y + base, end.hx, end.hy).straight(RUN);
        if (end.hy > 0.5) s.arc(BEND, 90);
        else if (end.hy < -0.5) s.arc(BEND, -90);
        else if (end.hx < 0) throw new IllegalArgumentException("a lane ending westwards is not supported");
        s.straight(laneMaxX + CLEAR - s.end().x);
        s.arc(BEND, 90);
        return s;
    }

    private static Chain road(LaneShape shape) {
        return new Chain(LanePlacer.place(shape, Variant.SAFE), LinkType.ONE_WAY);
    }

    // greedy rows of at most the width; the parking unit (first) stays in row 0
    private static List<List<Unit>> rows(List<Unit> units, double width) {
        List<List<Unit>> rows = new ArrayList<>();
        List<Unit> row = new ArrayList<>();
        double used = 0;
        for (Unit u : units) {
            double need = (row.isEmpty() ? 0 : GAP) + u.width();
            if (!row.isEmpty() && used + need > width + 1e-9) {
                rows.add(row);
                row = new ArrayList<>();
                used = 0;
                need = u.width();
            }
            row.add(u);
            used += need;
        }
        if (!row.isEmpty()) rows.add(row);
        return rows;
    }

    private static TestTrackLayout place(List<List<Unit>> rows) {
        List<Chain> chains = new ArrayList<>();
        List<Bay> bays = new ArrayList<>();
        Rectangle2D.Double box = null;
        int n = rows.size();
        double[] spineY = new double[n];
        List<List<Double>> stations = new ArrayList<>();
        double xEast = 0;
        double y = 0;
        for (int r = 0; r < n; r++) {
            List<Unit> row = rows.get(r);
            double down = 0, up = 0;
            for (Unit u : row) {
                down = Math.max(down, -u.minY);
                up = Math.max(up, u.maxY);
            }
            if (r > 0) y += GAP + down;
            spineY[r] = y;
            List<Double> st = new ArrayList<>();
            double cursor = 0;
            for (Unit u : row) {
                double ox = cursor - u.minX;
                for (Chain c : u.chains) chains.add(new Chain(shift(c.points, ox, y), c.type, c.markers));
                for (double s : u.stations) st.add(ox + s);
                if (u.bays != null) {
                    for (int i = 0; i < u.bays.size(); i++) {
                        BaySpec b = u.bays.get(i);
                        double x = ox + u.bayX.get(i);
                        bays.add(new Bay(b.vehicle, new Point2D.Double(x, y - b.below), new Point2D.Double(x, y + b.above)));
                    }
                }
                box = union(box, new Rectangle2D.Double(ox + u.minX, y + u.minY, u.width(), u.maxY - u.minY));
                cursor += u.width() + GAP;
            }
            xEast = Math.max(xEast, cursor - GAP + CONNECTOR);
            if (r == 0) {
                st.add(-TRUNK + ACCESS_OFFSET - FILLET);
                st.add(-TRUNK + ACCESS_OFFSET + FILLET);
            }
            stations.add(st);
            y += up;
        }
        double xWest = -TRUNK;
        chains.add(spine(spineY, stations, xWest, xEast));
        // the access junction: a two-way slip arc from each direction of the spine down to its start
        Point2D access = new Point2D.Double(xWest + ACCESS_OFFSET, -FILLET);
        for (double turn : new double[]{-90, 90}) {
            LaneShape arc = new LaneShape(access.getX(), access.getY(), 0, 1).arc(FILLET, turn);
            chains.add(new Chain(LanePlacer.place(arc, Variant.SAFE), LinkType.TWO_WAY));
        }
        Chain loop = hubLoop(new Point2D.Double(xWest, 0));
        chains.add(loop);
        Point2D hub = loop.points.get(loop.markers.keySet().iterator().next());
        for (Chain c : chains) for (Point2D p : c.points) box = union(box, new Rectangle2D.Double(p.getX(), p.getY(), 0, 0));
        for (Bay b : bays) {
            box = union(box, new Rectangle2D.Double(b.garage.getX(), b.garage.getY(), 0, 0));
            box = union(box, new Rectangle2D.Double(b.turnaround.getX(), b.turnaround.getY(), 0, 0));
        }
        Rectangle2D.Double bounds = new Rectangle2D.Double(box.x - MARGIN, box.y - MARGIN, box.width + 2 * MARGIN, box.height + 2 * MARGIN);
        return new TestTrackLayout(chains, bays, hub, access, bounds, n);
    }

    // one serpentine two-way road: row 0 eastwards from the hub's joint, then up and back along each row
    private static Chain spine(double[] spineY, List<List<Double>> stations, double xWest, double xEast) {
        LaneShape s = new LaneShape(xWest, 0, 1, 0);
        List<Double> at = new ArrayList<>();
        int n = spineY.length;
        for (int r = 0; r < n; r++) {
            boolean east = r % 2 == 0;
            double startX = r == 0 ? xWest : east ? xWest + BEND : xEast - BEND;
            double endX = r == n - 1 ? (east ? xEast : xWest) : east ? xEast - BEND : xWest + BEND;
            double s0 = s.length();
            for (double x : stations.get(r)) at.add(s0 + Math.abs(x - startX));
            s.straight(Math.abs(endX - startX));
            if (r < n - 1) {
                double turn = east ? -90 : 90;
                s.arc(BEND, turn).straight(spineY[r + 1] - spineY[r] - 2 * BEND).arc(BEND, turn);
            }
        }
        double[] st = new double[at.size()];
        for (int i = 0; i < st.length; i++) st[i] = at.get(i);
        return new Chain(LanePlacer.place(s, Variant.SAFE, Double.NaN, st), LinkType.TWO_WAY);
    }

    // a one-way racket loop west of the joint: out at LOOP_ANGLE to the north-west, round the circle, back in
    private static Chain hubLoop(Point2D joint) {
        double a = Math.toRadians(LOOP_ANGLE);
        double leg = LOOP_RADIUS / Math.tan(a);
        double sweep = 180 + 2 * LOOP_ANGLE;
        LaneShape s = new LaneShape(joint.getX(), joint.getY(), -Math.cos(a), Math.sin(a)).straight(leg).arc(LOOP_RADIUS, -sweep).straight(leg);
        double mid = leg + LOOP_RADIUS * Math.toRadians(sweep) / 2;
        List<Point2D> pts = LanePlacer.place(s, Variant.SAFE, Double.NaN, new double[]{mid});
        Point2D hub = s.poseAt(mid).point();
        int index = 0;
        for (int i = 0; i < pts.size(); i++) if (pts.get(i).distance(hub) < pts.get(index).distance(hub)) index = i;
        Map<Integer, String> markers = new TreeMap<>();
        markers.put(index, TestCourses.HUB);
        return new Chain(pts, LinkType.ONE_WAY, markers);
    }

    private static Rectangle2D.Double union(Rectangle2D.Double a, Rectangle2D.Double b) {
        if (a == null) return b;
        Rectangle2D.Double r = new Rectangle2D.Double();
        Rectangle2D.union(a, b, r);
        return r;
    }

    private static List<Point2D> shift(List<Point2D> pts, double dx, double dy) {
        List<Point2D> out = new ArrayList<>(pts.size());
        for (Point2D p : pts) out.add(new Point2D.Double(p.getX() + dx, p.getY() + dy));
        return out;
    }
}
