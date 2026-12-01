package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ConnectionCutter;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.FlipDirectionButton;
import AutoDriveEditor.GUI.Checks.CheckResult;
import AutoDriveEditor.GUI.Checks.CheckStatus;
import AutoDriveEditor.GUI.Checks.NetworkChecks;
import AutoDriveEditor.GUI.Checks.NetworkSnapshot;
import AutoDriveEditor.XMLConfig.WaypointLinksCodec;
import org.junit.Before;
import org.junit.Test;

import java.util.*;

import static AutoDriveEditor.RoadNetwork.Connection.ConnectionType.CROSSED_REGULAR;
import static AutoDriveEditor.RoadNetwork.Connection.ConnectionType.CROSSED_REVERSE;
import static AutoDriveEditor.RoadNetwork.LinkType.REVERSE_PLUS_ONE_WAY;
import static org.junit.Assert.*;

/**
 * Reverse + one-way between A and B (forward A to B, reverse B back to A) is stored as
 * out[A] = B, out[B] = A, incoming[B] = A, and incoming[A] without B. It survives every
 * operation that already handles the editor's two crossed halves.
 */
public class ReversePlusOneWayTest {

    private MapNode a, b, c;

    private static MapNode node(int id) { return new MapNode(id, id * 10, 0, id * 5, MapNode.NODE_FLAG_REGULAR, false); }

    @Before
    public void setUp() {
        a = node(1); b = node(2); c = node(3);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(a, b, c));
        LinkKinds.set(a, b, REVERSE_PLUS_ONE_WAY);
    }

    private static void assertPair(MapNode forwardStart, MapNode forwardEnd) {
        assertEquals(REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(forwardStart, forwardEnd));
        assertEquals(Collections.singletonList(forwardEnd), forwardStart.outgoing);
        assertEquals(Collections.singletonList(forwardStart), forwardEnd.outgoing);
        assertEquals(Collections.singletonList(forwardStart), forwardEnd.incoming);
        assertTrue(forwardStart.incoming.isEmpty());
    }

    @Test
    public void savedListsMatchTheAutoDriveTableAndReloadAsTheSamePair() {
        List<MapNode> nodes = Arrays.asList(a, b, c);
        String out = WaypointLinksCodec.format(nodes, false);
        String in = WaypointLinksCodec.format(nodes, true);
        assertEquals("2;1;-1", out);
        assertEquals("-1;1;-1", in);

        List<MapNode> loaded = Arrays.asList(node(1), node(2), node(3));
        WaypointLinksCodec.link(loaded, out.split(";"), false);
        WaypointLinksCodec.link(loaded, in.split(";"), true);
        assertPair(loaded.get(0), loaded.get(1));
        assertTrue(loaded.get(2).outgoing.isEmpty());
    }

    @Test
    public void hoverDescriptionsNameBothHalves() {
        assertEquals("Reverse + one-way (forward)", RoadMap.getConnection(a, b).getDescription());
        assertEquals("Reverse + one-way (reverse)", RoadMap.getConnection(b, a).getDescription());
    }

    @Test
    public void snapShotUndoPutsThePairBack() {
        SnapShot snapShot = new SnapShot(new ArrayList<>(Arrays.asList(a, b)));
        snapShot.removeOriginalConnections();
        assertTrue(a.outgoing.isEmpty() && b.outgoing.isEmpty() && b.incoming.isEmpty());
        snapShot.restoreOriginalConnections();
        assertPair(a, b);
    }

    @Test
    public void flipReversesBothHalves() {
        ArrayList<Connection> selected = new ArrayList<>(Arrays.asList(new Connection(a, b, CROSSED_REGULAR), new Connection(b, a, CROSSED_REVERSE)));
        FlipDirectionButton.flip(selected);
        assertPair(b, a);
    }

    @Test
    public void flipOfOneHalfReversesTheWholePair() {
        ArrayList<Connection> selected = new ArrayList<>(Collections.singletonList(new Connection(b, a, CROSSED_REVERSE)));
        FlipDirectionButton.flip(selected);
        assertPair(b, a);
    }

    @Test
    public void cutRemovesAllFourEntries() {
        ConnectionCutter.cut(Collections.singletonList(new Connection(a, b, CROSSED_REGULAR)));
        assertTrue(a.outgoing.isEmpty() && b.outgoing.isEmpty() && a.incoming.isEmpty() && b.incoming.isEmpty());
    }

    @Test
    public void aNodeInsertedOnThePairKeepsForwardAndReverse() {
        MapNode n = node(4);
        ConnectionSplitter.split(a, b, n);
        assertEquals(REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(a, n));
        assertEquals(REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(n, b));
        assertFalse(a.outgoing.contains(b));
    }

    @Test
    public void copyPasteRecreatesThePairBetweenTheCopies() {
        SnapShot snapShot = new SnapShot(new ArrayList<>(Arrays.asList(a, b)));
        snapShot.createNewCopyOfNodes(true);
        List<MapNode> copies = snapShot.getNewNodeList();
        assertEquals(2, copies.size());
        MapNode ca = copies.get(0).x == a.x ? copies.get(0) : copies.get(1);
        MapNode cb = ca == copies.get(0) ? copies.get(1) : copies.get(0);
        assertPair(ca, cb);
        assertPair(a, b);
    }

    @Test
    public void checksCountTheReverseHalfAndSeeNoBrokenLink() {
        NetworkSnapshot s = NetworkSnapshot.of(Arrays.asList(a, b, c));
        CheckResult reverse = NetworkChecks.reverseLinks(s);
        assertEquals(CheckStatus.INFO, reverse.status);
        assertEquals(Collections.singletonList(b), reverse.nodes);
        assertEquals(CheckStatus.OK, NetworkChecks.brokenLinks(s).status);
    }
}
