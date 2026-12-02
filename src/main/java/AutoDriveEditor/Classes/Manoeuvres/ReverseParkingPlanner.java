package AutoDriveEditor.Classes.Manoeuvres;

import AutoDriveEditor.Classes.Curves.TangentJunction;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Curve;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Joint;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Problem;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Role;
import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.PathWalk;

import java.awt.geom.Point2D;
import java.util.*;
import java.util.EnumMap;

/**
 * Plans a reverse parking (spec docs/specs/2026-12-01-reverse-parking-tool-design.md, 4.4 to 4.6):
 * from the garage and the turnaround, finds the road the axis crosses, the door on the axis, the
 * two joints on the road and the quadratic curves that join the road to the axis, and checks the
 * rules that block Apply. Pure: it reads the network and changes nothing. World (x, z).
 */
public final class ReverseParkingPlanner {

    public static final double DEFAULT_DOOR = 10;
    /** The door stays this far from the garage and from the crossing. */
    public static final double DOOR_MARGIN = 3;
    /** The joint distance is searched on this grid, from 0.5 to 4 times the radius. */
    public static final double JOINT_STEP = 0.25;
    /** A joint stops this far before a junction or a road end. */
    public static final double JUNCTION_MARGIN = 1;
    /** Less road than this on a needed side of the crossing is not enough. */
    public static final double MIN_ROAD = 1;
    /** The entry and the exit joint on one side of the crossing stay this far apart along the road (spec 16.7). */
    public static final double JOINT_GAP = 2;
    /** Align stays this far past the crossing… */
    public static final double ALIGN_CLEARANCE = 3;
    /** …and this far before the turnaround. */
    public static final double ALIGN_BEFORE_TURNAROUND = 1;
    /**
     * Reversing with a trailer, AutoDrive counts a waypoint as reached 9 m away and targets the
     * next one, so the reverse leg needs this much on top of the rig (spec 16.9; AutoDrive
     * ADSpecialDrivingModule 356-379, research note 2026-12-02, section 2).
     */
    public static final double AD_REVERSE_REACH = 9;
    /** AutoDrive treats a forward-to-reverse node as a cusp only when the turn there is over this many degrees (DPM 854-858). */
    public static final double AD_CUSP_MIN_TURN = 100;

    /** What the planner works from. */
    public static final class Input {
        public Point2D garage, turnaround;
        /** The door the user placed, or null for the default; it is projected on the axis and clamped. */
        public Point2D door;
        /** The existing nodes the garage and the turnaround are, or null for new nodes. */
        public MapNode garageNode, turnaroundNode;
        /** A node of the road the user picked, or null to choose the road nearest the garage. */
        public MapNode roadNode;
        /** Where the user put Align, or null for the default: the rig length before the turnaround. */
        public Point2D align;
        /** Where the user slid road joints, as distances along the road from the crossing; a missing role is placed by the planner. */
        public Map<Role, Double> joints;
        public double radius;
        /** The vehicle's length: Align's default distance from the turnaround, and the measure's reference. */
        public double rigLength;
        /** A joint within this distance of a road node uses that node. */
        public double overlap;
        public Collection<MapNode> network;
        /**
         * False (the default): only main roads count, links between two main nodes; secondary links,
         * other manoeuvres' lanes among them, are not roads and do not stop one (spec 16.8). True
         * (Shift held): every forward and two-way link is a road.
         */
        public boolean secondaryRoads;

        /** The vehicle's radius and rig length; a trailer rig's curves are drawn wider by its trailer offset (spec 16.9). */
        public Input vehicle(ManoeuvreVehicle v) {
            radius = v.curveRadius();
            rigLength = v.length;
            return this;
        }
    }

    private ReverseParkingPlanner() {}

    public static ReverseParkingPlan plan(Input in) {
        Context c = new Context(in);
        if (c.chain == null) {
            return new ReverseParkingPlan(in.garage, c.door, c.align, in.turnaround, in.rigLength, null, null, null, false,
                    null, new EnumMap<>(Role.class), Collections.emptyList(), Collections.emptyList(), c.problems, c.secondaryCrosses);
        }
        Map<Role, Double> distances = new EnumMap<>(Role.class);
        for (Role role : c.roles()) {
            Double fixed = in.joints == null ? null : in.joints.get(role);
            distances.put(role, fixed != null ? c.clampDistance(role, fixed) : c.search(role));
        }
        c.separate(distances);
        List<Joint> joints = new ArrayList<>();
        List<Curve> curves = new ArrayList<>();
        for (Map.Entry<Role, Double> e : distances.entrySet()) {
            Joint j = c.joint(e.getKey(), e.getValue(), true);
            joints.add(j);
            curves.add(c.curve(j));
        }
        return new ReverseParkingPlan(in.garage, c.door, c.align, in.turnaround, in.rigLength, c.crossing, c.road, c.crossingLink,
                c.oneWay, c.roadLine(), distances, joints, curves, c.problems, false);
    }

    /** A main road link: both its nodes are main (regular) nodes. */
    public static boolean isMainLink(MapNode a, MapNode b) { return !MapNode.isSubprio(a.flag) && !MapNode.isSubprio(b.flag); }

    /** The smallest curvature radius of one curve with its joint at a distance from the crossing (tests). */
    static double tightest(Input in, Role role, double distance) {
        Context c = new Context(in);
        return c.chain == null ? Double.POSITIVE_INFINITY : c.curve(c.joint(role, distance, false)).minRadius;
    }

    /**
     * The turn at {@code at} between the segment arriving from {@code from} and the one leaving to
     * {@code to}, in degrees from 0 (straight on) to 180 (straight back), as AutoDrive measures a cusp.
     */
    public static double turnDegrees(Point2D from, Point2D at, Point2D to) {
        double ax = at.getX() - from.getX(), az = at.getY() - from.getY(), bx = to.getX() - at.getX(), bz = to.getY() - at.getY();
        return Math.abs(Math.toDegrees(Math.atan2(ax * bz - az * bx, ax * bx + az * bz)));
    }

    /** The smallest radius of curvature of the quadratic Bézier, sampled; infinity for a straight one. */
    static double minRadius(Point2D p0, Point2D p1, Point2D p2) {
        double ax = p1.getX() - p0.getX(), az = p1.getY() - p0.getY();
        double bx = p2.getX() - p1.getX(), bz = p2.getY() - p1.getY();
        double ddx = 2 * (bx - ax), ddz = 2 * (bz - az);
        double min = Double.POSITIVE_INFINITY;
        for (int i = 0; i <= 400; i++) {
            double t = i / 400.0;
            double dx = 2 * ((1 - t) * ax + t * bx), dz = 2 * ((1 - t) * az + t * bz);
            double cross = Math.abs(dx * ddz - dz * ddx);
            if (cross < 1e-12) continue;
            double speed = Math.hypot(dx, dz);
            min = Math.min(min, speed * speed * speed / cross);
        }
        return min;
    }

    // everything that does not depend on the joint distance
    private static final class Context {
        final Input in;
        final EnumSet<Problem> problems = EnumSet.noneOf(Problem.class);
        final Point2D u;
        final double length;
        Point2D door, align, crossing;
        PathWalk.Path road;
        MapNode[] crossingLink;
        List<MapNode> chain;
        double[] arc;
        double crossingArc;
        boolean oneWay, flowsForward, secondaryCrosses;

        Context(Input in) {
            this.in = in;
            double dx = in.turnaround.getX() - in.garage.getX(), dz = in.turnaround.getY() - in.garage.getY();
            length = Math.hypot(dx, dz);
            u = length < 1e-9 ? new Point2D.Double(1, 0) : new Point2D.Double(dx / length, dz / length);
            if (length < 2 * in.radius) problems.add(Problem.TOO_CLOSE);
            if (in.turnaroundNode != null && hasLinks(in.turnaroundNode, in.network)) problems.add(Problem.TURNAROUND_NOT_FREE);
            findRoad();
            double sX = crossing == null ? length : along(crossing);
            door = at(clamp(in.door == null ? DEFAULT_DOOR : along(in.door), DOOR_MARGIN, sX - DOOR_MARGIN));
            double lo = (crossing == null ? 0 : sX) + ALIGN_CLEARANCE, hi = length - ALIGN_BEFORE_TURNAROUND;
            align = at(clamp(in.align == null ? length - in.rigLength : along(in.align), lo, hi));
            if (crossing != null && hi < lo) problems.add(Problem.ALIGN_NO_ROOM);
            if (chain == null) {
                problems.add(Problem.NO_ROAD);
                return;
            }
            if (chain.contains(in.garageNode) || chain.contains(in.turnaroundNode)) problems.add(Problem.ON_ROAD);
            // both sides are needed, also on a one-way road (the entry upstream, the exit downstream)
            boolean before = crossingArc - (arc[0] + JUNCTION_MARGIN) >= MIN_ROAD;
            boolean after = (arc[arc.length - 1] - JUNCTION_MARGIN) - crossingArc >= MIN_ROAD;
            if (!before || !after) problems.add(Problem.NOT_ENOUGH_ROAD);
        }

        private static double clamp(double v, double lo, double hi) { return hi < lo ? lo : Math.max(lo, Math.min(hi, v)); }

        private double along(Point2D p) { return (p.getX() - in.garage.getX()) * u.getX() + (p.getY() - in.garage.getY()) * u.getY(); }

        private Point2D at(double s) { return new Point2D.Double(in.garage.getX() + s * u.getX(), in.garage.getY() + s * u.getY()); }

        private static boolean hasLinks(MapNode n, Collection<MapNode> network) {
            if (!n.incoming.isEmpty() || !n.outgoing.isEmpty()) return true;
            for (MapNode o : network) if (o != n && o.outgoing.contains(n)) return true;
            return false;
        }

        // the road: the crossing nearest the garage among forward and two-way links, or among the
        // links of the picked road; main links only unless secondary roads are allowed
        private void findRoad() {
            PathWalk walk = in.secondaryRoads ? new PathWalk(in.network) : new PathWalk(in.network, ReverseParkingPlanner::isMainLink);
            boolean secondaryHit = false;
            List<MapNode[]> candidates = new ArrayList<>();
            if (in.roadNode == null) {
                for (MapNode a : in.network) for (MapNode b : a.outgoing) candidates.add(new MapNode[]{a, b});
            } else {
                PathWalk.Path path = walk.fromNode(in.roadNode);
                candidates.addAll(path.links());
                if (candidates.isEmpty()) {
                    for (MapNode b : in.roadNode.outgoing) candidates.add(new MapNode[]{in.roadNode, b});
                    for (MapNode b : in.roadNode.incoming) candidates.add(new MapNode[]{b, in.roadNode});
                }
            }
            double bestS = Double.POSITIVE_INFINITY;
            MapNode[] bestLink = null;
            Point2D bestPoint = null;
            for (MapNode[] l : candidates) {
                MapNode[] f = LinkKinds.oriented(l[0], l[1]);
                if (f == null) continue;
                LinkType type = LinkKinds.kindOf(f[0], f[1]);
                if (type != LinkType.ONE_WAY && type != LinkType.TWO_WAY) continue;
                if (f[0] == in.garageNode || f[1] == in.garageNode || f[0] == in.turnaroundNode || f[1] == in.turnaroundNode) continue;
                double[] hit = intersect(f[0], f[1]);
                if (hit == null) continue;
                if (hit[0] < 2 * DOOR_MARGIN || hit[0] >= length) continue;
                if (!in.secondaryRoads && !isMainLink(f[0], f[1])) {
                    secondaryHit = true;
                    continue;
                }
                if (hit[0] < bestS) {
                    bestS = hit[0];
                    bestLink = f;
                    bestPoint = at(hit[0]);
                }
            }
            if (bestLink == null) {
                secondaryCrosses = secondaryHit;
                return;
            }
            crossingLink = bestLink;
            crossing = bestPoint;
            road = walk.fromLink(bestLink[0], bestLink[1]);
            chain = road.chain;
            arc = new double[chain.size()];
            for (int i = 1; i < chain.size(); i++) arc[i] = arc[i - 1] + dist(chain.get(i - 1), chain.get(i));
            for (int i = 0; i + 1 < chain.size(); i++) {
                MapNode p = chain.get(i), q = chain.get(i + 1);
                if ((p == bestLink[0] && q == bestLink[1]) || (p == bestLink[1] && q == bestLink[0])) {
                    crossingArc = arc[i] + Math.hypot(crossing.getX() - p.x, crossing.getY() - p.z);
                    flowsForward = p == bestLink[0];
                    break;
                }
            }
            oneWay = LinkKinds.kindOf(bestLink[0], bestLink[1]) == LinkType.ONE_WAY;
        }

        private static double dist(MapNode a, MapNode b) { return Math.hypot(b.x - a.x, b.z - a.z); }

        // {s along the axis, t along the link}, or null
        private double[] intersect(MapNode a, MapNode b) {
            double ex = b.x - a.x, ez = b.z - a.z;
            double den = u.getX() * ez - u.getY() * ex;
            if (Math.abs(den) < 1e-12) return null;
            double wx = a.x - in.garage.getX(), wz = a.z - in.garage.getY();
            double s = (wx * ez - wz * ex) / den;
            double t = (wx * u.getY() - wz * u.getX()) / den;
            if (s <= 1e-9 || t < 0 || t > 1) return null;
            return new double[]{s, t};
        }

        ReverseParkingPlan.RoadLine roadLine() {
            double lo = arc[0] + JUNCTION_MARGIN, hi = arc[arc.length - 1] - JUNCTION_MARGIN;
            return new ReverseParkingPlan.RoadLine(chain, arc, crossingArc, crossingArc - lo, hi - crossingArc);
        }

        // the curves the road takes: both on each side of a two-way road; on a one-way road the
        // entry upstream and the exit downstream
        List<Role> roles() {
            ReverseParkingPlan.RoadLine line = roadLine();
            List<Role> roles = new ArrayList<>();
            for (boolean before : new boolean[]{true, false}) {
                if (line.limit(before) < MIN_ROAD) continue;
                boolean upstream = before == flowsForward;
                if (!oneWay || upstream) roles.add(before ? Role.ENTRY_BEFORE : Role.ENTRY_AFTER);
                if (!oneWay || !upstream) roles.add(before ? Role.EXIT_BEFORE : Role.EXIT_AFTER);
            }
            return roles;
        }

        double clampDistance(Role role, double d) {
            return Math.max(MIN_ROAD, Math.min(roadLine().limit(role.isBefore()), d));
        }

        // the smallest distance on the grid that keeps this curve's radius, else the one with the largest radius
        double search(Role role) {
            double best = 0.5 * in.radius, bestRadius = -1;
            for (double a = 0.5 * in.radius; a <= 4 * in.radius + 1e-9; a += JOINT_STEP) {
                double r = curve(joint(role, a, false)).minRadius;
                if (r >= in.radius * (1 - 1e-9)) return clampDistance(role, a);
                if (r > bestRadius) {
                    bestRadius = r;
                    best = a;
                }
            }
            return clampDistance(role, best);
        }

        // keeps the entry and the exit joint of a side JOINT_GAP apart: the one the user did not
        // place moves (the exit first, further from the crossing when there is road for it)
        void separate(Map<Role, Double> d) {
            for (Role[] side : new Role[][]{{Role.ENTRY_BEFORE, Role.EXIT_BEFORE}, {Role.ENTRY_AFTER, Role.EXIT_AFTER}}) {
                Double in = d.get(side[0]), out = d.get(side[1]);
                if (in == null || out == null || Math.abs(in - out) >= JOINT_GAP - 1e-9) continue;
                boolean outFixed = this.in.joints != null && this.in.joints.containsKey(side[1]);
                boolean inFixed = this.in.joints != null && this.in.joints.containsKey(side[0]);
                Role moving = !outFixed || inFixed ? side[1] : side[0];
                double other = moving == side[1] ? in : out;
                double limit = roadLine().limit(side[0].isBefore());
                double away = other + JOINT_GAP <= limit ? other + JOINT_GAP : other - JOINT_GAP;
                if (away >= MIN_ROAD) d.put(moving, away);
            }
        }

        Curve curve(Joint j) {
            Point2D back = new Point2D.Double(-u.getX(), -u.getY());
            if (j.role.isEntry()) {
                Point2D ctl = TangentJunction.controlPoint(j.position, j.towardsCrossing, align, back);
                return new Curve(j.role, j, j.position, ctl == null ? crossing : ctl, align);
            }
            Point2D ctl = TangentJunction.controlPoint(door, u, j.position, j.towardsCrossing);
            return new Curve(j.role, j, door, ctl == null ? crossing : ctl, j.position);
        }

        Joint joint(Role role, double distance, boolean withEnd) {
            boolean before = role.isBefore();
            double lo = arc[0] + JUNCTION_MARGIN, hi = arc[arc.length - 1] - JUNCTION_MARGIN;
            double s = before ? Math.max(lo, crossingArc - distance) : Math.min(hi, crossingArc + distance);
            return joint(s, role, withEnd);
        }

        // the joint at an arc length along the road's chain
        private Joint joint(double s, Role role, boolean withEnd) {
            boolean before = role.isBefore();
            int k = 0;
            while (k + 2 < arc.length && arc[k + 1] < s) k++;
            MapNode p = chain.get(k), q = chain.get(k + 1);
            double len = arc[k + 1] - arc[k];
            double t = len < 1e-12 ? 0 : (s - arc[k]) / len;
            Point2D pos = new Point2D.Double(p.x + t * (q.x - p.x), p.z + t * (q.z - p.z));
            double dx = (q.x - p.x) / len, dz = (q.z - p.z) / len;
            Point2D towards = before ? new Point2D.Double(dx, dz) : new Point2D.Double(-dx, -dz);
            MapNode[] f = LinkKinds.oriented(p, q);
            int flag = MapNode.NODE_FLAG_REGULAR;
            if (f != null) {
                boolean secondary = LinkKinds.kindOf(f[0], f[1]) == LinkType.TWO_WAY
                        ? MapNode.isSubprio(f[0].flag) || MapNode.isSubprio(f[1].flag) : MapNode.isSubprio(f[1].flag);
                flag = secondary ? MapNode.NODE_FLAG_SUBPRIO : MapNode.NODE_FLAG_REGULAR;
            }
            LinkEnd end = null;
            if (withEnd) {
                MapNode near = t * len <= in.overlap ? p : ((1 - t) * len <= in.overlap ? q : null);
                if (near != null) {
                    end = LinkEnd.at(near);
                    pos = new Point2D.Double(near.x, near.z);
                } else {
                    MapNode a = f == null ? p : f[0], b = f == null ? q : f[1];
                    double ta = a == p ? t : 1 - t;
                    end = LinkEnd.onLink(ConnectionSplitter.hitAt(a, b, ta));
                }
            }
            return new Joint(role, end, pos, towards, flag);
        }
    }
}
