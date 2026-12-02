package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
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
import java.awt.geom.Rectangle2D;
import java.util.*;

import static org.junit.Assert.*;

/** The shortcut grid around a track already in a network: what it links to, and the routes AutoDrive would drive. */
public class GridExtensionTest {

    private static final double Y = 67;
    private static List<MapNode> network;
    private static Map<MapNode, List<Integer>[]> before;
    private static GridExtension.Result grid;
    private static Map<String, MapNode> markers;
    private static int trackSize;

    @BeforeClass
    @SuppressWarnings("unchecked")
    public static void build() {
        AutoDriveEditor.GUI.TestEditor.setUp();
        LinkedList<MapNode> saved = RoadMap.networkNodesList;
        RoadMap.networkNodesList = new LinkedList<>();
        TestTrackLayout layout = TestTrackBuilder.layout();
        Placement placement = new Placement(layout.bounds, 1000, -1500, true, true);
        Point2D shop = placement.world(new Point2D.Double(layout.accessStart.getX() - 40, layout.accessStart.getY() - 200));
        network = new ArrayList<>(TestTrackBuilder.build(layout, placement, Y, shop));
        RoadMap.networkNodesList = saved;
        trackSize = network.size();
        before = new HashMap<>();
        for (MapNode n : network) {
            List<Integer> out = new ArrayList<>(), in = new ArrayList<>();
            for (MapNode o : n.outgoing) out.add(o.id);
            for (MapNode o : n.incoming) in.add(o.id);
            before.put(n, new List[]{out, in});
        }
        // the grid needs only the orientation and the corner: any local frame offset works
        grid = GridExtension.extend(new Placement(new Rectangle2D.Double(), 0, 0, true, true), network, Y);
        markers = new HashMap<>();
        for (MapNode n : network) if (n.hasMapMarker()) markers.put(n.getMarkerName(), n);
    }

    private static MapNode m(String name) { return markers.get(name); }

    @Test
    public void newNodesFollowTheNetworkAreMainAndAddNoDestination() {
        for (int i = 0; i < grid.added.size(); i++) {
            MapNode n = grid.added.get(i);
            assertEquals(trackSize + 1 + i, n.id);
            assertEquals(MapNode.NODE_FLAG_REGULAR, n.flag);
            assertEquals(Y, n.y, 1e-9);
            assertFalse(n.hasMapMarker());
        }
        assertTrue(grid.added.size() > 1000);
    }

    @Test
    public void onlyStartsEndsDoorsAndAlignsGetNewLinksAndKeepTheirOwn() {
        Map<MapNode, List<MapNode>> preds = new HashMap<>();
        for (MapNode a : network) for (MapNode o : a.outgoing) preds.computeIfAbsent(o, k -> new ArrayList<>()).add(a);
        Set<MapNode> allowed = new HashSet<>();
        for (Course c : TestCourses.all()) {
            allowed.add(m(c.startMarker()));
            allowed.add(m(c.endMarker()));
        }
        for (ManoeuvreVehicle v : ManoeuvreVehicle.values()) {
            MapNode door = GridExtension.door(m(TestCourses.parkMarker(v)));
            allowed.add(door);
            allowed.add(GridExtension.align(door, preds));
        }
        assertEquals(allowed, grid.edited);
        for (MapNode n : network) {
            List<Integer> out = new ArrayList<>(), in = new ArrayList<>();
            for (MapNode o : n.outgoing) if (o.id <= trackSize) out.add(o.id);
            for (MapNode o : n.incoming) if (o.id <= trackSize) in.add(o.id);
            assertEquals("existing links of " + n.id + " kept, in order", before.get(n)[0], out);
            assertEquals("existing links of " + n.id + " kept, in order", before.get(n)[1], in);
            if (!grid.edited.contains(n)) {
                assertEquals("untouched " + n.id, before.get(n)[0].size(), n.outgoing.size());
                assertEquals("untouched " + n.id, before.get(n)[1].size(), n.incoming.size());
            }
        }
        // starts are only fed (4 feeders), ends only feed (6 ways out)
        for (Course c : TestCourses.all()) {
            assertEquals(c.name, 1, m(c.startMarker()).outgoing.size());
            assertEquals(c.name, before.get(m(c.startMarker()))[1].size() + 4, m(c.startMarker()).incoming.size());
            assertEquals(c.name, 1, m(c.endMarker()).incoming.size());
            assertEquals(c.name, before.get(m(c.endMarker()))[0].size() + 6, m(c.endMarker()).outgoing.size());
        }
    }

    @Test
    public void anEndIsReachedOnlyThroughItsLane() {
        Map<MapNode, List<MapNode>> preds = new HashMap<>();
        List<MapNode> all = new ArrayList<>(network);
        all.addAll(grid.added);
        for (MapNode a : all) for (MapNode o : a.outgoing) preds.computeIfAbsent(o, k -> new ArrayList<>()).add(a);
        for (Course c : TestCourses.all()) {
            List<MapNode> lane = AutoDriveRouteRules.route(m(c.startMarker()), m(c.endMarker()));
            assertEquals(c.name, c.nodes().size(), lane.size());
            for (int i = 1; i < lane.size(); i++) {
                assertEquals(c.name + " lane node " + i + " has one way in", Collections.singletonList(lane.get(i - 1)), preds.get(lane.get(i)));
            }
        }
    }

    @Test
    public void fromEveryEndEveryStartIsReachable() {
        for (Course a : TestCourses.all()) {
            for (Course b : TestCourses.all()) {
                assertNotNull(a.name + " end -> " + b.name + " start", AutoDriveRouteRules.route(m(a.endMarker()), m(b.startMarker())));
            }
        }
    }

    @Test
    public void theGridShortensTheWayBetweenNeighbouringLanes() {
        List<MapNode> r = AutoDriveRouteRules.route(m("TT R10 safe end"), m("TT R10 dense start"));
        boolean usesGrid = false;
        for (MapNode n : r) usesGrid |= n.id > trackSize;
        assertTrue(usesGrid);
    }

    @Test
    public void hubShopAndBaysStayReachable() {
        MapNode hub = m(TestCourses.HUB), shop = m(TestCourses.SHOP);
        assertNotNull(AutoDriveRouteRules.route(shop, hub));
        assertNotNull(AutoDriveRouteRules.route(hub, shop));
        for (Course c : TestCourses.all()) {
            assertNotNull(AutoDriveRouteRules.route(hub, m(c.startMarker())));
            assertNotNull(AutoDriveRouteRules.route(shop, m(c.startMarker())));
            assertNotNull(AutoDriveRouteRules.route(m(c.endMarker()), hub));
            assertNotNull(AutoDriveRouteRules.route(m(c.endMarker()), shop));
        }
        for (ManoeuvreVehicle v : ManoeuvreVehicle.values()) {
            MapNode park = m(TestCourses.parkMarker(v));
            assertNotNull(AutoDriveRouteRules.route(m("TT R20 safe end"), park));
            assertNotNull(AutoDriveRouteRules.route(park, m("TT Brake dense start")));
        }
    }

    @Test
    public void gridLinksAreShortAndConnectorsTurnGently() {
        for (MapNode a : grid.added) {
            for (MapNode b : a.outgoing) assertTrue(a.id + " -> " + b.id, Math.hypot(a.x - b.x, a.z - b.z) <= 12 + 1e-3);
        }
        for (List<MapNode> chain : grid.connectors) {
            for (int i = 1; i + 1 < chain.size(); i++) {
                Point2D p = new Point2D.Double(chain.get(i - 1).x, chain.get(i - 1).z), q = new Point2D.Double(chain.get(i).x, chain.get(i).z),
                        r = new Point2D.Double(chain.get(i + 1).x, chain.get(i + 1).z);
                assertTrue(AdaptiveSpacing.turnDegrees(p, q, r) <= 30 + 1e-6);
            }
            for (int i = 0; i + 1 < chain.size(); i++) assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(chain.get(i), chain.get(i + 1)));
        }
    }

    @Test
    public void dubinsPathsEndOnTheTargetPose() {
        Random rnd = new Random(7);
        for (int k = 0; k < 500; k++) {
            double a0 = rnd.nextDouble() * 2 * Math.PI, a1 = rnd.nextDouble() * 2 * Math.PI;
            double x1 = rnd.nextDouble() * 200 - 100, y1 = rnd.nextDouble() * 200 - 100;
            LaneShape s = Dubins.path(0, 0, Math.cos(a0), Math.sin(a0), x1, y1, Math.cos(a1), Math.sin(a1), 10);
            assertNotNull(s);
            assertEquals(x1, s.end().x, 1e-6);
            assertEquals(y1, s.end().y, 1e-6);
            assertTrue(s.length() >= Math.hypot(x1, y1) - 1e-6);
            assertTrue(s.length() <= Math.hypot(x1, y1) + 4 * Math.PI * 10);
        }
        assertEquals(50, Dubins.path(0, 0, 0, 1, 0, 50, 0, 1, 10).length(), 1e-9);
    }
}
