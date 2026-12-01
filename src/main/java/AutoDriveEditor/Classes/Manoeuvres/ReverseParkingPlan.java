package AutoDriveEditor.Classes.Manoeuvres;

import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.PathWalk;

import java.awt.geom.Point2D;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

/**
 * What {@link ReverseParkingPlanner} computed for one reverse parking: the four points, the road
 * and its two joints, the curves, and what stops it from being written. Read-only.
 */
public final class ReverseParkingPlan {

    /** The rules of spec section 4.6 that block Apply. */
    public enum Problem { NO_ROAD, TURNAROUND_NOT_FREE, ON_ROAD, TOO_CLOSE, NOT_ENOUGH_ROAD }

    /** Which curve: entries go from a joint to the turnaround, exits from the door to a joint. */
    public enum Role {
        ENTRY_BEFORE, ENTRY_AFTER, EXIT_BEFORE, EXIT_AFTER;

        public boolean isEntry() { return this == ENTRY_BEFORE || this == ENTRY_AFTER; }

        /** True for the joint before the crossing in the road's chain order. */
        public boolean isBefore() { return this == ENTRY_BEFORE || this == EXIT_BEFORE; }
    }

    /** A point where the curves meet the road. */
    public static final class Joint {
        /** An existing road node, or a new node inserted on a road link. */
        public final LinkEnd end;
        public final Point2D position;
        /** Unit direction along the road, towards the crossing. */
        public final Point2D towardsCrossing;
        /** The flag a new joint node takes: the road's (spec 4.4). */
        public final int flag;
        /** True for the joint before the crossing in the road's chain order. */
        public final boolean before;

        Joint(LinkEnd end, Point2D position, Point2D towardsCrossing, int flag, boolean before) {
            this.end = end;
            this.position = position;
            this.towardsCrossing = towardsCrossing;
            this.flag = flag;
            this.before = before;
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

    public final Point2D garage, door, turnaround;
    /** Where the axis crosses the road, or null without a road. */
    public final Point2D crossing;
    /** The road's path, or null. */
    public final PathWalk.Path road;
    /** The road link the axis crosses, in its forward order, or null. */
    public final MapNode[] crossingLink;
    public final boolean oneWay;
    /** The distance along the road from the crossing to the joints that was chosen. */
    public final double jointDistance;
    public final List<Joint> joints;
    public final List<Curve> curves;
    /** The smallest curvature radius over every curve; infinity without curves. */
    public final double tightest;
    public final EnumSet<Problem> problems;

    ReverseParkingPlan(Point2D garage, Point2D door, Point2D turnaround, Point2D crossing, PathWalk.Path road,
                       MapNode[] crossingLink, boolean oneWay, double jointDistance, List<Joint> joints,
                       List<Curve> curves, EnumSet<Problem> problems) {
        this.garage = garage;
        this.door = door;
        this.turnaround = turnaround;
        this.crossing = crossing;
        this.road = road;
        this.crossingLink = crossingLink;
        this.oneWay = oneWay;
        this.jointDistance = jointDistance;
        this.joints = Collections.unmodifiableList(joints);
        this.curves = Collections.unmodifiableList(curves);
        double t = Double.POSITIVE_INFINITY;
        for (Curve c : curves) t = Math.min(t, c.minRadius);
        this.tightest = t;
        this.problems = problems;
    }

    public boolean isValid() { return problems.isEmpty(); }
}
