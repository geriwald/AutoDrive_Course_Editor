package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Manoeuvres.AutoDriveRouteRules;
import AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.Tools.TestTrack.TestCourses.Course;
import org.junit.BeforeClass;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.*;

import static org.junit.Assert.*;

/** The whole test network as built: ids, flags, height, link types, destinations, and the routes AutoDrive would drive. */
public class TestTrackNetworkTest {

    private static final double Y = 67;
    private static TestTrackLayout layout;
    private static List<MapNode> nodes;
    private static Map<String, MapNode> markers;
    private static LinkedList<MapNode> outside;
    private static Point2D shop;

    // a shop 200 m beyond the access junction and 40 m to its side, outside the area
    private static Point2D shopFor(Placement placement) {
        Point2D a = layout.accessStart;
        return placement.world(new Point2D.Double(a.getX() - 40, a.getY() - 200));
    }

    @BeforeClass
    public static void build() {
        AutoDriveEditor.GUI.TestEditor.setUp();
        outside = new LinkedList<>();
        RoadMap.networkNodesList = outside;
        layout = TestTrackBuilder.layout();
        Placement placement = new Placement(layout.bounds, 1000, -1500, false, false);
        shop = shopFor(placement);
        nodes = TestTrackBuilder.build(layout, placement, Y, shop);
        markers = new LinkedHashMap<>();
        for (MapNode n : nodes) if (n.hasMapMarker()) assertNull("one node per name", markers.put(n.getMarkerName(), n));
    }

    @Test
    public void theEditorsNetworkListIsLeftAsItWas() {
        assertSame(outside, RoadMap.networkNodesList);
        assertTrue(outside.isEmpty());
    }

    @Test
    public void idsRunFromOneInOrderAndEveryNodeIsMainAtTheHeight() {
        for (int i = 0; i < nodes.size(); i++) {
            MapNode n = nodes.get(i);
            assertEquals(i + 1, n.id);
            assertEquals(MapNode.NODE_FLAG_REGULAR, n.flag);
            assertEquals(Y, n.y, 1e-9);
        }
    }

    @Test
    public void everyNodeButTheAccessRoadLiesInTheArea() {
        Placement p = new Placement(layout.bounds, 1000, -1500, false, false);
        MapNode shopNode = markers.get(TestCourses.SHOP);
        List<MapNode> access = AutoDriveRouteRules.route(shopNode, markers.get(TestCourses.HUB));
        for (MapNode n : nodes) assertTrue(n.id + " out of the area", p.worldBounds().contains(n.x, n.z) || access.contains(n));
    }

    @Test
    public void theShopDestinationIsWhereAskedAtTheEndOfATwoWayAccessRoad() {
        MapNode s = markers.get(TestCourses.SHOP);
        assertEquals(shop.getX(), s.x, 1e-3);
        assertEquals(shop.getY(), s.z, 1e-3);
        assertEquals(1, s.outgoing.size());
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(s, s.outgoing.get(0)));
        List<MapNode> toHub = AutoDriveRouteRules.route(s, markers.get(TestCourses.HUB));
        int i = 0;
        // two-way from the shop up to the spine's slip arc
        while (LinkKinds.kindOf(toHub.get(i), toHub.get(i + 1)) == LinkType.TWO_WAY && i < 60) i++;
        assertTrue("access road length in nodes " + i, i > 15);
    }

    @Test
    public void theShopReachesTheHubAndEveryStartAndBack() {
        MapNode s = markers.get(TestCourses.SHOP), hub = markers.get(TestCourses.HUB);
        assertNotNull(AutoDriveRouteRules.route(s, hub));
        assertNotNull(AutoDriveRouteRules.route(hub, s));
        for (Course c : TestCourses.all()) {
            assertNotNull("shop -> " + c.name, AutoDriveRouteRules.route(s, markers.get(c.startMarker())));
            assertNotNull("hub -> " + c.name, AutoDriveRouteRules.route(hub, markers.get(c.startMarker())));
            assertNotNull(c.name + " end -> shop", AutoDriveRouteRules.route(markers.get(c.endMarker()), s));
        }
        for (ManoeuvreVehicle v : ManoeuvreVehicle.values()) assertNotNull(AutoDriveRouteRules.route(markers.get(TestCourses.parkMarker(v)), s));
    }

    @Test
    public void aSmallSideStepTakesTwoShallowArcsAndEndsOnTheShop() {
        Placement p = new Placement(layout.bounds, 0, 0, false, false);
        Point2D target = p.world(new Point2D.Double(layout.accessStart.getX() - 10, layout.accessStart.getY() - 100));
        List<Point2D> road = TestTrackBuilder.accessRoad(p, layout.accessStart, target);
        assertEquals(0, road.get(road.size() - 1).distance(target), 1e-6);
        for (int i = 0; i + 1 < road.size(); i++) assertTrue(road.get(i).distance(road.get(i + 1)) <= 12 + 1e-6);
        for (int i = 1; i + 1 < road.size(); i++) assertTrue(AutoDriveEditor.Classes.Curves.AdaptiveSpacing.turnDegrees(road.get(i - 1), road.get(i), road.get(i + 1)) <= 30 + 1e-6);
    }

    @Test
    public void noTwoNodesOverlap() {
        for (int i = 0; i < nodes.size(); i++) {
            for (int j = i + 1; j < nodes.size(); j++) {
                MapNode a = nodes.get(i), b = nodes.get(j);
                assertTrue(a.id + " and " + b.id + " overlap", Math.hypot(a.x - b.x, a.z - b.z) > 0.05);
            }
        }
    }

    @Test
    public void destinationsAreTheHubTheLaneEndsAndTheParkingsAllInTheTestTrackGroup() {
        List<String> expected = new ArrayList<>();
        expected.add(TestCourses.HUB);
        expected.add(TestCourses.SHOP);
        for (Course c : TestCourses.all()) {
            expected.add(c.startMarker());
            expected.add(c.endMarker());
        }
        for (ManoeuvreVehicle v : ManoeuvreVehicle.values()) expected.add(TestCourses.parkMarker(v));
        assertEquals(new TreeSet<>(expected), new TreeSet<>(markers.keySet()));
        assertEquals(34, markers.size());
        assertTrue(markers.containsKey("TT Park Tractor+trailer"));
        for (MapNode n : markers.values()) assertEquals(TestCourses.GROUP, n.getMarkerGroup());
    }

    @Test
    public void eachLaneIsDrivenOneWayFromItsStartToItsEndAndOnlyThrough() {
        for (Course c : TestCourses.all()) {
            MapNode start = markers.get(c.startMarker()), end = markers.get(c.endMarker());
            List<MapNode> lane = AutoDriveRouteRules.route(start, end);
            assertNotNull(c.name, lane);
            assertEquals(c.name, c.nodes().size(), lane.size());
            for (int i = 0; i + 1 < lane.size(); i++) assertEquals(c.name, LinkType.ONE_WAY, LinkKinds.kindOf(lane.get(i), lane.get(i + 1)));
            // the start's only way out is the lane
            assertEquals(c.name, 1, start.outgoing.size());
            // from the hub, the end is reached through the start
            List<MapNode> fromHub = AutoDriveRouteRules.route(markers.get(TestCourses.HUB), end);
            assertNotNull(c.name, fromHub);
            assertTrue(c.name + " end reached around the lane", fromHub.contains(start));
        }
    }

    @Test
    public void everyDestinationIsReachableFromTheHubAndBack() {
        MapNode hub = markers.get(TestCourses.HUB);
        for (Map.Entry<String, MapNode> e : markers.entrySet()) {
            if (e.getValue() == hub) continue;
            assertNotNull("hub -> " + e.getKey(), AutoDriveRouteRules.route(hub, e.getValue()));
            assertNotNull(e.getKey() + " -> hub", AutoDriveRouteRules.route(e.getValue(), hub));
        }
    }

    @Test
    public void everyCourseStartIsReachableFromEveryCourseEnd() {
        List<Course> courses = TestCourses.all();
        for (Course a : courses) {
            for (Course b : courses) {
                assertNotNull(a.name + " -> " + b.name, AutoDriveRouteRules.route(markers.get(a.endMarker()), markers.get(b.startMarker())));
            }
        }
    }

    @Test
    public void parkingIsDrivenInReverseIntoTheGarage() {
        MapNode hub = markers.get(TestCourses.HUB);
        for (ManoeuvreVehicle v : ManoeuvreVehicle.values()) {
            String name = TestCourses.parkMarker(v);
            List<MapNode> in = AutoDriveRouteRules.route(hub, markers.get(name));
            boolean reverse = false;
            for (int i = 0; i + 1 < in.size(); i++) reverse |= AutoDriveRouteRules.isReverse(in.get(i), in.get(i + 1));
            assertTrue(name + " is reached reversing", reverse);
            List<MapNode> out = AutoDriveRouteRules.route(markers.get(name), hub);
            for (int i = 0; i + 1 < out.size(); i++) assertFalse(name + " is left forwards", AutoDriveRouteRules.isReverse(out.get(i), out.get(i + 1)));
        }
    }

    @Test
    public void theReturnRoadsAndSpursAreOneWayAndTheSpineTwoWay() {
        int oneWay = 0, twoWay = 0, reverse = 0;
        for (MapNode a : nodes) {
            for (MapNode b : a.outgoing) {
                LinkType t = LinkKinds.kindOf(a, b);
                if (t == LinkType.ONE_WAY) oneWay++;
                else if (t == LinkType.TWO_WAY) twoWay++;
                else if (t != null) reverse++;
            }
        }
        assertTrue(oneWay > 0);
        assertTrue(twoWay > 0);
        assertTrue(reverse > 0);
    }

    @Test
    public void noRoadLinkIsLongerThanTwelveMetresOutsideTheParkingBays() {
        // the bays come last, written by the editor's own writer (straight legs as single links)
        int firstBayNode = Integer.MAX_VALUE;
        for (ManoeuvreVehicle v : ManoeuvreVehicle.values()) firstBayNode = Math.min(firstBayNode, markers.get(TestCourses.parkMarker(v)).id);
        for (MapNode a : nodes) {
            if (a.id >= firstBayNode) continue;
            for (MapNode b : a.outgoing) {
                if (b.id >= firstBayNode) continue;
                LinkType t = LinkKinds.kindOf(a, b);
                if (t == null || t == LinkType.REVERSE || t == LinkType.REVERSE_PLUS_ONE_WAY) continue;
                assertTrue(a.id + " -> " + b.id + " " + t + " " + Math.hypot(a.x - b.x, a.z - b.z) + " markers " + a.getMarkerName() + "/" + b.getMarkerName(), Math.hypot(a.x - b.x, a.z - b.z) <= 12 + 1e-3);
            }
        }
    }

    @Test
    public void lanesSitAtLeastAGapApart() {
        List<List<MapNode>> lanes = new ArrayList<>();
        for (Course c : TestCourses.all()) lanes.add(AutoDriveRouteRules.route(markers.get(c.startMarker()), markers.get(c.endMarker())));
        for (int i = 0; i < lanes.size(); i++) {
            for (int j = i + 1; j < lanes.size(); j++) {
                for (MapNode a : lanes.get(i)) {
                    for (MapNode b : lanes.get(j)) assertTrue(Math.hypot(a.x - b.x, a.z - b.z) >= TestTrackLayout.GAP - 1e-6);
                }
            }
        }
    }

    @Test
    public void mirroringKeepsTheNetworkDrivable() {
        LinkedList<MapNode> saved = RoadMap.networkNodesList;
        Placement flipped = new Placement(layout.bounds, 0, 0, true, true);
        List<MapNode> mirrored = TestTrackBuilder.build(layout, flipped, Y, shopFor(flipped));
        assertSame(saved, RoadMap.networkNodesList);
        Map<String, MapNode> m = new HashMap<>();
        for (MapNode n : mirrored) if (n.hasMapMarker()) m.put(n.getMarkerName(), n);
        MapNode hub = m.get(TestCourses.HUB);
        for (MapNode n : m.values()) if (n != hub) assertNotNull(n.getMarkerName(), AutoDriveRouteRules.route(hub, n));
        assertEquals(nodes.size(), mirrored.size());
        Point2D hubWorld = new Placement(layout.bounds, 0, 0, true, true).world(layout.hub);
        assertEquals(hubWorld.getX(), hub.x, 1e-3);
        assertEquals(hubWorld.getY(), hub.z, 1e-3);
    }
}
