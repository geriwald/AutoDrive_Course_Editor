package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ConnectionTypeCycler.Kind.*;
import static AutoDriveEditor.RoadNetwork.Connection.ConnectionType.*;
import static AutoDriveEditor.RoadNetwork.RoadMap.*;
import static org.junit.Assert.*;

public class ConnectionTypeCyclerTest {

    private MapNode a, b, c;
    private ConnectionTypeCycler cycler;

    private static MapNode node(int id) {
        return new MapNode(id, id * 10, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
    }

    private static void single(MapNode from, MapNode to) {
        from.outgoing.add(to);
        to.incoming.add(from);
    }

    private static void dual(MapNode from, MapNode to) {
        single(from, to);
        single(to, from);
    }

    private static List<Connection> selection(Connection... connections) {
        return new ArrayList<>(Arrays.asList(connections));
    }

    @Before
    public void nodes() {
        a = node(1);
        b = node(2);
        c = node(3);
        cycler = new ConnectionTypeCycler();
    }

    @Test
    public void nextFollowsSingleDualReverse() {
        assertEquals(DUAL_LINK, ConnectionTypeCycler.next(SINGLE_LINK));
        assertEquals(REVERSE_LINK, ConnectionTypeCycler.next(DUAL_LINK));
        assertEquals(SINGLE_LINK, ConnectionTypeCycler.next(REVERSE_LINK));
    }

    @Test
    public void singleBecomesDual() {
        single(a, b);
        cycler.cycle(selection(new Connection(a, b, REGULAR)));
        assertTrue(isDual(a, b));
    }

    @Test
    public void dualBecomesReverseInItsOriginalDirection() {
        single(a, b);
        cycler.cycle(selection(new Connection(a, b, REGULAR)));
        // a hover lists both halves of a dual pair, in any order
        cycler.cycle(selection(new Connection(b, a, DUAL), new Connection(a, b, DUAL)));
        assertTrue(isReverse(a, b));
        assertFalse(b.outgoing.contains(a));
    }

    @Test
    public void reverseBecomesSingle() {
        a.outgoing.add(b);
        cycler.cycle(selection(new Connection(a, b, REVERSE)));
        assertTrue(isRegular(a, b));
    }

    @Test
    public void threeCyclesComeBackToTheStart() {
        single(a, b);
        for (int i = 0; i < 3; i++) {
            Connection.ConnectionType type = getConnection(a, b);
            cycler.cycle(selection(new Connection(a, b, type), new Connection(b, a, getConnection(b, a))));
        }
        assertTrue(isRegular(a, b));
    }

    @Test
    public void unknownDualUsesTheFirstSelectedDirection() {
        dual(a, b);
        cycler.cycle(selection(new Connection(b, a, DUAL), new Connection(a, b, DUAL)));
        assertTrue(isReverse(b, a));
    }

    @Test
    public void eachPairCyclesOnce() {
        dual(a, b);
        cycler.cycle(selection(new Connection(a, b, DUAL), new Connection(b, a, DUAL)));
        assertTrue(isReverse(a, b));
    }

    @Test
    public void everySelectedPairCycles() {
        single(a, b);
        single(b, c);
        cycler.cycle(selection(new Connection(a, b, REGULAR), new Connection(b, c, REGULAR)));
        assertTrue(isDual(a, b));
        assertTrue(isDual(b, c));
    }

    @Test
    public void secondaryNodesKeepTheirFlag() {
        a.flag = MapNode.NODE_FLAG_SUBPRIO;
        single(a, b);
        cycler.cycle(selection(new Connection(a, b, SUBPRIO)));
        assertTrue(isDual(a, b));
        assertEquals(MapNode.NODE_FLAG_SUBPRIO, a.flag);
    }

    @Test
    public void crossedPairsAreLeftAlone() {
        // a regular a -> b plus a reverse b -> a
        single(a, b);
        b.outgoing.add(a);
        List<MapNode> before = new ArrayList<>(a.outgoing);
        int changed = cycler.cycle(selection(new Connection(a, b, CROSSED_REGULAR), new Connection(b, a, CROSSED_REVERSE))).size();
        assertEquals(0, changed);
        assertEquals(before, a.outgoing);
        assertTrue(isCrossedRegular(a, b));
    }

    @Test
    public void existingLinksKeepTheirPlaceInTheLists() {
        single(a, c);
        single(a, b);
        MapNode d = node(4);
        single(a, d);
        cycler.cycle(selection(new Connection(a, b, REGULAR)));
        assertEquals(Arrays.asList(c, b, d), a.outgoing);
    }

    @Test
    public void cycleReportsTheChangedNodes() {
        single(a, b);
        assertEquals(new java.util.HashSet<>(Arrays.asList(a, b)), cycler.cycle(selection(new Connection(a, b, REGULAR))));
    }

    @Test
    public void snapshotRestoresTheLinksExactly() {
        single(a, c);
        single(a, b);
        ConnectionTypeCycler.LinkSnapshot before = new ConnectionTypeCycler.LinkSnapshot(Arrays.asList(a, b, c));
        cycler.cycle(selection(new Connection(a, b, REGULAR)));
        ConnectionTypeCycler.LinkSnapshot after = new ConnectionTypeCycler.LinkSnapshot(Arrays.asList(a, b, c));
        before.restore();
        assertTrue(isRegular(a, b));
        assertEquals(Arrays.asList(c, b), a.outgoing);
        after.restore();
        assertTrue(isDual(a, b));
    }

    @Test
    public void planShowsTheResultWithoutChangingAnything() {
        single(a, b);
        List<ConnectionTypeCycler.Step> steps = cycler.plan(selection(new Connection(a, b, REGULAR)));
        assertEquals(1, steps.size());
        assertSame(a, steps.get(0).start);
        assertEquals(DUAL_LINK, steps.get(0).next);
        assertTrue(isRegular(a, b));
    }
}
