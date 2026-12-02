package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

/**
 * Two lanes that share their end nodes, so that they close a loop between two nodes
 * (spec 2026-12-01-merge-parallel-one-ways, revised 2026-12-02). Synthetic fixtures only.
 */
public class LaneSharedEndsTest {

    private static final double MAX = 12;
    private static final AutoDriveEditor.Classes.Util_Classes.TurnLimit TURN = AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(AdaptiveSpacing.MAX_TURN_DEGREES);
    private final LinkedList<MapNode> network = new LinkedList<>();

    private MapNode node(double x, double z) {
        MapNode n = new MapNode(network.size() + 1, x, 0, z, MapNode.NODE_FLAG_REGULAR, false);
        network.add(n);
        return n;
    }

    private static void link(LinkType type, List<MapNode> chain) {
        for (int i = 0; i + 1 < chain.size(); i++) LinkKinds.set(chain.get(i), chain.get(i + 1), type);
    }

    private List<MapNode> line(double x0, double z0, double x1, double z1, int count) {
        List<MapNode> l = new ArrayList<>();
        for (int i = 0; i < count; i++) l.add(node(x0 + (x1 - x0) * i / (count - 1), z0 + (z1 - z0) * i / (count - 1)));
        return l;
    }

    private static List<MapNode> of(MapNode... n) { return new ArrayList<>(Arrays.asList(n)); }

    private static List<MapNode> cat(List<MapNode>... parts) {
        List<MapNode> out = new ArrayList<>();
        for (List<MapNode> p : parts) out.addAll(p);
        return out;
    }

    private MapNode junction(double x, double z, double dx, double dz) {
        MapNode j = node(x, z);
        link(LinkType.TWO_WAY, of(j, node(x + dx, z + dz)));
        return j;
    }

    private LaneMergePlan plan(Collection<MapNode> selection) {
        return LaneMerger.plan(network, selection, MAX, null, TURN);
    }

    private List<MapNode> a, b;
    private MapNode j1, j2;

    // lane A leaves j1 and arrives at j2, lane B leaves j2 and arrives at j1
    private void loop(boolean sideRoads) {
        j1 = sideRoads ? junction(-10, 0, -20, 0) : node(-10, 0);
        j2 = sideRoads ? junction(110, 0, 20, 0) : node(110, 0);
        a = line(0, 2.5, 100, 2.5, 11);
        b = line(100, -2.5, 0, -2.5, 31);
        link(LinkType.ONE_WAY, cat(of(j1), a, of(j2)));
        link(LinkType.ONE_WAY, cat(of(j2), b, of(j1)));
    }

    private void assertMergedBetween(LaneMergePlan p, MapNode first, MapNode last) {
        assertNull(p.refusalKey);
        assertEquals(1, p.spans.size());
        assertSame(first, p.spans.get(0).first);
        assertSame(last, p.spans.get(0).last);
        assertEquals(0, p.endsMerged);
        assertTrue(p.merges.isEmpty());
        assertFalse(p.removed.contains(first));
        assertFalse(p.removed.contains(last));
        assertEquals(42, p.removed.size());
        for (double[] q : p.spans.get(0).created) if (q[0] > 16 && q[0] < 84) assertEquals(0, q[2], 0.10);
    }

    @Test
    public void sharedEndsLeftOutOfTheSelectionMerge() {
        loop(true);
        assertMergedBetween(plan(cat(a, b)), j1, j2);
    }

    @Test
    public void sharedEndsInTheRectangleSelectionMerge() {
        loop(true);
        assertMergedBetween(plan(cat(of(j1), a, of(j2), b)), j1, j2);
    }

    @Test
    public void sharedEndsWithoutAnyOtherRoadMergeWhenInTheSelection() {
        loop(false);
        LaneMergePlan p = plan(cat(of(j1), a, of(j2), b));
        assertMergedBetween(p, j1, j2);
    }

    @Test
    public void sharedEndsWithoutAnyOtherRoadMergeWhenOutOfTheSelection() {
        loop(false);
        assertMergedBetween(plan(cat(a, b)), j1, j2);
    }

    @Test
    public void oneSharedEndInTheSelectionAndDistinctOthersMerge() {
        j1 = junction(-10, 0, -20, 0);
        MapNode r2 = junction(110, 2.5, 20, 0), r3 = junction(110, -2.5, 20, 0);
        a = line(0, 2.5, 100, 2.5, 11);
        b = line(100, -2.5, 0, -2.5, 31);
        link(LinkType.ONE_WAY, cat(of(j1), a, of(r2)));
        link(LinkType.ONE_WAY, cat(of(r3), b, of(j1)));
        LaneMergePlan p = plan(cat(of(j1), a, b));
        assertNull(p.refusalKey);
        assertSame(j1, p.spans.get(0).first);
        assertEquals(1, p.endsMerged);
        assertFalse(p.removed.contains(j1));
    }

    @Test
    public void oneSharedEndLeftOutAndDistinctOthersMerge() {
        j1 = junction(-10, 0, -20, 0);
        MapNode r2 = junction(110, 2.5, 20, 0), r3 = junction(110, -2.5, 20, 0);
        a = line(0, 2.5, 100, 2.5, 11);
        b = line(100, -2.5, 0, -2.5, 31);
        link(LinkType.ONE_WAY, cat(of(j1), a, of(r2)));
        link(LinkType.ONE_WAY, cat(of(r3), b, of(j1)));
        LaneMergePlan p = plan(cat(a, b));
        assertNull(p.refusalKey);
        assertSame(j1, p.spans.get(0).first);
    }

    @Test
    public void sharedEndsBothSelectedWithEndNodesNotBetweenTheLanes() {
        // the lanes leave the shared nodes at an angle, as a loop hung on a main road does
        j1 = junction(0, 0, -20, 0);
        j2 = junction(100, 0, 20, 0);
        a = line(6, 2.5, 94, 2.5, 10);
        b = line(94, -2.5, 6, -2.5, 10);
        link(LinkType.ONE_WAY, cat(of(j1), a, of(j2)));
        link(LinkType.ONE_WAY, cat(of(j2), b, of(j1)));
        assertMergedBetween2(plan(cat(of(j1), a, of(j2), b)));
        assertMergedBetween2(plan(cat(a, b)));
    }

    private void assertMergedBetween2(LaneMergePlan p) {
        assertNull(p.refusalKey);
        assertSame(j1, p.spans.get(0).first);
        assertSame(j2, p.spans.get(p.spans.size() - 1).last);
        assertFalse(p.removed.contains(j1));
        assertFalse(p.removed.contains(j2));
    }

    @Test
    public void everyLinkOfTheSharedEndsKeepsItsOtherRoads() {
        loop(true);
        LaneMergePlan p = plan(cat(of(j1), a, of(j2), b));
        assertNull(p.refusalKey);
        // the only links that go are the lanes', the shared nodes' side roads stay
        for (MapNode[] u : p.unlinks) {
            assertTrue(a.contains(u[0]) || b.contains(u[0]) || u[0] == j1 || u[0] == j2);
            assertTrue(a.contains(u[1]) || b.contains(u[1]) || u[1] == j1 || u[1] == j2);
        }
    }

    @Test
    public void selectionSplitsTheLoopIntoTwoLanesSharingBothEnds() {
        loop(true);
        LaneSelection s = LaneSelection.of(network, cat(of(j1), a, of(j2), b));
        assertNull(s.refusalKey);
        assertEquals(2, s.lanes.size());
        for (LaneSelection.Lane lane : s.lanes) assertTrue(lane.first() == j1 && lane.last() == j2 || lane.first() == j2 && lane.last() == j1);
        assertNotSame(s.lanes.get(0).first(), s.lanes.get(1).first());
    }

    @Test
    public void aLoneTurnOnAnOpenChainIsStillRefused() {
        // one lane doubling back at a simple node, no junction and no closed loop: a recording's turn
        List<MapNode> out = line(0, 3, 50, 3, 6), back = line(50, -3, 0, -3, 6);
        MapNode tip = node(60, 0);
        link(LinkType.ONE_WAY, cat(out, of(tip), back));
        assertEquals(LaneSelection.TURN, LaneSelection.of(network, cat(out, of(tip), back)).refusalKey);
    }
}
