package AutoDriveEditor.Classes.Manoeuvres;

import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.Classes.Links.PendingPathSet;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Curve;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Joint;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;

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

    private ReverseParkingWriter() {}

    /**
     * @param garage     the garage end (an existing node or a new one)
     * @param turnaround the turnaround end
     * @param door       the door end, a new node at {@code plan.door}
     * @param markerName the destination to create on the garage when it has none, or null
     */
    public static PendingPathSet paths(ReverseParkingPlan plan, LinkEnd garage, LinkEnd turnaround, LinkEnd door, String markerName) {
        PendingPathSet set = new PendingPathSet();
        set.add(new PendingPath(garage, door).withFixedType(LinkType.REVERSE_PLUS_ONE_WAY));
        reverseLine(set, plan, turnaround, door);
        for (Joint j : plan.joints) if (j.end.isNew()) j.end.withFlag(j.flag);
        for (Curve c : plan.curves) {
            PendingPath path = c.role.isEntry() ? new PendingPath(c.joint.end, turnaround) : new PendingPath(door, c.joint.end);
            path.withFixedType(LinkType.ONE_WAY);
            set.add(path);
            path.makeCurve(1);
            path.getCurve().setHandlePositions(Collections.singletonList(c.control));
        }
        if (markerName != null) set.setMarker(garage, markerName, MARKER_GROUP);
        return set;
    }

    // T -> M reversing, with a node on each side of the road so that no node lands on it
    private static void reverseLine(PendingPathSet set, ReverseParkingPlan plan, LinkEnd turnaround, LinkEnd door) {
        List<LinkEnd> stops = new ArrayList<>();
        stops.add(turnaround);
        if (plan.crossing != null) {
            double ux = plan.turnaround.getX() - plan.garage.getX(), uz = plan.turnaround.getY() - plan.garage.getY();
            double l = Math.hypot(ux, uz);
            ux /= l;
            uz /= l;
            double cx = plan.crossing.getX(), cz = plan.crossing.getY();
            if (plan.turnaround.distance(plan.crossing) > CROSSING_GAP + 0.5) stops.add(LinkEnd.newAt(cx + CROSSING_GAP * ux, cz + CROSSING_GAP * uz));
            if (plan.door.distance(plan.crossing) > CROSSING_GAP + 0.5) stops.add(LinkEnd.newAt(cx - CROSSING_GAP * ux, cz - CROSSING_GAP * uz));
        }
        stops.add(door);
        for (int i = 0; i + 1 < stops.size(); i++) set.add(new PendingPath(stops.get(i), stops.get(i + 1)).withFixedType(LinkType.REVERSE));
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
