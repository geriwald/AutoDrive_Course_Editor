package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.*;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

/** A Deform drag on the network: live moves, heights, cancel, release and its undo step (spec 2026-12-01-path-deform-tool, AC1, AC7 to AC12). */
public class DeformSessionTest {

    private static final double MAX = 12;
    private static final AutoDriveEditor.Classes.Util_Classes.TurnLimit TURN = AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(5);
    private LinkedList<MapNode> saved;

    @Before
    public void setUp() {
        saved = RoadMap.networkNodesList;
        RoadMap.networkNodesList = new LinkedList<>();
    }

    @After
    public void tearDown() { RoadMap.networkNodesList = saved; }

    private static MapNode node(double x, double y, double z) {
        MapNode n = MapNode.createMapNode(RoadMap.networkNodesList.size() + 1, x, y, z, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    // a straight two-way road along x, one node every 2 m, from x = 0, at height y
    private static MapNode[] road(int count, double y) {
        MapNode[] n = new MapNode[count];
        for (int i = 0; i < count; i++) n[i] = node(2 * i, y, 0);
        for (int i = 0; i + 1 < count; i++) LinkKinds.set(n[i], n[i + 1], LinkType.TWO_WAY);
        return n;
    }

    private static DeformSession press(MapNode g, PathResampler.Terrain terrain, double radius) {
        return new DeformSession(RoadMap.networkNodesList, g, g.x + 0.3, g.z - 0.2, terrain, radius, Falloff.SMOOTH);
    }

    // everything the file keeps, by node identity
    private static List<Object> state() {
        List<Object> s = new ArrayList<>();
        for (MapNode n : RoadMap.networkNodesList) {
            s.add(n);
            s.add(Arrays.asList(n.id, n.x, n.y, n.z, n.flag, n.hasMapMarker() ? n.getMarkerName() : null));
            s.add(new ArrayList<>(n.incoming));
            s.add(new ArrayList<>(n.outgoing));
        }
        return s;
    }

    @Test
    public void theGrabbedNodeMovesByTheDragAndNodesBeyondTheRadiusStay() {
        MapNode[] n = road(41, 0);
        DeformSession d = press(n[20], null, 20);
        d.dragTo(n[20].x + 0.3 + 1.5, -0.2 + 8);
        assertEquals(40 + 1.5, n[20].x, 1e-9);
        assertEquals(8, n[20].z, 1e-9);
        // 10 m away along the path: half the drag
        assertEquals(Falloff.SMOOTH.weight(0.5) * 8, n[25].z, 1e-9);
        assertEquals(60, n[30].x, 0);
        assertEquals(0, n[30].z, 0);
        assertEquals(0, n[5].z, 0);
    }

    @Test
    public void theWheelChangesTheRadiusAndTurningItBackGivesTheSameShape() {
        MapNode[] n = road(41, 0);
        DeformSession d = press(n[20], null, 20);
        d.dragTo(n[20].x + 0.3, 7.8);
        List<Object> shape = state();
        d.wheel(-1);
        assertEquals(20 * PathDeform.WHEEL_FACTOR, d.radius(), 1e-9);
        assertNotEquals(shape, state());
        d.wheel(1);
        assertEquals(20, d.radius(), 1e-9);
        // positions are recomputed from the press positions
        List<Object> again = state();
        for (int i = 0; i < shape.size(); i += 4) {
            List<?> a = (List<?>) shape.get(i + 1), b = (List<?>) again.get(i + 1);
            for (int k = 1; k <= 3; k++) assertEquals(((Number) a.get(k)).doubleValue(), ((Number) b.get(k)).doubleValue(), 1e-9);
        }
    }

    @Test
    public void cancelPutsEveryPositionAndHeightBack() {
        node(-50, 3, -50);
        MapNode[] n = road(41, 0);
        PathResampler.Terrain slope = (x, z) -> 0.1 * z;
        List<Object> before = state();
        DeformSession d = press(n[20], slope, 20);
        d.dragTo(n[20].x, 10);
        assertNotEquals(before, state());
        d.cancel();
        assertEquals(before, state());
    }

    @Test
    public void groundNodesTakeTheGroundAndBridgeNodesKeepTheirHeight() {
        PathResampler.Terrain slope = (x, z) -> 0.1 * z;
        MapNode[] ground = road(21, 0);
        DeformSession d = press(ground[10], slope, 20);
        d.dragTo(ground[10].x + 0.3, 9.8);
        assertEquals(1.0, ground[10].y, 1e-9);
        assertEquals(0.1 * ground[13].z, ground[13].y, 1e-9);
        d.cancel();

        RoadMap.networkNodesList.clear();
        MapNode[] bridge = road(21, 5);
        d = press(bridge[10], slope, 20);
        d.dragTo(bridge[10].x + 0.3, 9.8);
        assertEquals(5, bridge[10].y, 0);
        assertEquals(5, bridge[13].y, 0);
        d.cancel();

        RoadMap.networkNodesList.clear();
        MapNode[] noMap = road(21, 0);
        d = press(noMap[10], null, 20);
        d.dragTo(noMap[10].x + 0.3, 9.8);
        assertEquals(0, noMap[10].y, 0);
    }

    @Test
    public void aDragThatEndsWhereItStartedRecordsNothing() {
        MapNode[] n = road(21, 0);
        List<Object> before = state();
        double x = n[10].x;
        DeformSession d = press(n[10], null, 10);
        d.dragTo(x + 5, 5);
        d.wheel(-2);
        d.dragTo(x + 0.3, -0.2);
        assertNull(d.release(false, MAX, TURN));
        assertEquals(before, state());
    }

    @Test
    public void withoutResampleTheNodesAndLinksStayAndUndoRedoAreExact() {
        node(-50, 0, -50);
        MapNode[] n = road(41, 0);
        List<Object> before = state();
        DeformSession d = press(n[20], null, 20);
        d.dragTo(n[20].x + 0.3, 9.8);
        DeformEdit edit = d.release(false, MAX, TURN);
        assertNotNull(edit);
        List<Object> after = state();
        assertEquals(before.size(), after.size());
        for (int i = 0; i < before.size(); i += 4) {
            assertSame(before.get(i), after.get(i));
            assertEquals(before.get(i + 2), after.get(i + 2));
            assertEquals(before.get(i + 3), after.get(i + 3));
        }
        edit.undo();
        assertEquals(before, state());
        edit.redo();
        assertEquals(after, state());
        edit.undo();
        assertEquals(before, state());
    }

    @Test
    public void withResampleOnlyTheSpanIsRebuiltAndItsEndsStay() {
        MapNode[] n = road(61, 0);
        n[0].createMapMarker("Farm", "All");
        List<Object> before = state();
        DeformSession d = press(n[30], null, 20);
        d.dragTo(n[30].x + 0.3, 9.8);
        List<MapNode> ends = new ArrayList<>(d.fixedEnds());
        assertEquals(new HashSet<>(Arrays.asList(n[20], n[40])), new HashSet<>(ends));
        DeformEdit edit = d.release(true, MAX, TURN);
        assertNotNull(edit);
        List<MapNode> net = RoadMap.networkNodesList;
        // the ends and everything beyond them are the same objects, where they were
        for (int i = 0; i <= 20; i++) {
            assertTrue(net.contains(n[i]));
            assertEquals(2 * i, n[i].x, 0);
            assertEquals(0, n[i].z, 0);
        }
        for (int i = 40; i <= 60; i++) assertTrue(net.contains(n[i]));
        for (int i = 21; i < 40; i++) assertFalse("old node " + i + " replaced", net.contains(n[i]));
        assertEquals("Farm", n[0].getMarkerName());
        // walk the new span from n20 to n40: link lengths within the rules
        MapNode prev = n[20], cur = null;
        for (MapNode o : n[20].outgoing) if (o != n[19]) cur = o;
        int steps = 0;
        while (cur != n[40]) {
            double len = Math.hypot(cur.x - prev.x, cur.z - prev.z);
            assertTrue("link " + len, len <= MAX + 1e-6 && len >= 0.25 - 1e-6);
            assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(prev, cur));
            MapNode next = null;
            for (MapNode o : cur.outgoing) if (o != prev) next = o;
            prev = cur;
            cur = next;
            assertNotNull(cur);
            assertTrue(steps++ < 200);
        }
        List<Object> after = state();
        edit.undo();
        assertEquals(before, state());
        edit.redo();
        assertEquals(after, state());
        edit.undo();
        assertEquals(before, state());
    }

    @Test
    public void theStepReportsTheMovedNodesAndTheEnds() {
        MapNode[] n = road(41, 0);
        DeformSession d = press(n[20], null, 10);
        d.dragTo(n[20].x + 0.3, 5);
        DeformEdit edit = d.release(false, MAX, TURN);
        Collection<MapNode> changed = edit.getChangedNodes();
        assertTrue(changed.contains(n[20]));
        assertTrue(changed.contains(n[24]));
        assertTrue(changed.contains(n[15]));
        assertTrue(changed.contains(n[25]));
        assertFalse(changed.contains(n[30]));
    }

    @Test
    public void thePlanResamplesOnlyTheDeformedSpan() {
        MapNode[] n = road(61, 0);
        DeformSession d = press(n[30], null, 20);
        d.dragTo(n[30].x + 0.3, 9.8);
        ResamplePlan plan = d.plan(MAX, TURN);
        assertEquals(1, plan.spans.size());
        Set<MapNode> anchors = new HashSet<>(Arrays.asList(plan.spans.get(0).first, plan.spans.get(0).last));
        assertEquals(new HashSet<>(Arrays.asList(n[20], n[40])), anchors);
        d.cancel();
    }
}
