package AutoDriveEditor.Classes.Manoeuvres;

import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.Classes.Links.PendingPathSet;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Curve;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Joint;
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
 * Apply is then the pending paths' own Apply, one undo step.
 */
public final class ReverseParkingWriter {

    public static final String MARKER_GROUP = "All";
    /** The reverse line has no node closer than this to the crossing: one link spans the road. */
    public static final double CROSSING_GAP = 3;
    /** Nor closer than this to Align. */
    public static final double ALIGN_GAP = 1.5;
    // a stop closer than this to the turnaround or the door is left out
    private static final double MIN_STEP = 0.5;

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
        set.add(new PendingPath(garage, door).withFixedType(LinkType.REVERSE_PLUS_ONE_WAY));
        reverseLine(set, plan, turnaround, door);
        set.add(new PendingPath(align, turnaround).withFixedType(LinkType.ONE_WAY));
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
    private static void reverseLine(PendingPathSet set, ReverseParkingPlan plan, LinkEnd turnaround, LinkEnd door) {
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
        LinkEnd prev = turnaround;
        for (double[] z : merged) {
            // the stop before the zone (on the turnaround's side), then the one after it
            if (z[1] < sT - MIN_STEP) {
                LinkEnd hi = LinkEnd.newAt(plan.garage.getX() + z[1] * ux, plan.garage.getY() + z[1] * uz);
                set.add(new PendingPath(prev, hi).withFixedType(LinkType.REVERSE));
                prev = hi;
            }
            LinkEnd lo = z[0] > sM + MIN_STEP ? LinkEnd.newAt(plan.garage.getX() + z[0] * ux, plan.garage.getY() + z[0] * uz) : door;
            set.add(new PendingPath(prev, lo).withFixedType(LinkType.REVERSE).withoutIntermediates());
            prev = lo;
            if (lo == door) break;
        }
        if (prev != door) set.add(new PendingPath(prev, door).withFixedType(LinkType.REVERSE));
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
