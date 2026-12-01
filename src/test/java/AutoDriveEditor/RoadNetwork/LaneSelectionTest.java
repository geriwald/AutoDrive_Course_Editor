package AutoDriveEditor.RoadNetwork;

import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

/** Two one-way lanes read from the selection (spec 2026-12-01-merge-parallel-one-ways, 3.1). */
public class LaneSelectionTest {

    private final List<MapNode> network = new ArrayList<>();

    private MapNode node(double x, double z) {
        MapNode n = new MapNode(network.size() + 1, x, 0, z, MapNode.NODE_FLAG_REGULAR, false);
        network.add(n);
        return n;
    }

    private static void link(LinkType type, MapNode... chain) {
        for (int i = 0; i + 1 < chain.length; i++) LinkKinds.set(chain[i], chain[i + 1], type);
    }

    private MapNode[] row(double x0, double z, double step, int count) {
        MapNode[] n = new MapNode[count];
        for (int i = 0; i < count; i++) n[i] = node(x0 + i * step, z);
        return n;
    }

    private static List<MapNode> sel(MapNode[]... parts) {
        List<MapNode> s = new ArrayList<>();
        for (MapNode[] p : parts) s.addAll(Arrays.asList(p));
        return s;
    }

    private static MapNode[] inner(MapNode[] n) { return Arrays.copyOfRange(n, 1, n.length - 1); }

    @Test
    public void twoOneWayLanesBetweenJunctionsGiveTwoLanesWithTheirEndNodes() {
        MapNode ja = node(-10, 0), jb = node(110, 0);
        link(LinkType.TWO_WAY, ja, node(-20, 5));
        link(LinkType.TWO_WAY, ja, node(-20, -5));
        link(LinkType.TWO_WAY, jb, node(120, 5));
        link(LinkType.TWO_WAY, jb, node(120, -5));
        MapNode[] a = row(0, 2, 10, 11), b = row(0, -2, 10, 11);
        link(LinkType.ONE_WAY, ja, a[0]);
        link(LinkType.ONE_WAY, a);
        link(LinkType.ONE_WAY, a[10], jb);
        MapNode[] br = b.clone();
        Collections.reverse(Arrays.asList(br));
        link(LinkType.ONE_WAY, jb, br[0]);
        link(LinkType.ONE_WAY, br);
        link(LinkType.ONE_WAY, br[10], ja);
        LaneSelection s = LaneSelection.of(network, sel(a, b));
        assertNull(s.refusalKey);
        assertEquals(2, s.lanes.size());
        LaneSelection.Lane la = s.lanes.get(0), lb = s.lanes.get(1);
        if (la.nodes.get(1) != a[0]) { LaneSelection.Lane t = la; la = lb; lb = t; }
        assertSame(ja, la.nodes.get(0));
        assertSame(jb, la.nodes.get(la.nodes.size() - 1));
        assertEquals(13, la.nodes.size());
        assertSame(jb, lb.nodes.get(0));
        assertSame(ja, lb.nodes.get(lb.nodes.size() - 1));
    }

    @Test
    public void aDeadEndLaneEndsAtItsLastSelectedNode() {
        MapNode[] a = row(0, 2, 10, 6), b = row(50, -2, -10, 6);
        link(LinkType.ONE_WAY, a);
        link(LinkType.ONE_WAY, b);
        LaneSelection s = LaneSelection.of(network, sel(a, b));
        assertNull(s.refusalKey);
        assertSame(a[0], s.lanes.get(0).nodes.get(0));
        assertSame(a[5], s.lanes.get(0).nodes.get(5));
        assertEquals(6, s.lanes.get(0).nodes.size());
    }

    @Test
    public void aLaneIsJoinedAcrossAnUnselectedJunction() {
        MapNode[] a = row(0, 2, 10, 11), b = row(100, -2, -10, 11);
        link(LinkType.ONE_WAY, a);
        link(LinkType.ONE_WAY, b);
        MapNode side = node(50, 30);
        link(LinkType.TWO_WAY, a[5], side);
        List<MapNode> selection = sel(a, b);
        selection.remove(a[5]);
        LaneSelection s = LaneSelection.of(network, selection);
        assertNull(s.refusalKey);
        assertEquals(2, s.lanes.size());
        assertTrue(s.lanes.get(0).nodes.contains(a[5]) || s.lanes.get(1).nodes.contains(a[5]));
        assertEquals(11, s.lanes.get(0).nodes.size());
    }

    @Test
    public void oneLaneIsRefused() {
        MapNode[] a = row(0, 2, 10, 6);
        link(LinkType.ONE_WAY, a);
        assertEquals("merge_lanes_refuse_two_lanes", LaneSelection.of(network, sel(a)).refusalKey);
    }

    @Test
    public void threeLanesAreRefused() {
        MapNode[] a = row(0, 2, 10, 6), b = row(50, -2, -10, 6), c = row(0, 20, 10, 6);
        link(LinkType.ONE_WAY, a);
        link(LinkType.ONE_WAY, b);
        link(LinkType.ONE_WAY, c);
        assertEquals("merge_lanes_refuse_two_lanes", LaneSelection.of(network, sel(a, b, c)).refusalKey);
    }

    @Test
    public void aTwoWayLinkIsRefused() {
        MapNode[] a = row(0, 2, 10, 6), b = row(50, -2, -10, 6);
        link(LinkType.ONE_WAY, a);
        link(LinkType.ONE_WAY, b);
        LinkKinds.set(a[2], a[3], LinkType.TWO_WAY);
        assertEquals("merge_lanes_refuse_not_one_way", LaneSelection.of(network, sel(a, b)).refusalKey);
    }

    @Test
    public void aReverseLinkIsRefused() {
        MapNode[] a = row(0, 2, 10, 6), b = row(50, -2, -10, 6);
        link(LinkType.ONE_WAY, a);
        link(LinkType.REVERSE, b);
        assertEquals("merge_lanes_refuse_not_one_way", LaneSelection.of(network, sel(a, b)).refusalKey);
    }

    @Test
    public void aSelectedBranchIsRefused() {
        MapNode[] a = row(0, 2, 10, 6), b = row(50, -2, -10, 6), c = row(30, 12, 10, 3);
        link(LinkType.ONE_WAY, a);
        link(LinkType.ONE_WAY, b);
        link(LinkType.ONE_WAY, a[2], c[0]);
        link(LinkType.ONE_WAY, c);
        assertEquals("merge_lanes_refuse_branch", LaneSelection.of(network, sel(a, b, c)).refusalKey);
    }

    @Test
    public void lanesJoinedByATurnAreRefusedWithTheTurnMessage() {
        MapNode[] a = row(0, 3, 10, 6), b = row(50, -3, -10, 6);
        MapNode tip = node(55, 0);
        link(LinkType.ONE_WAY, a);
        link(LinkType.ONE_WAY, a[5], tip, b[0]);
        link(LinkType.ONE_WAY, b);
        List<MapNode> selection = sel(a, b);
        selection.add(tip);
        assertEquals("merge_lanes_refuse_turn", LaneSelection.of(network, selection).refusalKey);
    }

    @Test
    public void anIsolatedSelectedNodeIsRefused() {
        MapNode[] a = row(0, 2, 10, 6), b = row(50, -2, -10, 6);
        link(LinkType.ONE_WAY, a);
        link(LinkType.ONE_WAY, b);
        List<MapNode> selection = sel(a, b);
        selection.add(node(200, 200));
        assertEquals("merge_lanes_refuse_two_lanes", LaneSelection.of(network, selection).refusalKey);
    }
}
