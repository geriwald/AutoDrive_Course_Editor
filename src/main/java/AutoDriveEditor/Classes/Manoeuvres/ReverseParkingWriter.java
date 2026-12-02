package AutoDriveEditor.Classes.Manoeuvres;

import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.Classes.Links.PendingPathSet;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Curve;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Joint;
import AutoDriveEditor.GUI.Checks.ChecksRunner;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Turns a reverse parking plan into pending paths with their fixed link types (spec 4.1): entry
 * curves one-way from the road to the turnaround, a reverse line from the turnaround to the door,
 * Reverse + one-way from the garage to the door, exit curves one-way from the door to the road.
 * Apply is then the pending paths' own Apply, one undo step. The straight legs (the garage stretch,
 * Align to the turnaround, the reverse line) get no node but their required stops (spec 16.9).
 */
public final class ReverseParkingWriter {

    public static final String MARKER_GROUP = "All";
    /** The reverse line has no node closer than this to the crossing: one link spans the road. */
    public static final double CROSSING_GAP = 3;
    /** Nor closer than this to Align. */
    public static final double ALIGN_GAP = 1.5;
    // a stop closer than this to the turnaround or the door is left out
    private static final double MIN_STEP = 0.5;
    /** A straight leg longer than the Checks' long-link limit is cut in equal links, so no check flags it. */
    static final double MAX_STRAIGHT_LINK = ChecksRunner.LONG_SEGMENT_METRES;

    private ReverseParkingWriter() {}

    /**
     * @param garage     the garage end (an existing node or a new one)
     * @param turnaround the turnaround end
     * @param door       the door end, a new node at {@code plan.door}
     * @param align      the Align end, a new node at {@code plan.align}
     * @param markerName the destination to create on the garage when it has none, or null
     */
    public static PendingPathSet paths(ReverseParkingPlan plan, LinkEnd garage, LinkEnd turnaround, LinkEnd door, LinkEnd align, String markerName) {
        PendingPathSet set = new PendingPathSet();
        straight(set, garage, door, LinkType.REVERSE_PLUS_ONE_WAY);
        LinkEnd afterCusp = reverseLine(set, plan, turnaround, door);
        LinkEnd beforeCusp = straight(set, align, turnaround, LinkType.ONE_WAY);
        // only with assertions on (tests): in the editor the plan's warning tells the user, and Apply stays allowed
        assert cuspChecked(point(beforeCusp), point(turnaround), point(afterCusp));
        for (Joint j : plan.joints) if (j.end.isNew()) j.end.withFlag(j.flag);
        for (Curve c : plan.curves) {
            PendingPath path = c.role.isEntry() ? new PendingPath(c.joint.end, align) : new PendingPath(door, c.joint.end);
            path.withFixedType(LinkType.ONE_WAY);
            set.add(path);
            path.makeCurve(1);
            path.getCurve().setHandlePositions(Collections.singletonList(c.control));
        }
        if (markerName != null) set.setMarker(garage, markerName, MARKER_GROUP);
        return set;
    }

    /**
     * T -> door reversing. No node of it lies within {@link #ALIGN_GAP} of Align or
     * {@link #CROSSING_GAP} of the crossing: one link spans each of those zones. Through Align it
     * would give Align a reverse outgoing link, and AutoDrive could then reverse from Align
     * without driving to T (spec 16.4); on the road a node looks like a junction.
     */
    private static LinkEnd reverseLine(PendingPathSet set, ReverseParkingPlan plan, LinkEnd turnaround, LinkEnd door) {
        double ux = plan.turnaround.getX() - plan.garage.getX(), uz = plan.turnaround.getY() - plan.garage.getY();
        double l = Math.hypot(ux, uz);
        ux /= l;
        uz /= l;
        double sT = l, sM = along(plan, plan.door, ux, uz);
        // the zones, merged, from the turnaround towards the door
        List<double[]> zones = new ArrayList<>();
        zones.add(new double[]{along(plan, plan.align, ux, uz) - ALIGN_GAP, along(plan, plan.align, ux, uz) + ALIGN_GAP});
        if (plan.crossing != null) {
            double sX = along(plan, plan.crossing, ux, uz);
            zones.add(new double[]{sX - CROSSING_GAP, sX + CROSSING_GAP});
        }
        zones.sort((p, q) -> Double.compare(q[1], p[1]));
        List<double[]> merged = new ArrayList<>();
        for (double[] z : zones) {
            double[] last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
            if (last != null && z[1] >= last[0]) last[0] = Math.min(last[0], z[0]);
            else merged.add(new double[]{z[0], z[1]});
        }
        LinkEnd prev = turnaround, first = null;
        for (double[] z : merged) {
            // the stop before the zone (on the turnaround's side), then the one after it
            if (z[1] < sT - MIN_STEP) {
                LinkEnd hi = LinkEnd.newAt(plan.garage.getX() + z[1] * ux, plan.garage.getY() + z[1] * uz);
                straight(set, prev, hi, LinkType.REVERSE);
                if (first == null) first = hi;
                prev = hi;
            }
            LinkEnd lo = z[0] > sM + MIN_STEP ? LinkEnd.newAt(plan.garage.getX() + z[0] * ux, plan.garage.getY() + z[0] * uz) : door;
            set.add(new PendingPath(prev, lo).withFixedType(LinkType.REVERSE).withoutIntermediates());
            if (first == null) first = lo;
            prev = lo;
            if (lo == door) break;
        }
        if (prev != door) straight(set, prev, door, LinkType.REVERSE);
        return first == null ? door : first;
    }

    /**
     * A straight leg as links with no node between the ends, cut in equal links only when it is
     * longer than {@link #MAX_STRAIGHT_LINK}. Returns the end just before {@code to}.
     */
    private static LinkEnd straight(PendingPathSet set, LinkEnd from, LinkEnd to, LinkType type) {
        double fx = from.getX(), fz = from.getZ(), dx = to.getX() - fx, dz = to.getZ() - fz;
        int pieces = Math.max(1, (int) Math.ceil(Math.hypot(dx, dz) / MAX_STRAIGHT_LINK - 1e-9));
        LinkEnd prev = from;
        for (int i = 1; i <= pieces; i++) {
            LinkEnd next = i == pieces ? to : LinkEnd.newAt(fx + dx * i / pieces, fz + dz * i / pieces);
            set.add(new PendingPath(prev, next).withFixedType(type).withoutIntermediates());
            if (i < pieces) prev = next;
        }
        return prev;
    }

    private static Point2D point(LinkEnd e) { return new Point2D.Double(e.getX(), e.getZ()); }

    private static boolean cuspChecked(Point2D before, Point2D cusp, Point2D after) {
        checkCusp(before, cusp, after);
        return true;
    }

    /**
     * Fails unless the turn at the turnaround, between the forward link arriving there and the
     * first reverse link, is over {@link ReverseParkingPlanner#AD_CUSP_MIN_TURN}: under it
     * AutoDrive does not treat the node as a cusp (spec 16.9).
     */
    static void checkCusp(Point2D before, Point2D cusp, Point2D after) {
        double turn = ReverseParkingPlanner.turnDegrees(before, cusp, after);
        if (!(turn > ReverseParkingPlanner.AD_CUSP_MIN_TURN)) {
            throw new AssertionError(String.format(java.util.Locale.ROOT,
                    "cusp turn %.1f degrees is not over %.0f: AutoDrive would not reverse there", turn, ReverseParkingPlanner.AD_CUSP_MIN_TURN));
        }
    }

    private static double along(ReverseParkingPlan plan, Point2D p, double ux, double uz) {
        return (p.getX() - plan.garage.getX()) * ux + (p.getY() - plan.garage.getY()) * uz;
    }

    /** "Garage", or "Garage 2", "Garage 3"… when a destination already has that name. */
    public static String uniqueMarkerName(String base, Collection<MapNode> network) {
        for (int i = 1; ; i++) {
            String name = i == 1 ? base : base + " " + i;
            boolean taken = false;
            for (MapNode n : network) {
                if (n.hasMapMarker() && n.getMarkerName().equals(name)) {
                    taken = true;
                    break;
                }
            }
            if (!taken) return name;
        }
    }
}
