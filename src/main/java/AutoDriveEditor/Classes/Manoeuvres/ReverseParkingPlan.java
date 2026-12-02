package AutoDriveEditor.Classes.Manoeuvres;

import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.PathWalk;

import java.awt.geom.Point2D;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import java.util.List;

/**
 * What {@link ReverseParkingPlanner} computed for one reverse parking: the four points, the road
 * and its two joints, the curves, and what stops it from being written. Read-only.
 */
public final class ReverseParkingPlan {

    /** The rules of spec section 4.6 that block Apply. */
    public enum Problem { NO_ROAD, TURNAROUND_NOT_FREE, ON_ROAD, TOO_CLOSE, NOT_ENOUGH_ROAD, ALIGN_NO_ROOM }

    /** The Align–Turnaround measure against the rig length: green, amber (75 % or more), red (a warning). */
    public enum Measure { LONG_ENOUGH, SHORT, TOO_SHORT }

    /** Which curve: entries go from a joint to Align, exits from the door to a joint. */
    public enum Role {
        ENTRY_BEFORE, ENTRY_AFTER, EXIT_BEFORE, EXIT_AFTER;

        public boolean isEntry() { return this == ENTRY_BEFORE || this == ENTRY_AFTER; }

        /** True for the joint before the crossing in the road's chain order. */
        public boolean isBefore() { return this == ENTRY_BEFORE || this == EXIT_BEFORE; }
    }

    /** A point where one curve meets the road; every curve has its own (spec 16.7). */
    public static final class Joint {
        public final Role role;
        /** An existing road node, or a new node inserted on a road link. */
        public final LinkEnd end;
        public final Point2D position;
        /** Unit direction along the road, towards the crossing. */
        public final Point2D towardsCrossing;
        /** The flag a new joint node takes: the road's (spec 4.4). */
        public final int flag;
        /** True for the joint before the crossing in the road's chain order. */
        public final boolean before;

        Joint(Role role, LinkEnd end, Point2D position, Point2D towardsCrossing, int flag) {
            this.role = role;
            this.end = end;
            this.position = position;
            this.towardsCrossing = towardsCrossing;
            this.flag = flag;
            this.before = role.isBefore();
        }
    }

    /** A quadratic Bézier from {@code from} to {@code to}, with one control point. */
    public static final class Curve {
        public final Role role;
        public final Joint joint;
        public final Point2D from, control, to;
        public final double minRadius;

        Curve(Role role, Joint joint, Point2D from, Point2D control, Point2D to) {
            this.role = role;
            this.joint = joint;
            this.from = from;
            this.control = control;
            this.to = to;
            this.minRadius = ReverseParkingPlanner.minRadius(from, control, to);
        }
    }

    public final Point2D garage, door, align, turnaround;
    public final double rigLength;
    /** Where the axis crosses the road, or null without a road. */
    public final Point2D crossing;
    /** The road's path, or null. */
    public final PathWalk.Path road;
    /** The road link the axis crosses, in its forward order, or null. */
    public final MapNode[] crossingLink;
    public final boolean oneWay;
    /** The road as a polyline with arc lengths, for sliding joints; null without a road. */
    public final RoadLine roadLine;
    /** The distance along the road from the crossing to each curve's joint. */
    public final Map<Role, Double> distances;
    public final List<Joint> joints;
    public final List<Curve> curves;
    /** The smallest curvature radius over every curve; infinity without curves. */
    public final double tightest;
    public final EnumSet<Problem> problems;
    /** No main road crosses the axis but a secondary one does: secondary roads (Shift) would give a road (spec 16.8). */
    public final boolean secondaryRoadCrosses;

    ReverseParkingPlan(Point2D garage, Point2D door, Point2D align, Point2D turnaround, double rigLength, Point2D crossing, PathWalk.Path road,
                       MapNode[] crossingLink, boolean oneWay, RoadLine roadLine, Map<Role, Double> distances, List<Joint> joints,
                       List<Curve> curves, EnumSet<Problem> problems, boolean secondaryRoadCrosses) {
        this.garage = garage;
        this.door = door;
        this.align = align;
        this.turnaround = turnaround;
        this.rigLength = rigLength;
        this.crossing = crossing;
        this.road = road;
        this.crossingLink = crossingLink;
        this.oneWay = oneWay;
        this.roadLine = roadLine;
        this.distances = Collections.unmodifiableMap(distances);
        this.joints = Collections.unmodifiableList(joints);
        this.curves = Collections.unmodifiableList(curves);
        double t = Double.POSITIVE_INFINITY;
        for (Curve c : curves) t = Math.min(t, c.minRadius);
        this.tightest = t;
        this.problems = problems;
        this.secondaryRoadCrosses = secondaryRoadCrosses;
    }

    public boolean isValid() { return problems.isEmpty(); }

    /** The joint of a curve, or null when the road has no such curve. */
    public Joint joint(Role role) {
        for (Joint j : joints) if (j.role == role) return j;
        return null;
    }

    /** The road's chain with arc lengths: where a joint slides, and how far it may go. */
    public static final class RoadLine {
        public final List<MapNode> chain;
        private final double[] arc;
        public final double crossingArc;
        private final double limitBefore, limitAfter;

        RoadLine(List<MapNode> chain, double[] arc, double crossingArc, double limitBefore, double limitAfter) {
            this.chain = chain;
            this.arc = arc;
            this.crossingArc = crossingArc;
            this.limitBefore = limitBefore;
            this.limitAfter = limitAfter;
        }

        /** How far from the crossing a joint on that side may go. */
        public double limit(boolean before) { return before ? limitBefore : limitAfter; }

        /** The distance from the crossing, on one side, of the road point nearest to {@code p}; negative on the other side. */
        public double distanceOf(Point2D p, boolean before) {
            double best = Double.POSITIVE_INFINITY, s = crossingArc;
            for (int i = 0; i + 1 < chain.size(); i++) {
                MapNode a = chain.get(i), b = chain.get(i + 1);
                double ex = b.x - a.x, ez = b.z - a.z, l2 = ex * ex + ez * ez;
                double t = l2 < 1e-12 ? 0 : Math.max(0, Math.min(1, ((p.getX() - a.x) * ex + (p.getY() - a.z) * ez) / l2));
                double d = Math.hypot(a.x + t * ex - p.getX(), a.z + t * ez - p.getY());
                if (d < best) {
                    best = d;
                    s = arc[i] + t * (arc[i + 1] - arc[i]);
                }
            }
            return before ? crossingArc - s : s - crossingArc;
        }

        /** The road point at a distance from the crossing on one side. */
        public Point2D pointAt(double distance, boolean before) {
            double s = before ? crossingArc - distance : crossingArc + distance;
            int k = 0;
            while (k + 2 < arc.length && arc[k + 1] < s) k++;
            MapNode p = chain.get(k), q = chain.get(k + 1);
            double len = arc[k + 1] - arc[k], t = len < 1e-12 ? 0 : (s - arc[k]) / len;
            return new Point2D.Double(p.x + t * (q.x - p.x), p.z + t * (q.z - p.z));
        }

        /** The distance from the crossing of a node of the road on one side, or NaN when it is not on the road. */
        public double distanceOfNode(MapNode n, boolean before) {
            int i = chain.indexOf(n);
            if (i < 0) return Double.NaN;
            return before ? crossingArc - arc[i] : arc[i] - crossingArc;
        }
    }

    /** The distance from Align to the turnaround, the straight the vehicle aligns on. */
    public double alignSpan() { return align.distance(turnaround); }

    /** The reverse leg's length, from the cusp (the turnaround) to the garage; it is straight (spec 16.9). */
    public double reverseLeg() { return turnaround.distance(garage); }

    /** What AutoDrive needs to back a rig in: its 9 m waypoint reach plus the rig. */
    public double reverseLegNeeded() { return ReverseParkingPlanner.AD_REVERSE_REACH + rigLength; }

    /** A warning, not a blocker: the reverse leg is shorter than AutoDrive needs. */
    public boolean reverseLegShort() { return reverseLeg() < reverseLegNeeded() - 1e-9; }

    /** The turn at the turnaround between the forward straight from Align and the reverse line towards the door. */
    public double cuspTurn() { return ReverseParkingPlanner.turnDegrees(align, turnaround, door); }

    /** A warning, not a blocker: AutoDrive would not see the turnaround as a cusp. */
    public boolean cuspTooFlat() { return !(cuspTurn() > ReverseParkingPlanner.AD_CUSP_MIN_TURN); }

    public Measure measure() {
        double span = alignSpan();
        if (span >= rigLength - 1e-9) return Measure.LONG_ENOUGH;
        return span >= 0.75 * rigLength - 1e-9 ? Measure.SHORT : Measure.TOO_SHORT;
    }
}
