package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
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

    /** As {@link #build(TestTrackLayout, Placement, double, Point2D)} without the access road (a short stub stays). */
    public static List<MapNode> build(TestTrackLayout layout, Placement placement, double y) {
        return build(layout, placement, y, null);
    }

    /**
     * @param shop where the access road ends with the "TT Shop" destination (world x, z), or null for none
     */
    public static List<MapNode> build(TestTrackLayout layout, Placement placement, double y, Point2D shop) {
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
            if (shop != null) {
                List<Point2D> road = accessRoad(placement, layout.accessStart, shop);
                MapNode prev = null;
                for (Point2D p : road) {
                    MapNode n = node(p, y, nodes, byPosition);
                    if (prev != null) LinkKinds.set(prev, n, LinkType.TWO_WAY);
                    prev = n;
                }
                prev.createMapMarker(TestCourses.SHOP, TestCourses.GROUP);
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

    /** The run-out from the access junction before the access road bends towards the shop. */
    public static final double ACCESS_RUN = 15;

    /**
     * The access road, world (x, z): from the layout's access start (heading the local south),
     * a run-out, an S-bend of {@link TestTrackLayout#BEND} arcs to the shop's line, then straight
     * to the shop. Placed like a safe lane: no link over 12 m, no node turn over 30 degrees.
     */
    static List<Point2D> accessRoad(Placement placement, Point2D accessStart, Point2D shop) {
        Point2D a = placement.world(accessStart), b = placement.world(new Point2D.Double(accessStart.getX(), accessStart.getY() - 1));
        // the map frame of LaneShape: x east, y north = -z
        double hx = b.getX() - a.getX(), hy = -(b.getY() - a.getY());
        double tx = shop.getX() - a.getX(), ty = -shop.getY() + a.getY();
        double along = tx * hx + ty * hy, lat = tx * hy - ty * hx;
        double r = TestTrackLayout.BEND, side = Math.signum(lat), off = Math.abs(lat);
        LaneShape s = new LaneShape(a.getX(), -a.getY(), hx, hy);
        double rest;
        if (off < 0.5) {
            rest = along;
        } else if (off >= 2 * r) {
            s.straight(ACCESS_RUN).arc(r, 90 * side).straight(off - 2 * r).arc(r, -90 * side);
            rest = along - ACCESS_RUN - 2 * r;
        } else {
            double theta = Math.acos(1 - off / (2 * r));
            s.straight(ACCESS_RUN).arc(r, Math.toDegrees(theta) * side).arc(r, -Math.toDegrees(theta) * side);
            rest = along - ACCESS_RUN - 2 * r * Math.sin(theta);
        }
        if (rest < 0) throw new IllegalArgumentException("the shop lies too close to or behind the access junction");
        s.straight(rest);
        List<Point2D> out = new ArrayList<>();
        for (Point2D p : LanePlacer.place(s, LanePlacer.Variant.SAFE)) out.add(new Point2D.Double(p.getX(), -p.getY()));
        return out;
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
