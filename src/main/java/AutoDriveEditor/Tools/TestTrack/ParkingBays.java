package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPathSet;
import AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlanner;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingWriter;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The reverse parking bays, one per vehicle preset, made by the editor's own
 * {@link ReverseParkingPlanner} and {@link ReverseParkingWriter} across a two-way road.
 * <p>
 * Sizes follow the research note (section 7.2): the door is the planner's default 10 m from the
 * garage, and the reverse leg from the road to the door is at least the rig length plus 3 m;
 * the turnaround leaves the rig length to align on plus about 1.5 radius for the entry curve.
 */
public final class ParkingBays {

    public static final double OVERLAP = 0.10;
    /** Past the furthest joint along the road, for the next bay's curves. */
    public static final double REACH_MARGIN = 4;

    private ParkingBays() {}

    /** Garage distance below the road. */
    public static double below(ManoeuvreVehicle v) {
        return ReverseParkingPlanner.DEFAULT_DOOR + Math.max(v.length + 3, 1.5 * v.radius + 1);
    }

    /** Turnaround distance above the road. */
    public static double above(ManoeuvreVehicle v) {
        return v.length + 1.5 * v.radius + ReverseParkingPlanner.ALIGN_BEFORE_TURNAROUND + 2;
    }

    /** The planner's input for a bay whose garage is a node of the network. */
    public static ReverseParkingPlanner.Input input(ManoeuvreVehicle v, MapNode garage, Point2D turnaround, Collection<MapNode> network) {
        ReverseParkingPlanner.Input in = new ReverseParkingPlanner.Input();
        in.garage = new Point2D.Double(garage.x, garage.z);
        in.garageNode = garage;
        in.turnaround = turnaround;
        in.radius = v.radius;
        in.rigLength = v.length;
        in.overlap = OVERLAP;
        in.network = network;
        return in;
    }

    /**
     * How far along the road the bay's curves reach from its axis, each way: planned on a long
     * straight two-way road, nothing written.
     */
    public static double reach(ManoeuvreVehicle v) {
        List<MapNode> road = new ArrayList<>();
        int id = 1;
        for (double x = -200; x <= 200; x += 10) road.add(new MapNode(id++, x, 0, 0, MapNode.NODE_FLAG_REGULAR, false));
        for (int i = 0; i + 1 < road.size(); i++) LinkKinds.set(road.get(i), road.get(i + 1), LinkType.TWO_WAY);
        MapNode garage = new MapNode(id, 0, 0, below(v), MapNode.NODE_FLAG_REGULAR, false);
        List<MapNode> network = new ArrayList<>(road);
        network.add(garage);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(input(v, garage, new Point2D.Double(0, -above(v)), network));
        double far = 0;
        for (double d : plan.distances.values()) far = Math.max(far, d);
        return far + REACH_MARGIN;
    }

    /**
     * Plans and writes one bay into {@code RoadMap.networkNodesList}; the garage node gets the
     * bay's destination.
     * @throws IllegalStateException when the planner reports a problem
     */
    public static ReverseParkingPlan write(ManoeuvreVehicle v, MapNode garage, Point2D turnaround, Collection<MapNode> network,
                                          String marker, String group, double y) {
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(input(v, garage, turnaround, network));
        if (!plan.isValid()) throw new IllegalStateException(marker + ": " + plan.problems);
        LinkEnd g = LinkEnd.at(garage);
        LinkEnd t = LinkEnd.newAt(turnaround.getX(), turnaround.getY());
        LinkEnd door = LinkEnd.newAt(plan.door.getX(), plan.door.getY());
        LinkEnd align = LinkEnd.newAt(plan.align.getX(), plan.align.getY());
        PendingPathSet.Settings settings = new PendingPathSet.Settings(LinkType.TWO_WAY, MapNode.NODE_FLAG_REGULAR,
                TestTrackLayout.ROAD_SPACING, OVERLAP);
        ReverseParkingWriter.paths(plan, g, t, door, align, null).apply(settings, (x, z) -> y);
        garage.createMapMarker(marker, group);
        return plan;
    }
}
