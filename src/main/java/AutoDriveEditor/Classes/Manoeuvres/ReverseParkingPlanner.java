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
    /** Align stays this far past the crossing… */
    public static final double ALIGN_CLEARANCE = 3;
    /** …and this far before the turnaround. */
    public static final double ALIGN_BEFORE_TURNAROUND = 1;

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
        public double radius;
        /** The vehicle's length: Align's default distance from the turnaround, and the measure's reference. */
        public double rigLength;
        /** A joint within this distance of a road node uses that node. */
        public double overlap;
        public Collection<MapNode> network;
    }

    private ReverseParkingPlanner() {}

    public static ReverseParkingPlan plan(Input in) {
        Context c = new Context(in);
        if (c.chain == null) {
            return new ReverseParkingPlan(in.garage, c.door, c.align, in.turnaround, in.rigLength, null, null, null, false, 0,
                    Collections.emptyList(), Collections.emptyList(), c.problems);
        }
        double best = -1, bestRadius = -1;
        for (double a = 0.5 * in.radius; a <= 4 * in.radius + 1e-9; a += JOINT_STEP) {
            double r = c.tightest(a);
            if (r >= in.radius * (1 - 1e-9)) {
                best = a;
                break;
            }
            if (r > bestRadius) {
                bestRadius = r;
                best = a;
            }
        }
        List<Joint> joints = new ArrayList<>();
        List<Curve> curves = new ArrayList<>();
        c.build(best, joints, curves, true);
        return new ReverseParkingPlan(in.garage, c.door, c.align, in.turnaround, in.rigLength, c.crossing, c.road, c.crossingLink,
                c.oneWay, best, joints, curves, c.problems);
    }

    /** The smallest curvature radius of the curves for one joint distance (tests). */
    static double tightest(Input in, double jointDistance) {
        Context c = new Context(in);
        return c.chain == null ? Double.POSITIVE_INFINITY : c.tightest(jointDistance);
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
        boolean oneWay, flowsForward;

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
        // links of the picked road
        private void findRoad() {
            PathWalk walk = new PathWalk(in.network);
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
                if (hit[0] < bestS) {
                    bestS = hit[0];
                    bestLink = f;
                    bestPoint = at(hit[0]);
                }
            }
            if (bestLink == null) return;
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

        double tightest(double a) {
            List<Curve> curves = new ArrayList<>();
            build(a, new ArrayList<>(), curves, false);
            double r = Double.POSITIVE_INFINITY;
            for (Curve c : curves) r = Math.min(r, c.minRadius);
            return r;
        }

        void build(double a, List<Joint> joints, List<Curve> curves, boolean withEnds) {
            double lo = arc[0] + JUNCTION_MARGIN, hi = arc[arc.length - 1] - JUNCTION_MARGIN;
            Joint before = crossingArc - lo >= MIN_ROAD ? joint(Math.max(lo, crossingArc - a), true, withEnds) : null;
            Joint after = hi - crossingArc >= MIN_ROAD ? joint(Math.min(hi, crossingArc + a), false, withEnds) : null;
            Point2D t = align;
            Point2D back = new Point2D.Double(-u.getX(), -u.getY());
            for (Joint j : new Joint[]{before, after}) {
                if (j == null) continue;
                // on a one-way road the upstream joint takes the entry, the downstream one the exit
                boolean upstream = j.before == flowsForward;
                boolean entry = !oneWay || upstream, exit = !oneWay || !upstream;
                if (!entry && !exit) continue;
                joints.add(j);
                if (entry) {
                    Point2D ctl = TangentJunction.controlPoint(j.position, j.towardsCrossing, t, back);
                    curves.add(new Curve(j.before ? Role.ENTRY_BEFORE : Role.ENTRY_AFTER, j, j.position, ctl == null ? crossing : ctl, t));
                }
                if (exit) {
                    Point2D ctl = TangentJunction.controlPoint(door, u, j.position, j.towardsCrossing);
                    curves.add(new Curve(j.before ? Role.EXIT_BEFORE : Role.EXIT_AFTER, j, door, ctl == null ? crossing : ctl, j.position));
                }
            }
        }

        // the joint at an arc length along the road's chain
        private Joint joint(double s, boolean before, boolean withEnd) {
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
            return new Joint(end, pos, towards, flag, before);
        }
    }
}
