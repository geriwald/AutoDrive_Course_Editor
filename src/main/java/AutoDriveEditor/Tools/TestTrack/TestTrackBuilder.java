package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

/**
 * Turns a placed layout into map nodes: every node main, at one height, ids 1, 2, 3… in creation
 * order (the caller shifts them past an existing network). The parking bays are written by the
 * editor's reverse parking writer, which works on {@code RoadMap.networkNodesList}: that list is
 * swapped for the test network while building, then restored.
 */
public final class TestTrackBuilder {

    private TestTrackBuilder() {}

    public static List<ManoeuvreVehicle> vehicles() { return TestCourses.parkingVehicles(); }

    /** The squarest layout of the whole catalogue, the bays sized by a planner dry run. */
    public static TestTrackLayout layout() {
        return TestTrackLayout.build(TestCourses.all(), baySpecs());
    }

    /** Every row arrangement of the whole catalogue. */
    public static List<TestTrackLayout> candidates() {
        return TestTrackLayout.candidates(TestCourses.all(), baySpecs());
    }

    private static List<TestTrackLayout.BaySpec> baySpecs() {
        List<TestTrackLayout.BaySpec> bays = new ArrayList<>();
        for (ManoeuvreVehicle v : vehicles()) bays.add(new TestTrackLayout.BaySpec(v, ParkingBays.reach(v), ParkingBays.below(v), ParkingBays.above(v)));
        return bays;
    }

    public static List<MapNode> build(TestTrackLayout layout, Placement placement, double y) {
        LinkedList<MapNode> saved = RoadMap.networkNodesList;
        LinkedList<MapNode> nodes = new LinkedList<>();
        RoadMap.networkNodesList = nodes;
        try {
            Map<String, MapNode> byPosition = new HashMap<>();
            for (TestTrackLayout.Chain chain : layout.chains) {
                MapNode prev = null;
                for (int i = 0; i < chain.points.size(); i++) {
                    MapNode n = node(placement.world(chain.points.get(i)), y, nodes, byPosition);
                    if (prev != null) LinkKinds.set(prev, n, chain.type);
                    String marker = chain.markers.get(i);
                    if (marker != null) n.createMapMarker(marker, TestCourses.GROUP);
                    prev = n;
                }
            }
            for (TestTrackLayout.Bay bay : layout.bays) {
                MapNode garage = node(placement.world(bay.garage), y, nodes, byPosition);
                ParkingBays.write(bay.vehicle, garage, placement.world(bay.turnaround), nodes, bay.marker, TestCourses.GROUP, y);
            }
            return Collections.unmodifiableList(new ArrayList<>(nodes));
        } finally {
            RoadMap.networkNodesList = saved;
        }
    }

    private static MapNode node(Point2D w, double y, List<MapNode> nodes, Map<String, MapNode> byPosition) {
        String key = Math.round(w.getX() * 1000) + ":" + Math.round(w.getY() * 1000);
        MapNode n = byPosition.get(key);
        if (n == null) {
            n = MapNode.createMapNode(nodes.size() + 1, w.getX(), y, w.getY(), MapNode.NODE_FLAG_REGULAR, false);
            nodes.add(n);
            byPosition.put(key, n);
        }
        return n;
    }
}
