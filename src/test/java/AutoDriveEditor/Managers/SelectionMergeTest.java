package AutoDriveEditor.Managers;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

public class SelectionMergeTest {

    private final LinkedList<MapNode> network = new LinkedList<>();

    private MapNode node(double x) {
        MapNode n = new MapNode(network.size() + 1, x, 50, 0, 0, false);
        network.add(n);
        return n;
    }

    private static void oneWay(MapNode a, MapNode b) {
        a.outgoing.add(b);
        b.incoming.add(a);
    }

    @Test
    public void fewerThanTwoNodesCannotBeMerged() {
        MapNode a = node(0);
        assertFalse(SelectionMerge.canMerge(Collections.emptyList()));
        assertFalse(SelectionMerge.canMerge(Collections.singletonList(a)));
        assertTrue(SelectionMerge.canMerge(Arrays.asList(a, node(5))));
    }

    @Test
    public void theFirstSelectedNodeIsKeptWithItsPosition() {
        MapNode a = node(0), b = node(5), c = node(10), d = node(-10);
        oneWay(d, a);
        oneWay(a, b);
        oneWay(b, c);
        // selected b first, then a
        SelectionMerge.Plan plan = SelectionMerge.plan(network, Arrays.asList(b, a));
        assertNull(plan.refusalKey);
        assertSame(b, plan.keeper);
        plan.merge.apply();
        assertEquals(Arrays.asList(b, c, d), network);
        assertEquals(5, b.x, 0);
        assertEquals(Collections.singletonList(c), b.outgoing);
        assertEquals(Collections.singletonList(d), b.incoming);
        assertEquals(Collections.singletonList(b), d.outgoing);
    }

    @Test
    public void theOnlyDestinationIsKept() {
        MapNode a = node(0), b = node(5), c = node(10);
        c.createMapMarker("Silo", "All");
        SelectionMerge.Plan plan = SelectionMerge.plan(network, Arrays.asList(a, b, c));
        assertSame(c, plan.keeper);
        plan.merge.apply();
        assertEquals(Collections.singletonList(c), network);
        assertTrue(c.hasMapMarker());
    }

    @Test
    public void twoDestinationsAreRefusedSoNoMarkerIsLost() {
        MapNode a = node(0), b = node(5);
        a.createMapMarker("Farm", "All");
        b.createMapMarker("Silo", "All");
        SelectionMerge.Plan plan = SelectionMerge.plan(network, Arrays.asList(a, b));
        assertEquals("toolbar_nodes_merge_two_destinations", plan.refusalKey);
        assertNull(plan.merge);
        assertEquals(2, network.size());
    }

    @Test
    public void linksBetweenMergedNodesDisappearAndDuplicatesAreDropped() {
        MapNode a = node(0), b = node(5), c = node(10);
        oneWay(a, b);
        oneWay(b, a);
        oneWay(a, c);
        oneWay(b, c);
        SelectionMerge.Plan plan = SelectionMerge.plan(network, Arrays.asList(a, b));
        plan.merge.apply();
        assertEquals(Collections.singletonList(c), a.outgoing);
        assertTrue(a.incoming.isEmpty());
        assertEquals(Collections.singletonList(a), c.incoming);
        plan.merge.revert();
        assertEquals(Arrays.asList(a, b, c), network);
        assertEquals(Arrays.asList(b, c), a.outgoing);
    }
}
