package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.Before;
import org.junit.Test;

import AutoDriveEditor.GUI.Checks.CheckStatus;
import AutoDriveEditor.GUI.Checks.NetworkChecks;
import AutoDriveEditor.GUI.Checks.NetworkSnapshot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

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
        return new PendingPathSet.Settings(type, flag, spacing, 0);
    }

    private static final double OVERLAP = 0.10;

    private static PendingPathSet.Settings dropping(LinkType type, double spacing) {
        return new PendingPathSet.Settings(type, NODE_FLAG_REGULAR, spacing, OVERLAP);
    }

    private static MapNode node(int id, double x, double y, double z) {
        MapNode n = new MapNode(id, x, y, z, NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    // the nodes from start to end along links of the given type, in their forward direction
    private static List<MapNode> chain(MapNode from, MapNode to, LinkType type) {
        List<MapNode> chain = new ArrayList<>();
        chain.add(from);
        assertTrue("no " + type + " chain from " + from.id + " to " + to.id, extend(chain, to, type));
        return chain;
    }

    private static boolean extend(List<MapNode> chain, MapNode to, LinkType type) {
        MapNode at = chain.get(chain.size() - 1);
        if (at == to) return true;
        for (MapNode n : new ArrayList<>(at.outgoing)) {
            if (chain.contains(n) || LinkKinds.kindOf(at, n) != type) continue;
            chain.add(n);
            if (extend(chain, to, type)) return true;
            chain.remove(chain.size() - 1);
        }
        return false;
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

    // Intermediate nodes closer than the Checks overlap distance to another node are dropped on Apply

    @Test
    public void fourPathsConvergingOnARoadEndLeaveNoOverlapAfterApply() {
        // road end r, both lanes of a dual road 30 m away, two paths into r and two out of it
        RoadMap.networkNodesList = new LinkedList<>();
        MapNode r = node(1, 0, 0, 0);
        MapNode p = node(2, 30, 0, 1), q = node(3, 30, 0, -1), s = node(4, 30, 0, 3), t = node(5, 30, 0, -3);
        set.add(new PendingPath(LinkEnd.at(r), LinkEnd.at(p)));
        set.add(new PendingPath(LinkEnd.at(q), LinkEnd.at(r)));
        set.add(new PendingPath(LinkEnd.at(s), LinkEnd.at(r)));
        set.add(new PendingPath(LinkEnd.at(r), LinkEnd.at(t)));
        assertEquals(CheckStatus.WARNING, NetworkChecks.overlaps(NetworkSnapshot.of(previewNetwork(1)), OVERLAP).status);

        set.apply(dropping(LinkType.ONE_WAY, 1), FLAT);

        assertTrue(set.droppedByLastApply() > 0);
        assertEquals(CheckStatus.OK, NetworkChecks.overlaps(NetworkSnapshot.of(RoadMap.networkNodesList), OVERLAP).status);
        // every path still runs from its start to its end, one way, in its own direction
        chain(r, p, LinkType.ONE_WAY);
        chain(q, r, LinkType.ONE_WAY);
        chain(s, r, LinkType.ONE_WAY);
        chain(r, t, LinkType.ONE_WAY);
    }

    // the network as Apply without dropping would leave it, for the red check above
    private List<MapNode> previewNetwork(double spacing) {
        List<MapNode> all = new ArrayList<>(RoadMap.networkNodesList);
        for (PendingPath link : set.getLinks()) {
            for (java.awt.geom.Point2D pt : link.intermediates(spacing)) all.add(new MapNode(0, pt.getX(), 0, pt.getY(), NODE_FLAG_REGULAR, false));
        }
        return all;
    }

    @Test
    public void endNodesAreNeverDroppedEvenNextToAnotherNode() {
        // a new end 5 cm from c, and a path starting on b: both ends are created / linked
        set.add(new PendingPath(LinkEnd.at(b), LinkEnd.newAt(0.05, 40)));
        set.apply(dropping(LinkType.ONE_WAY, 100), FLAT);
        assertEquals(4, RoadMap.networkNodesList.size());
        MapNode end = RoadMap.networkNodesList.getLast();
        assertEquals(0.05, end.x, 1e-9);
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(b, end));
        assertEquals(0, set.droppedByLastApply());
    }

    @Test
    public void anIntermediateNextToAnExistingNodeIsDroppedAndTheExistingNodeIsUntouched() {
        // d sits 4 cm off the chord a -> b, where its middle intermediate node would land
        MapNode d = node(4, 15, 3.5, 0.04);
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
        LinkEdit edit = set.apply(dropping(LinkType.TWO_WAY, 7.5), FLAT);
        assertEquals(1, set.droppedByLastApply());
        assertEquals(15, d.x, 0);
        assertEquals(0.04, d.z, 0);
        assertTrue(d.incoming.isEmpty() && d.outgoing.isEmpty());
        assertEquals(4 + 2, RoadMap.networkNodesList.size());
        List<MapNode> path = chain(a, b, LinkType.TWO_WAY);
        assertEquals(4, path.size());
        assertEquals(7.5, path.get(1).x, 1e-9);
        assertEquals(22.5, path.get(2).x, 1e-9);
        // the heights stay where they were on the full path
        assertEquals(2.75, path.get(1).y, 1e-9);
        assertEquals(4.25, path.get(2).y, 1e-9);
        assertEquals(2, edit.getCreatedNodes().size());
    }

    @Test
    public void nearDuplicatesOnTheSamePathAreDroppedEarlierOnesKept() {
        RoadMap.networkNodesList = new LinkedList<>();
        MapNode s = node(1, 0, 0, 0), e = node(2, 1, 0, 0);
        set.add(new PendingPath(LinkEnd.at(s), LinkEnd.at(e)));
        // 24 intermediates 4 cm apart: kept every 12 cm, from 12 cm to 84 cm
        set.apply(dropping(LinkType.ONE_WAY, 0.04), FLAT);
        assertEquals(17, set.droppedByLastApply());
        List<MapNode> path = chain(s, e, LinkType.ONE_WAY);
        assertEquals(9, path.size());
        assertEquals(0.12, path.get(1).x, 1e-9);
        assertEquals(0.84, path.get(7).x, 1e-9);
        assertEquals(CheckStatus.OK, NetworkChecks.overlaps(NetworkSnapshot.of(RoadMap.networkNodesList), OVERLAP).status);
    }

    @Test
    public void reverseLinksKeepTheirTypeAndDirectionOverADroppedNode() {
        node(4, 15, 3.5, 0);
        set.add(new PendingPath(LinkEnd.at(b), LinkEnd.at(a)));
        set.apply(dropping(LinkType.REVERSE_PLUS_ONE_WAY, 7.5), FLAT);
        assertEquals(1, set.droppedByLastApply());
        List<MapNode> path = chain(b, a, LinkType.REVERSE_PLUS_ONE_WAY);
        assertEquals(4, path.size());
    }

    @Test
    public void oneUndoRestoresEverythingAfterDropping() {
        RoadMap.networkNodesList = new LinkedList<>();
        MapNode r = node(1, 0, 0, 0);
        MapNode p = node(2, 30, 0, 1), q = node(3, 30, 0, -1);
        LinkKinds.set(q, p, LinkType.TWO_WAY);
        set.add(new PendingPath(LinkEnd.at(r), LinkEnd.at(p)));
        set.add(new PendingPath(LinkEnd.at(q), LinkEnd.at(r)));
        set.add(new PendingPath(LinkEnd.newAt(-10, 0.02), LinkEnd.at(r)));
        LinkEdit edit = set.apply(dropping(LinkType.ONE_WAY, 1), FLAT);
        assertTrue(set.droppedByLastApply() > 0);
        edit.undo();
        assertEquals(3, RoadMap.networkNodesList.size());
        assertTrue(r.incoming.isEmpty() && r.outgoing.isEmpty());
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(q, p));
        assertEquals(1, p.incoming.size());
        assertEquals(1, q.outgoing.size());
    }

    @Test
    public void thePreviewMarksTheNodesApplyWillDrop() {
        node(4, 15, 3.5, 0);
        PendingPath link = new PendingPath(LinkEnd.at(a), LinkEnd.at(b));
        set.add(link);
        boolean[] dropped = set.droppedIntermediates(dropping(LinkType.ONE_WAY, 7.5), FLAT).get(link);
        assertArrayEquals(new boolean[]{false, true, false}, dropped);
    }

    @Test
    public void nothingIsDroppedWhenTheOverlapDistanceIsZero() {
        node(4, 15, 3.5, 0);
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
        set.apply(settings(LinkType.ONE_WAY, NODE_FLAG_REGULAR, 7.5), FLAT);
        assertEquals(0, set.droppedByLastApply());
        assertEquals(4 + 3, RoadMap.networkNodesList.size());
    }

    @Test
    public void aFixedTypeWinsOverTheSetsType() {
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)).withFixedType(LinkType.REVERSE));
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(c)));
        set.apply(settings(LinkType.TWO_WAY, NODE_FLAG_REGULAR, 12), FLAT);
        chain(a, b, LinkType.REVERSE);
        chain(a, c, LinkType.TWO_WAY);
    }

    @Test
    public void aNewEndWithItsOwnFlagKeepsIt() {
        LinkEnd end = LinkEnd.newAt(60, 0).withFlag(NODE_FLAG_REGULAR);
        set.add(new PendingPath(LinkEnd.at(b), end));
        LinkEdit edit = set.apply(settings(LinkType.ONE_WAY, NODE_FLAG_SUBPRIO, 50), FLAT);
        MapNode made = edit.getCreatedNodes().get(edit.getCreatedNodes().size() - 1);
        assertEquals(60, made.x, 1e-9);
        assertEquals(NODE_FLAG_REGULAR, made.flag);
    }

    @Test
    public void applyCreatesTheRequestedDestinationOnceAndUndoRemovesIt() {
        LinkEnd end = LinkEnd.newAt(60, 0);
        set.add(new PendingPath(LinkEnd.at(b), end));
        set.setMarker(end, "Garage", "All");
        LinkEdit edit = set.apply(settings(LinkType.ONE_WAY, NODE_FLAG_REGULAR, 50), FLAT);
        MapNode made = edit.getCreatedNodes().get(edit.getCreatedNodes().size() - 1);
        assertEquals("Garage", made.getMarkerName());
        edit.undo();
        assertFalse(made.hasMapMarker());
        edit.redo();
        assertEquals("Garage", made.getMarkerName());
        // an existing destination is never replaced
        a.createMapMarker("Home", "Farm");
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(c)));
        set.setMarker(LinkEnd.at(a), "Garage", "All");
        set.apply(settings(LinkType.ONE_WAY, NODE_FLAG_REGULAR, 50), FLAT);
        assertEquals("Home", a.getMarkerName());
    }

    @Test
    public void twoNewEndsOnOneLinkAreBothInsertedInTheirOrderAlongIt() {
        for (boolean nearFirst : new boolean[]{true, false}) {
            setUp();
            LinkKinds.set(a, b, LinkType.ONE_WAY); // a (0,0) -> b (30,0)
            LinkEnd near = LinkEnd.onLink(ConnectionSplitter.hitAt(a, b, 1 / 3.0)), far = LinkEnd.onLink(ConnectionSplitter.hitAt(b, a, 1 / 3.0));
            PendingPath p1 = new PendingPath(LinkEnd.at(c), near), p2 = new PendingPath(LinkEnd.at(c), far);
            set.add(nearFirst ? p1 : p2);
            set.add(nearFirst ? p2 : p1);
            set.apply(settings(LinkType.ONE_WAY, NODE_FLAG_REGULAR, 100), FLAT);
            List<MapNode> road = chain(a, b, LinkType.ONE_WAY);
            assertEquals(4, road.size());
            assertEquals(10, road.get(1).x, 1e-9);
            assertEquals(20, road.get(2).x, 1e-9);
            assertFalse(a.outgoing.contains(b));
        }
    }
}
