package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.Tools.TestTrack.TestCourses.Course;
import AutoDriveEditor.XMLConfig.GameXML;

import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.util.*;

/**
 * Test lanes with no road to them, for a campaign that teleports each vehicle to a lane's start:
 * each lane is a one-way chain from its start destination to its end destination, laid on its own
 * in free space. Lanes keep their local orientation (approach heading north), and are placed one by
 * one, first fit, scanning from the south-east corner of the area westwards then northwards in
 * {@link #STEP} m steps: every link at least the clearance from the existing network's nodes and
 * links and from the lanes placed before, inside the area by the margin, crossing no kept-out
 * rectangle.
 */
public final class IsolatedLanes {

    public static final double CLEARANCE = 15, MARGIN = 10, STEP = 5;

    /** A course placed on the map: its nodes in world (x, z). */
    public static final class Lane {
        public final Course course;
        public final List<Point2D> world;

        Lane(Course course, List<Point2D> world) {
            this.course = course;
            this.world = Collections.unmodifiableList(world);
        }
    }

    /** What {@link #generate} wrote. */
    public static final class Result {
        public final List<MapNode> existing, added;
        public final List<Lane> lanes;
        public final double y;

        Result(List<MapNode> existing, List<MapNode> added, List<Lane> lanes, double y) {
            this.existing = existing;
            this.added = added;
            this.lanes = lanes;
            this.y = y;
        }
    }

    private IsolatedLanes() {}

    /** The network as segments (x1, z1, x2, z2) to keep clear of: every link, and every node as a point. */
    public static List<double[]> obstacles(Collection<MapNode> network) {
        List<double[]> out = new ArrayList<>();
        for (MapNode n : network) {
            out.add(new double[]{n.x, n.z, n.x, n.z});
            for (MapNode o : n.outgoing) out.add(new double[]{n.x, n.z, o.x, o.z});
        }
        return out;
    }

    /**
     * Places the courses in the area (world x, z), in order.
     *
     * @throws IllegalStateException naming the first course that fits nowhere
     */
    public static List<Lane> place(List<Course> courses, Rectangle2D area, List<double[]> obstacles, List<Rectangle2D> keepOut,
                                   double clearance, double margin) {
        List<double[]> taken = new ArrayList<>(obstacles);
        List<Lane> out = new ArrayList<>();
        for (Course c : courses) {
            List<Point2D> local = c.nodes();
            double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY, minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
            for (Point2D p : local) {
                minX = Math.min(minX, p.getX());
                maxX = Math.max(maxX, p.getX());
                minY = Math.min(minY, p.getY());
                maxY = Math.max(maxY, p.getY());
            }
            // world = (ox + x, oz - y)
            double oxLo = area.getMinX() + margin - minX, oxHi = area.getMaxX() - margin - maxX;
            double ozLo = area.getMinY() + margin + maxY, ozHi = area.getMaxY() - margin + minY;
            Lane lane = null;
            for (double oz = Math.floor(ozHi / STEP) * STEP; lane == null && oz >= ozLo - 1e-9; oz -= STEP) {
                for (double ox = Math.floor(oxHi / STEP) * STEP; ox >= oxLo - 1e-9; ox -= STEP) {
                    List<Point2D> world = new ArrayList<>(local.size());
                    for (Point2D p : local) world.add(new Point2D.Double(ox + p.getX(), oz - p.getY()));
                    if (fits(world, taken, keepOut, clearance)) {
                        lane = new Lane(c, world);
                        break;
                    }
                }
            }
            if (lane == null) throw new IllegalStateException("no free place for the lane " + c.name);
            for (int i = 0; i + 1 < lane.world.size(); i++) {
                Point2D a = lane.world.get(i), b = lane.world.get(i + 1);
                taken.add(new double[]{a.getX(), a.getY(), b.getX(), b.getY()});
            }
            out.add(lane);
        }
        return out;
    }

    private static boolean fits(List<Point2D> world, List<double[]> taken, List<Rectangle2D> keepOut, double clearance) {
        Rectangle2D box = null;
        for (Point2D p : world) {
            if (box == null) box = new Rectangle2D.Double(p.getX(), p.getY(), 0, 0);
            else box.add(p);
        }
        box.setRect(box.getX() - clearance, box.getY() - clearance, box.getWidth() + 2 * clearance, box.getHeight() + 2 * clearance);
        List<double[]> near = new ArrayList<>();
        for (double[] s : taken) {
            if (Math.max(s[0], s[2]) < box.getMinX() || Math.min(s[0], s[2]) > box.getMaxX()) continue;
            if (Math.max(s[1], s[3]) < box.getMinY() || Math.min(s[1], s[3]) > box.getMaxY()) continue;
            near.add(s);
        }
        for (int i = 0; i + 1 < world.size(); i++) {
            Point2D a = world.get(i), b = world.get(i + 1);
            for (Rectangle2D r : keepOut) if (r.intersectsLine(a.getX(), a.getY(), b.getX(), b.getY())) return false;
            for (double[] s : near) if (distance(a.getX(), a.getY(), b.getX(), b.getY(), s) < clearance) return false;
        }
        return true;
    }

    // the shortest distance between two segments
    private static double distance(double ax, double ay, double bx, double by, double[] s) {
        if (Line2D.linesIntersect(ax, ay, bx, by, s[0], s[1], s[2], s[3])) return 0;
        return Math.min(Math.min(Line2D.ptSegDist(ax, ay, bx, by, s[0], s[1]), Line2D.ptSegDist(ax, ay, bx, by, s[2], s[3])),
                Math.min(Line2D.ptSegDist(s[0], s[1], s[2], s[3], ax, ay), Line2D.ptSegDist(s[0], s[1], s[2], s[3], bx, by)));
    }

    /** The lanes as map nodes: main, at the height, ids from {@code firstId} in lane order, one-way links, destinations at both ends. */
    public static List<MapNode> build(List<Lane> lanes, double y, int firstId) {
        List<MapNode> out = new ArrayList<>();
        int id = firstId;
        for (Lane l : lanes) {
            MapNode prev = null;
            for (int i = 0; i < l.world.size(); i++) {
                Point2D p = l.world.get(i);
                MapNode n = MapNode.createMapNode(id++, p.getX(), y, p.getY(), MapNode.NODE_FLAG_REGULAR, false);
                if (prev != null) LinkKinds.set(prev, n, LinkType.ONE_WAY);
                if (i == 0) n.createMapMarker(l.course.startMarker(), TestCourses.GROUP);
                if (i == l.world.size() - 1) n.createMapMarker(l.course.endMarker(), TestCourses.GROUP);
                out.add(n);
                prev = n;
            }
        }
        return out;
    }

    /**
     * Reads the config, places the courses clear of its network, appends them to a copy
     * ({@link ConfigAppender}: the existing data kept as it is) and reads the copy back.
     *
     * @param y the lanes' height, or null for the existing nodes' typical height near the area
     */
    public static Result generate(File config, File out, List<Course> courses, Rectangle2D area, List<Rectangle2D> keepOut,
                                  double clearance, double margin, Double y) throws Exception {
        List<MapNode> existing = load(config);
        List<Lane> lanes = place(courses, area, obstacles(existing), keepOut, clearance, margin);
        double height = y != null ? y : TestTrackCli.typicalHeight(existing, area);
        List<MapNode> added = build(lanes, height, existing.size() + 1);
        ConfigAppender.append(config, out, added);
        int reloaded = load(out).size();
        if (reloaded != existing.size() + added.size()) throw new IllegalStateException("reloaded " + reloaded + " nodes, expected " + (existing.size() + added.size()));
        return new Result(existing, added, lanes, height);
    }

    private static List<MapNode> load(File config) throws Exception {
        if (GameXML.loadGameXMLFile(config) == null) throw new IllegalStateException(config + " is not an AutoDrive config");
        return new ArrayList<>(RoadMap.networkNodesList);
    }
}
