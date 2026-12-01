package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedList;

import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_SUBPRIO;
import static org.junit.Assert.*;

/** Pending paths: nothing is written until Apply, which writes them all as one undo step. */
public class PendingPathSetTest {

    private MapNode a, b, c;
    private PendingPathSet set;
    private static final PendingPathSet.Terrain FLAT = (x, z) -> 7.0;

    @Before
    public void setUp() {
        // already stale, so setStale() needs no editor window
        AutoDriveEditor.GUI.MapPanel.stale = true;
        a = new MapNode(1, 0, 2, 0, NODE_FLAG_REGULAR, false);
        b = new MapNode(2, 30, 5, 0, NODE_FLAG_REGULAR, false);
        c = new MapNode(3, 0, 0, 40, NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(a, b, c));
        set = new PendingPathSet();
    }

    private static PendingPathSet.Settings settings(LinkType type, int flag, double spacing) {
        return new PendingPathSet.Settings(type, flag, spacing);
    }

    @Test
    public void theStraightPreviewSpreadsIntermediateNodesAtTheSpacing() {
        PendingPath link = new PendingPath(LinkEnd.at(a), LinkEnd.at(b));
        assertEquals(2, link.intermediates(10).size());
        assertEquals(10, link.intermediates(10).get(0).getX(), 1e-9);
        assertEquals(0, link.intermediates(40).size());
    }

    @Test
    public void nothingIsWrittenUntilApplyThenAllOfItAsOneUndoStep() {
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
        assertTrue(a.outgoing.isEmpty());
        assertEquals(3, RoadMap.networkNodesList.size());

        LinkEdit edit = set.apply(settings(LinkType.REVERSE_PLUS_ONE_WAY, NODE_FLAG_SUBPRIO, 10), FLAT);

        assertTrue(set.isEmpty());
        assertEquals(5, RoadMap.networkNodesList.size());
        MapNode first = RoadMap.networkNodesList.get(3), second = RoadMap.networkNodesList.get(4);
        assertEquals(LinkType.REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(a, first));
        assertEquals(LinkType.REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(first, second));
        assertEquals(LinkType.REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(second, b));
        assertTrue(MapNode.isSubprio(first.flag));
        // heights go evenly from start to end
        assertEquals(3, first.y, 1e-9);
        assertEquals(4, second.y, 1e-9);

        edit.undo();
        assertEquals(3, RoadMap.networkNodesList.size());
        assertTrue(a.outgoing.isEmpty() && b.incoming.isEmpty() && b.outgoing.isEmpty());
    }

    @Test
    public void anExistingLinkBetweenTheTwoNodesIsReplacedNeverRemoved() {
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
        set.apply(settings(LinkType.ONE_WAY, NODE_FLAG_REGULAR, 50), FLAT);
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, b));
        set.add(new PendingPath(LinkEnd.at(b), LinkEnd.at(a)));
        set.apply(settings(LinkType.TWO_WAY, NODE_FLAG_REGULAR, 50), FLAT);
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(a, b));
    }

    @Test
    public void aNewEndNodeIsCreatedOnApplyWithTheTerrainHeight() {
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.newAt(0, -5)));
        set.apply(settings(LinkType.ONE_WAY, NODE_FLAG_REGULAR, 50), FLAT);
        MapNode end = RoadMap.networkNodesList.getLast();
        assertEquals(-5, end.z, 1e-9);
        assertEquals(7, end.y, 1e-9);
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, end));
    }

    @Test
    public void aCancelLeavesTheNetworkUnchangedAndCreatesNoNode() {
        set.add(new PendingPath(LinkEnd.newAt(-50, -50), LinkEnd.newAt(-20, -50)));
        set.cancel();
        assertTrue(set.isEmpty());
        assertEquals(3, RoadMap.networkNodesList.size());
    }

    @Test
    public void aLinkStartedOnAPendingNewEndSharesItOneNodeAfterApply() {
        LinkEnd shared = LinkEnd.newAt(0, -20);
        set.add(new PendingPath(LinkEnd.at(a), shared));
        set.add(new PendingPath(shared, LinkEnd.at(b)));
        set.apply(settings(LinkType.ONE_WAY, NODE_FLAG_REGULAR, 100), FLAT);
        assertEquals(4, RoadMap.networkNodesList.size());
        MapNode n = RoadMap.networkNodesList.getLast();
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, n));
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(n, b));
    }

    @Test
    public void twoPendingPathsBetweenTheSameNodesKeepOnlyTheLaterOne() {
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
        set.add(new PendingPath(LinkEnd.at(b), LinkEnd.at(a)));
        assertEquals(1, set.size());
        set.apply(settings(LinkType.ONE_WAY, NODE_FLAG_REGULAR, 100), FLAT);
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(b, a));
        assertNull(LinkKinds.kindOf(a, b));
    }

    @Test
    public void anEndOnAnExistingLinkIsInsertedOnItAsAJunction() {
        LinkKinds.set(b, c, LinkType.TWO_WAY);
        ConnectionSplitter.Hit hit = ConnectionSplitter.findClosest(RoadMap.networkNodesList, 15, 20, 1);
        assertNotNull(hit);
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.onLink(hit)));
        set.apply(settings(LinkType.ONE_WAY, NODE_FLAG_REGULAR, 100), FLAT);
        MapNode j = RoadMap.networkNodesList.getLast();
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, j));
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(b, j));
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(j, c));
        assertFalse(b.outgoing.contains(c));
        // the junction takes the link's height
        assertEquals(2.5, j.y, 1e-9);
    }
}
