package AutoDriveEditor.Classes.Manoeuvres;

import AutoDriveEditor.Classes.Links.LinkEdit;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPathSet;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.PathWalk;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.Before;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.*;

import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_SUBPRIO;
import static org.junit.Assert.*;

/** Writing a reverse parking: link types and directions, joints, destination, undo, and the routes AutoDrive would take (spec AC1 to AC3, AC10 to AC13). */
public class ReverseParkingApplyTest {

    private static final PendingPathSet.Terrain FLAT = (x, z) -> 0.0;
    private static final PendingPathSet.Settings SETTINGS = new PendingPathSet.Settings(LinkType.TWO_WAY, NODE_FLAG_SUBPRIO, 12, 0.10);

    private List<MapNode> road;
    private int nextId;

    @Before
    public void setUp() {
        AutoDriveEditor.GUI.TestEditor.setUp();
        AutoDriveEditor.GUI.MapPanel.stale = true;
        RoadMap.networkNodesList = new LinkedList<>();
        nextId = 1;
        road = new ArrayList<>();
        for (double z = -55; z <= 55.1; z += 10) road.add(node(30, z, NODE_FLAG_REGULAR));
        for (int i = 0; i + 1 < road.size(); i++) LinkKinds.set(road.get(i), road.get(i + 1), LinkType.TWO_WAY);
    }

    private MapNode node(double x, double z, int flag) {
        MapNode n = new MapNode(nextId++, x, 0, z, flag, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    private ReverseParkingPlan plan(MapNode garage) {
        ReverseParkingPlanner.Input in = new ReverseParkingPlanner.Input();
        in.garage = garage == null ? new Point2D.Double(0, 0) : new Point2D.Double(garage.x, garage.z);
        in.garageNode = garage;
        in.turnaround = new Point2D.Double(50, 0);
        in.radius = 8;
        in.rigLength = 8;
        in.overlap = 0.10;
        in.network = RoadMap.networkNodesList;
        return ReverseParkingPlanner.plan(in);
    }

    private static final class Written {
        LinkEdit edit;
        LinkEnd g, t, m, a;
    }

    private Written write(MapNode garageNode, String marker) {
        ReverseParkingPlan plan = plan(garageNode);
        assertTrue(plan.problems.toString(), plan.isValid());
        Written w = new Written();
        w.g = garageNode == null ? LinkEnd.newAt(0, 0) : LinkEnd.at(garageNode);
        w.t = LinkEnd.newAt(50, 0);
        w.m = LinkEnd.newAt(plan.door.getX(), plan.door.getY());
        w.a = LinkEnd.newAt(plan.align.getX(), plan.align.getY());
        w.edit = ReverseParkingWriter.paths(plan, w.g, w.t, w.m, w.a, marker).apply(SETTINGS, FLAT);
        return w;
    }

    private static MapNode nodeAt(double x, double z) {
        for (MapNode n : RoadMap.networkNodesList) if (Math.abs(n.x - x) < 1e-6 && Math.abs(n.z - z) < 1e-6) return n;
        return null;
    }

    // the chain of links of one type from a node, following outgoing links of that type
    private static List<MapNode> follow(MapNode from, LinkType type, MapNode until) {
        List<MapNode> chain = new ArrayList<>();
        chain.add(from);
        MapNode cur = from;
        while (cur != until) {
            MapNode next = null;
            for (MapNode o : cur.outgoing) if (LinkKinds.kindOf(cur, o) == type && !chain.contains(o)) next = o;
            if (next == null) return null;
            chain.add(next);
            cur = next;
        }
        return chain;
    }

    @Test
    public void everyPartHasItsTypeAndDirection() {
        write(null, "Garage");
        MapNode g = nodeAt(0, 0), t = nodeAt(50, 0), m = nodeAt(10, 0);
        assertNotNull(g);
        assertNotNull(t);
        assertNotNull(m);
        assertNotNull("T -> M reverse", follow(t, LinkType.REVERSE, m));
        assertNotNull("G -> M Reverse + one-way", follow(g, LinkType.REVERSE_PLUS_ONE_WAY, m));
        int entries = 0, exits = 0;
        for (MapNode joint : RoadMap.networkNodesList) {
            if (Math.abs(joint.x - 30) > 1e-6 || road.contains(joint)) continue;
            // a joint node inserted on the road: the road stays two-way on both sides of it
            int roadLinks = 0;
            for (MapNode o : joint.outgoing) if (o.x == 30 && LinkKinds.kindOf(joint, o) == LinkType.TWO_WAY) roadLinks++;
            assertEquals(2, roadLinks);
            if (follow(joint, LinkType.ONE_WAY, t) != null) entries++;
        }
        for (MapNode o : m.outgoing) if (LinkKinds.kindOf(m, o) == LinkType.ONE_WAY) exits++;
        assertEquals(2, entries);
        assertEquals(2, exits);
    }

    @Test
    public void onlyTheJointsAreLinkedToTheRoad() {
        write(null, "Garage");
        Set<MapNode> joints = new HashSet<>();
        for (MapNode n : RoadMap.networkNodesList) if (n.x == 30 && !road.contains(n)) joints.add(n);
        assertEquals(4, joints.size());
        int ins = 0, outs = 0;
        for (MapNode j : joints) {
            assertEquals(NODE_FLAG_REGULAR, j.flag); // the road's flag, not the tool's Secondary
            // an entry joint only starts a curve, an exit joint only ends one: never both (spec 16.7)
            int start = 0, end = 0;
            for (MapNode o : j.outgoing) if (o.x != 30) start++;
            for (MapNode o : j.incoming) if (o.x != 30) end++;
            assertEquals(1, start + end);
            ins += start;
            outs += end;
        }
        assertEquals(2, ins);
        assertEquals(2, outs);
        for (MapNode n : RoadMap.networkNodesList) {
            if (n.x == 30) continue;
            List<MapNode> around = new ArrayList<>(n.outgoing);
            around.addAll(n.incoming);
            for (MapNode o : around) assertFalse("manoeuvre node linked to a road node", road.contains(o));
            if (Math.abs(n.z) < 1e-9) for (MapNode o : around) assertNotEquals("axis node linked to a joint", 30, o.x, 1e-6);
        }
    }

    @Test
    public void manoeuvreNodesTakeTheToolNodeType() {
        write(null, "Garage");
        for (MapNode n : RoadMap.networkNodesList) {
            if (n.x != 30 && !road.contains(n)) assertEquals("node at " + n.x + "," + n.z, NODE_FLAG_SUBPRIO, n.flag);
        }
    }

    @Test
    public void autoDriveBacksIntoTheGarageAndLeavesForward() {
        write(null, "Garage");
        MapNode g = nodeAt(0, 0), t = nodeAt(50, 0), m = nodeAt(10, 0);
        for (MapNode from : new MapNode[]{road.get(0), road.get(road.size() - 1)}) {
            List<MapNode> in = AutoDriveRouteRules.route(from, g);
            assertNotNull(in);
            int ti = in.indexOf(t), mi = in.indexOf(m);
            assertTrue("reaches T then M then G: " + in.size(), ti > 0 && mi > ti && in.get(in.size() - 1) == g);
            for (int i = ti; i + 1 < in.size(); i++) assertTrue("reversing after T", AutoDriveRouteRules.isReverse(in.get(i), in.get(i + 1)));
            for (int i = 0; i < ti; i++) assertFalse("forward before T", AutoDriveRouteRules.isReverse(in.get(i), in.get(i + 1)));
        }
        for (MapNode to : new MapNode[]{road.get(0), road.get(road.size() - 1)}) {
            List<MapNode> out = AutoDriveRouteRules.route(g, to);
            assertNotNull(out);
            assertEquals(m, out.get(1));
            assertFalse(out.contains(t));
            for (int i = 0; i + 1 < out.size(); i++) assertFalse(AutoDriveRouteRules.isReverse(out.get(i), out.get(i + 1)));
        }
        // through traffic stays on the road
        assertFalse(AutoDriveRouteRules.route(road.get(0), road.get(road.size() - 1)).contains(t));
    }

    @Test
    public void newGarageGetsAUniqueDestination() {
        MapNode other = node(-100, -100, NODE_FLAG_REGULAR);
        other.createMapMarker("Garage", "All");
        String name = ReverseParkingWriter.uniqueMarkerName("Garage", RoadMap.networkNodesList);
        assertEquals("Garage 2", name);
        write(null, name);
        MapNode g = nodeAt(0, 0);
        assertTrue(g.hasMapMarker());
        assertEquals("Garage 2", g.getMarkerName());
        assertEquals("All", g.getMarkerGroup());
    }

    @Test
    public void existingDestinationIsKept() {
        MapNode g = node(0, 0, NODE_FLAG_REGULAR);
        g.createMapMarker("Garage Maison", "Farm", 3, new ArrayList<>(Collections.singletonList("7")));
        write(g, "Garage");
        assertEquals("Garage Maison", g.getMarkerName());
        assertEquals("Farm", g.getMarkerGroup());
        assertEquals(Collections.singletonList("7"), g.getParkedVehiclesList());
    }

    @Test
    public void undoRestoresTheNetworkAndRedoTheManoeuvre() {
        List<MapNode> before = new ArrayList<>(RoadMap.networkNodesList);
        Map<MapNode, List<List<MapNode>>> lists = new HashMap<>();
        for (MapNode n : before) lists.put(n, Arrays.asList(new ArrayList<>(n.incoming), new ArrayList<>(n.outgoing)));
        Written w = write(null, "Garage");
        List<MapNode> after = new ArrayList<>(RoadMap.networkNodesList);
        MapNode g = nodeAt(0, 0);
        w.edit.undo();
        assertEquals(before, new ArrayList<>(RoadMap.networkNodesList));
        for (MapNode n : before) {
            assertEquals(lists.get(n).get(0), n.incoming);
            assertEquals(lists.get(n).get(1), n.outgoing);
        }
        assertFalse(g.hasMapMarker());
        w.edit.redo();
        assertEquals(after, new ArrayList<>(RoadMap.networkNodesList));
        assertTrue(g.hasMapMarker());
        assertTrue(w.edit.getChangedNodes().contains(g));
    }

    @Test
    public void alignLeadsStraightToTheTurnaroundAndTheReverseLineAvoidsIt() {
        write(null, "Garage");
        MapNode t = nodeAt(50, 0), a = nodeAt(42, 0);
        assertNotNull(a);
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, t));
        assertEquals(1, a.outgoing.size());
        for (MapNode n : RoadMap.networkNodesList) {
            if (n == a || Math.abs(n.z) > 1e-9 || n.x <= 10 || n.x >= 50) continue;
            // every other axis node between the door and T belongs to the reverse line
            assertTrue("reverse node " + n.x + " too close to Align", Math.abs(n.x - 42) >= 1.4);
            assertTrue("reverse node " + n.x + " on the road", Math.abs(n.x - 30) >= 2.9);
            assertFalse(a.outgoing.contains(n) || n.outgoing.contains(a));
        }
    }

    @Test
    public void autoDriveNeverReversesFromAlign() {
        write(null, "Garage");
        MapNode g = nodeAt(0, 0), a = nodeAt(42, 0), t = nodeAt(50, 0);
        List<MapNode> in = AutoDriveRouteRules.route(road.get(0), g);
        assertTrue(in.indexOf(a) >= 0 && in.indexOf(t) == in.indexOf(a) + 1);
    }

    // spec 16.8: two garages side by side, the first manoeuvre written with secondary nodes
    @Test
    public void aSecondGarageBesideAWrittenManoeuvreTakesTheMainRoad() {
        write(null, "Garage 1");
        ReverseParkingPlanner.Input in = new ReverseParkingPlanner.Input();
        in.garage = new Point2D.Double(0, -6);
        in.turnaround = new Point2D.Double(50, -6);
        in.radius = 8;
        in.rigLength = 8;
        in.overlap = 0.10;
        in.network = RoadMap.networkNodesList;
        // the first manoeuvre's exit lanes cross the second axis nearer the garage than the road
        in.secondaryRoads = true;
        assertTrue("fixture: a secondary lane is nearer", ReverseParkingPlanner.plan(in).crossing.getX() < 28.5);
        in.secondaryRoads = false;
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(in);
        assertTrue(plan.problems.toString(), plan.isValid());
        assertEquals(30, plan.crossing.getX(), 1e-6);
        assertFalse(MapNode.isSubprio(plan.crossingLink[0].flag) || MapNode.isSubprio(plan.crossingLink[1].flag));
        for (MapNode n : plan.road.chain) assertFalse("secondary node on the road", MapNode.isSubprio(n.flag));
        for (ReverseParkingPlan.Joint j : plan.joints) assertEquals(30, j.position.getX(), 1e-6);
        // written, AutoDrive reaches the second garage by its own turnaround, backing in
        LinkEnd g = LinkEnd.newAt(0, -6), t = LinkEnd.newAt(50, -6);
        ReverseParkingWriter.paths(plan, g, t, LinkEnd.newAt(plan.door.getX(), plan.door.getY()),
                LinkEnd.newAt(plan.align.getX(), plan.align.getY()), "Garage 2").apply(SETTINGS, FLAT);
        MapNode g2 = nodeAt(0, -6), t2 = nodeAt(50, -6);
        List<MapNode> route = AutoDriveRouteRules.route(road.get(0), g2);
        assertNotNull(route);
        int ti = route.indexOf(t2);
        assertTrue(ti > 0);
        for (int k = ti; k + 1 < route.size(); k++) assertTrue("reversing after T2", AutoDriveRouteRules.isReverse(route.get(k), route.get(k + 1)));
    }

    // --- spec 16.9: AutoDrive reverse geometry ------------------------------------------------

    private static List<Double> axisNodes() {
        List<Double> xs = new ArrayList<>();
        for (MapNode n : RoadMap.networkNodesList) if (Math.abs(n.z) < 1e-9 && n.x != 30) xs.add(n.x);
        Collections.sort(xs);
        return xs;
    }

    @Test
    public void theStraightLegsHaveOnlyTheirRequiredNodes() {
        write(null, "Garage");
        // G, M, the stops 3 m around the crossing, the stops 1.5 m around Align, Align, T: nothing else
        assertEquals(Arrays.asList(0.0, 10.0, 27.0, 33.0, 40.5, 42.0, 43.5, 50.0), axisNodes());
    }

    @Test
    public void aLongStraightLegIsSplitOnlyToStayUnderTheLongLinkLimit() {
        ReverseParkingPlanner.Input in = new ReverseParkingPlanner.Input();
        in.garage = new Point2D.Double(0, 0);
        in.turnaround = new Point2D.Double(120, 0);
        in.radius = 8;
        in.rigLength = 8;
        in.overlap = 0.10;
        in.network = RoadMap.networkNodesList;
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(in);
        assertTrue(plan.problems.toString(), plan.isValid());
        ReverseParkingWriter.paths(plan, LinkEnd.newAt(0, 0), LinkEnd.newAt(120, 0), LinkEnd.newAt(plan.door.getX(), plan.door.getY()),
                LinkEnd.newAt(plan.align.getX(), plan.align.getY()), "Garage").apply(SETTINGS, FLAT);
        List<Double> xs = axisNodes();
        // 33 -> 110.5 (77.5 m) in three equal links, the other legs whole
        assertEquals(Arrays.asList(0.0, 10.0, 27.0, 33.0, 33 + 77.5 / 3, 33 + 2 * 77.5 / 3, 110.5, 112.0, 113.5, 120.0).size(), xs.size());
        assertEquals(33 + 77.5 / 3, xs.get(4), 1e-3);
        assertEquals(33 + 2 * 77.5 / 3, xs.get(5), 1e-3);
        for (MapNode a : RoadMap.networkNodesList) {
            for (MapNode b : a.outgoing) {
                if (Math.abs(a.z) < 1e-9 && Math.abs(b.z) < 1e-9) assertTrue("axis link " + a.x + " -> " + b.x, Math.abs(b.x - a.x) <= 30 + 1e-3);
            }
        }
    }

    @Test
    public void theWrittenCuspTurnsMoreThanAHundredDegrees() {
        write(null, "Garage");
        MapNode t = nodeAt(50, 0);
        MapNode before = null, after = null;
        for (MapNode n : t.incoming) if (LinkKinds.kindOf(n, t) == LinkType.ONE_WAY) before = n;
        for (MapNode n : t.outgoing) if (LinkKinds.kindOf(t, n) == LinkType.REVERSE) after = n;
        assertNotNull(before);
        assertNotNull(after);
        double turn = ReverseParkingPlanner.turnDegrees(new Point2D.Double(before.x, before.z), new Point2D.Double(t.x, t.z),
                new Point2D.Double(after.x, after.z));
        assertTrue("turn " + turn, turn > ReverseParkingPlanner.AD_CUSP_MIN_TURN);
    }

    @Test
    public void theWriterRefusesACuspAutoDriveWouldNotSee() {
        boolean refused = false;
        try {
            ReverseParkingWriter.checkCusp(new Point2D.Double(0, 0), new Point2D.Double(10, 0), new Point2D.Double(20, 5));
        } catch (AssertionError expected) {
            refused = expected.getMessage().contains("100");
        }
        assertTrue("a 27 degree turn is no cusp for AutoDrive", refused);
        ReverseParkingWriter.checkCusp(new Point2D.Double(0, 0), new Point2D.Double(10, 0), new Point2D.Double(0, 0));
    }
}
