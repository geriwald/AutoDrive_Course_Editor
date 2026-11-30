package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Before;
import org.junit.Test;

import java.util.*;

import static AutoDriveEditor.RoadNetwork.Connection.ConnectionType.*;
import static org.junit.Assert.*;

public class ConnectionCutterTest {

    private MapNode a, b, c, d;

    private static MapNode node(int id) { return new MapNode(id, id * 10, 0, 0, MapNode.NODE_FLAG_REGULAR, false); }

    private static void oneWay(MapNode from, MapNode to) { from.outgoing.add(to); to.incoming.add(from); }

    private static boolean linked(MapNode x, MapNode y) {
        return x.outgoing.contains(y) || x.incoming.contains(y) || y.outgoing.contains(x) || y.incoming.contains(x);
    }

    @Before
    public void nodes() { a = node(1); b = node(2); c = node(3); d = node(4); }

    @Test
    public void aOneWayLinkIsCut() {
        oneWay(a, b);
        ConnectionCutter.cut(Collections.singletonList(new Connection(a, b, REGULAR)));
        assertFalse(linked(a, b));
    }

    @Test
    public void aReverseLinkIsCut() {
        a.outgoing.add(b);
        ConnectionCutter.cut(Collections.singletonList(new Connection(a, b, REVERSE)));
        assertFalse(linked(a, b));
    }

    @Test
    public void bothDirectionsOfATwoWayLinkAreCut() {
        oneWay(a, b);
        oneWay(b, a);
        ConnectionCutter.cut(Collections.singletonList(new Connection(b, a, DUAL)));
        assertFalse(linked(a, b));
    }

    @Test
    public void everySelectedLinkIsCutAndTheOthersStay() {
        oneWay(a, b);
        oneWay(b, c);
        oneWay(c, d);
        oneWay(a, c);
        Set<MapNode> changed = ConnectionCutter.cut(Arrays.asList(new Connection(a, b, REGULAR), new Connection(c, d, REGULAR)));
        assertFalse(linked(a, b));
        assertFalse(linked(c, d));
        assertTrue(linked(b, c));
        assertEquals(Collections.singletonList(c), a.outgoing);
        assertEquals(new HashSet<>(Arrays.asList(a, b, c, d)), changed);
    }

    @Test
    public void aPairSelectedTwiceIsCutOnce() {
        oneWay(a, b);
        oneWay(b, a);
        Set<MapNode> changed = ConnectionCutter.cut(Arrays.asList(new Connection(a, b, DUAL), new Connection(b, a, DUAL)));
        assertEquals(new HashSet<>(Arrays.asList(a, b)), changed);
        assertEquals(1, ConnectionCutter.pairs(Arrays.asList(new Connection(a, b, DUAL), new Connection(b, a, DUAL))).size());
    }

    @Test
    public void theSnapshotPutsTheLinksBackInOrder() {
        oneWay(a, c);
        oneWay(a, b);
        oneWay(a, d);
        ConnectionCutter.LinkSnapshot before = new ConnectionCutter.LinkSnapshot(Arrays.asList(a, b));
        ConnectionCutter.cut(Collections.singletonList(new Connection(a, b, REGULAR)));
        ConnectionCutter.LinkSnapshot after = new ConnectionCutter.LinkSnapshot(Arrays.asList(a, b));
        before.restore();
        assertEquals(Arrays.asList(c, b, d), a.outgoing);
        assertEquals(Collections.singletonList(a), b.incoming);
        after.restore();
        assertFalse(linked(a, b));
    }
}
