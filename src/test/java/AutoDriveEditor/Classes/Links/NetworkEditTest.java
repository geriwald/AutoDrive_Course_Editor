package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.*;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

/** The resample's undo step (spec 2026-12-01-resample-path, AC4 to AC6 and AC11). */
public class NetworkEditTest {

    private LinkedList<MapNode> saved;

    @Before
    public void setUp() {
        saved = RoadMap.networkNodesList;
        RoadMap.networkNodesList = new LinkedList<>();
    }

    @After
    public void tearDown() { RoadMap.networkNodesList = saved; }

    private MapNode node(double x, double z) {
        MapNode n = MapNode.createMapNode(RoadMap.networkNodesList.size() + 1, x, 0, z, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    private MapNode[] arc(double r, int count, double step) {
        MapNode[] n = new MapNode[count];
        for (int i = 0; i < count; i++) {
            double a = Math.toRadians(i * step);
            n[i] = node(r * Math.cos(a), r * Math.sin(a));
        }
        return n;
    }

    private static void link(LinkType type, MapNode... chain) {
        for (int i = 0; i + 1 < chain.length; i++) LinkKinds.set(chain[i], chain[i + 1], type);
    }

    // everything the file keeps, by node identity: id, position, flag, marker and both lists in order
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

    private NetworkEdit resample(Collection<MapNode> selection) {
        ResamplePlan plan = PathResampler.plan(RoadMap.networkNodesList, selection, 12, null);
        return NetworkEdit.resample(RoadMap.networkNodesList, plan);
    }

    @Test
    public void applyReplacesTheInsideAndKeepsTheAnchors() {
        MapNode before = node(-30, -30);
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.ONE_WAY, n);
        n[4].createMapMarker("Farm", "All");
        MapNode after = node(100, 100);
        resample(RoadMap.networkNodesList);
        List<MapNode> net = RoadMap.networkNodesList;
        for (MapNode kept : new MapNode[]{before, n[0], n[4], n[8], after}) assertTrue(net.contains(kept));
        for (int i : new int[]{1, 2, 3, 5, 6, 7}) assertFalse(net.contains(n[i]));
        assertEquals("Farm", n[4].getMarkerName());
        // ids are list positions again
        for (int i = 0; i < net.size(); i++) assertEquals(i + 1, net.get(i).id);
        // the new nodes come last, after every old node
        assertSame(after, net.get(net.indexOf(after)));
        assertTrue(net.indexOf(after) < net.size() - 1);
        // the path still runs one-way from n0 to n8, through the new nodes
        MapNode cur = n[0];
        int steps = 0;
        while (cur != n[8]) {
            assertEquals(1, cur.outgoing.size());
            MapNode next = cur.outgoing.get(0);
            assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(cur, next));
            cur = next;
            assertTrue(steps++ < 100);
        }
    }

    @Test
    public void undoRestoresTheNetworkExactlyAndRedoRepeatsIt() {
        node(-30, -30);
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.REVERSE_PLUS_ONE_WAY, n);
        MapNode side = node(n[4].x + 10, n[4].z);
        link(LinkType.TWO_WAY, n[4], side);
        node(100, 100);
        List<Object> original = state();
        NetworkEdit edit = resample(RoadMap.networkNodesList);
        assertFalse(edit.isEmpty());
        List<Object> applied = state();
        edit.undo();
        assertEquals(original, state());
        edit.redo();
        assertEquals(applied, state());
        edit.undo();
        assertEquals(original, state());
    }

    @Test
    public void everyLinkTypeIsWrittenInItsDirection() {
        for (LinkType type : LinkType.values()) {
            RoadMap.networkNodesList.clear();
            MapNode[] n = arc(40, 9, 10);
            // drawn backwards: n8 is the forward end
            for (int i = 8; i > 0; i--) LinkKinds.set(n[i], n[i - 1], type);
            resample(RoadMap.networkNodesList);
            MapNode cur = n[8];
            Set<MapNode> seen = new HashSet<>();
            while (cur != n[0]) {
                assertTrue(seen.add(cur));
                MapNode next = null;
                for (MapNode o : cur.outgoing) if (!seen.contains(o) && LinkKinds.kindOf(cur, o) == type) next = o;
                assertNotNull(type + " broken after " + seen.size() + " nodes", next);
                cur = next;
            }
            assertTrue(seen.size() > 2);
        }
    }

    @Test
    public void aLongLinkBetweenTwoAnchorsIsReplacedByItsPieces() {
        MapNode a = node(0, 0), b = node(50, 0);
        link(LinkType.TWO_WAY, a, b);
        resample(RoadMap.networkNodesList);
        assertFalse(a.outgoing.contains(b));
        assertEquals(6, RoadMap.networkNodesList.size());
    }

    @Test
    public void linksToNodesOffThePathAreUntouched() {
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.TWO_WAY, n);
        MapNode side = node(n[4].x + 10, n[4].z);
        link(LinkType.ONE_WAY, n[4], side);
        resample(RoadMap.networkNodesList);
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(n[4], side));
        assertEquals(Collections.singletonList(n[4]), side.incoming);
    }

    @Test
    public void theEditReportsAnchorsRemovedAndCreatedNodes() {
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.ONE_WAY, n);
        NetworkEdit edit = resample(RoadMap.networkNodesList);
        Collection<MapNode> changed = edit.getChangedNodes();
        assertTrue(changed.contains(n[0]));
        assertTrue(changed.contains(n[8]));
        assertTrue(changed.contains(n[3]));
        for (MapNode c : edit.getCreatedNodes()) assertTrue(changed.contains(c));
    }

    @Test
    public void anEmptyPlanIsAnEmptyEdit() {
        MapNode a = node(0, 0), b = node(5, 0);
        link(LinkType.ONE_WAY, a, b);
        List<Object> original = state();
        assertTrue(resample(RoadMap.networkNodesList).isEmpty());
        assertEquals(original, state());
    }

    // ---- merge into two-way (spec 2026-12-01-merge-parallel-one-ways, AC10)

    private List<MapNode> row(double x0, double z, double step, int count) {
        List<MapNode> l = new ArrayList<>();
        for (int i = 0; i < count; i++) l.add(node(x0 + i * step, z));
        return l;
    }

    @Test
    public void mergeLanesUndoesAndRedoesExactlyWithMovesAndMerges() {
        MapNode r1 = node(-10, -2.5), r2 = node(-10, 2.5), w = node(-30, -2.5), e = node(-30, 2.5);
        link(LinkType.TWO_WAY, r1, w);
        link(LinkType.TWO_WAY, r2, e);
        MapNode far = node(110, 0), farRoad = node(130, 0);
        link(LinkType.TWO_WAY, far, farRoad);
        List<MapNode> a = row(0, 2.5, 10, 11), b = row(100, -2.5, -10, 11);
        a.add(0, r2);
        a.add(far);
        b.add(0, far);
        b.add(r1);
        link(LinkType.ONE_WAY, a.toArray(new MapNode[0]));
        link(LinkType.ONE_WAY, b.toArray(new MapNode[0]));
        MapNode side = node(50, 40);
        link(LinkType.TWO_WAY, a.get(6), side);
        b.get(4).createMapMarker("Farm", "All");
        List<MapNode> selection = new ArrayList<>(a.subList(1, a.size() - 1));
        selection.addAll(b.subList(1, b.size() - 1));
        List<Object> before = state();
        LaneMergePlan plan = LaneMerger.plan(RoadMap.networkNodesList, selection, 12, null, AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(5));
        assertNull(plan.refusalKey);
        assertEquals(1, plan.endsMerged);
        assertEquals(2, plan.moves.size());
        NetworkEdit edit = NetworkEdit.mergeLanes(RoadMap.networkNodesList, plan);
        List<Object> after = state();
        assertNotEquals(before, after);
        assertTrue(edit.getChangedNodes().containsAll(edit.getCreatedNodes()));
        assertTrue(edit.getChangedNodes().containsAll(plan.moves.keySet()));
        edit.undo();
        assertEquals(before, state());
        edit.redo();
        assertEquals(after, state());
        edit.undo();
        assertEquals(before, state());
    }

    @Test
    public void aRefusedMergeChangesNothing() {
        List<MapNode> a = row(0, 2.5, 10, 6), b = row(0, -2.5, 10, 6);
        link(LinkType.ONE_WAY, a.toArray(new MapNode[0]));
        link(LinkType.ONE_WAY, b.toArray(new MapNode[0]));
        List<Object> before = state();
        List<MapNode> selection = new ArrayList<>(a);
        selection.addAll(b);
        LaneMergePlan plan = LaneMerger.plan(RoadMap.networkNodesList, selection, 12, null, AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(5));
        assertEquals(LaneMatcher.SAME_DIRECTION, plan.refusalKey);
        assertTrue(NetworkEdit.mergeLanes(RoadMap.networkNodesList, plan).isEmpty());
        assertEquals(before, state());
    }
}
