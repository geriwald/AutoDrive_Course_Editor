package AutoDriveEditor.RoadNetwork;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_SUBPRIO;
import static org.junit.Assert.*;

/**
 * Splitting a connection A-B through a new node N must keep the AutoDrive
 * connection type of every direction: out[A] ∋ B with incoming[B] ∋ A is a
 * one-way link, out[A] ∋ B without incoming[B] ∋ A is a reverse link, and a
 * dual link is a one-way link in both directions.
 */
public class ConnectionSplitterTest {

    private int nextId = 1;

    private MapNode node(double x, double y, double z, int flag) {
        return new MapNode(nextId++, x, y, z, flag, false);
    }

    private MapNode node(double x, double z) { return node(x, 0, z, NODE_FLAG_REGULAR); }

    private static void oneWay(MapNode a, MapNode b) {
        a.outgoing.add(b);
        b.incoming.add(a);
    }

    private static void reverse(MapNode a, MapNode b) {
        a.outgoing.add(b);
    }

    private static void dual(MapNode a, MapNode b) {
        oneWay(a, b);
        oneWay(b, a);
    }

    //
    // split
    //

    @Test
    public void oneWayForwardBecomesTwoOneWays() {
        MapNode a = node(0, 0), b = node(10, 0), n = node(5, 0);
        oneWay(a, b);
        ConnectionSplitter.split(a, b, n);
        assertEquals(Connection.ConnectionType.REGULAR, RoadMap.getConnection(a, n));
        assertEquals(Connection.ConnectionType.REGULAR, RoadMap.getConnection(n, b));
        assertFalse(a.outgoing.contains(b));
        assertFalse(b.incoming.contains(a));
        assertEquals(List.of(b), n.outgoing);
        assertEquals(List.of(a), n.incoming);
    }

    @Test
    public void oneWayBackwardKeepsItsDirection() {
        MapNode a = node(0, 0), b = node(10, 0), n = node(5, 0);
        oneWay(b, a);
        ConnectionSplitter.split(a, b, n);
        assertEquals(Connection.ConnectionType.REGULAR, RoadMap.getConnection(b, n));
        assertEquals(Connection.ConnectionType.REGULAR, RoadMap.getConnection(n, a));
        assertFalse(n.outgoing.contains(b));
        assertFalse(a.outgoing.contains(n));
        assertTrue(a.outgoing.isEmpty());
        assertTrue(b.incoming.isEmpty());
    }

    @Test
    public void dualBecomesTwoDuals() {
        MapNode a = node(0, 0), b = node(10, 0), n = node(5, 0);
        dual(a, b);
        ConnectionSplitter.split(a, b, n);
        assertEquals(Connection.ConnectionType.DUAL, RoadMap.getConnection(a, n));
        assertEquals(Connection.ConnectionType.DUAL, RoadMap.getConnection(n, b));
        assertFalse(a.outgoing.contains(b) || a.incoming.contains(b));
        assertFalse(b.outgoing.contains(a) || b.incoming.contains(a));
        assertEquals(2, n.outgoing.size());
        assertEquals(2, n.incoming.size());
    }

    @Test
    public void reverseStaysReverseInTheSameDirection() {
        MapNode a = node(0, 0), b = node(10, 0), n = node(5, 0);
        reverse(a, b);
        ConnectionSplitter.split(a, b, n);
        assertEquals(Connection.ConnectionType.REVERSE, RoadMap.getConnection(a, n));
        assertEquals(Connection.ConnectionType.REVERSE, RoadMap.getConnection(n, b));
        assertTrue(n.incoming.isEmpty());
        assertTrue(b.incoming.isEmpty());
        assertFalse(n.outgoing.contains(a));
    }

    @Test
    public void reverseFromTheOtherEndStaysReverse() {
        MapNode a = node(0, 0), b = node(10, 0), n = node(5, 0);
        reverse(b, a);
        ConnectionSplitter.split(a, b, n);
        assertEquals(Connection.ConnectionType.REVERSE, RoadMap.getConnection(b, n));
        assertEquals(Connection.ConnectionType.REVERSE, RoadMap.getConnection(n, a));
    }

    @Test
    public void subprioLinkKeepsItsTypeAndTheNewNodeKeepsItsOwnFlag() {
        // AutoDrive stores priority on the node (flag), not on the link: the
        // link A->N stays subprio because A is, N->B follows the tool's flag.
        MapNode a = node(0, 0, 0, NODE_FLAG_SUBPRIO), b = node(10, 0, 0, NODE_FLAG_SUBPRIO);
        MapNode n = node(5, 0, 0, NODE_FLAG_SUBPRIO);
        oneWay(a, b);
        ConnectionSplitter.split(a, b, n);
        assertEquals(Connection.ConnectionType.SUBPRIO, RoadMap.getConnection(a, n));
        assertEquals(Connection.ConnectionType.SUBPRIO, RoadMap.getConnection(n, b));
        assertEquals(NODE_FLAG_SUBPRIO, a.flag);
        assertEquals(NODE_FLAG_SUBPRIO, b.flag);
    }

    @Test
    public void regularNodeInsertedInSubprioLinkStaysRegular() {
        MapNode a = node(0, 0, 0, NODE_FLAG_SUBPRIO), b = node(10, 0, 0, NODE_FLAG_SUBPRIO);
        MapNode n = node(5, 0, 0, NODE_FLAG_REGULAR);
        oneWay(a, b);
        ConnectionSplitter.split(a, b, n);
        // a link is secondary when it leads into a secondary node
        assertEquals(Connection.ConnectionType.REGULAR, RoadMap.getConnection(a, n));
        assertEquals(Connection.ConnectionType.SUBPRIO, RoadMap.getConnection(n, b));
        assertEquals(NODE_FLAG_REGULAR, n.flag);
    }

    @Test
    public void otherConnectionsAndListOrderAreKept() {
        MapNode a = node(0, 0), b = node(10, 0), n = node(5, 0);
        MapNode c = node(0, 10), d = node(10, 10);
        oneWay(a, c);
        oneWay(a, b);
        oneWay(a, d);
        oneWay(c, b);
        oneWay(d, b);
        ConnectionSplitter.split(a, b, n);
        assertEquals(Arrays.asList(c, n, d), a.outgoing);
        assertEquals(Arrays.asList(n, c, d), b.incoming);
    }

    @Test
    public void undoRestoresTheOriginalListsExactly() {
        MapNode a = node(0, 0), b = node(10, 0), n = node(5, 0);
        MapNode c = node(0, 10);
        oneWay(c, a);
        dual(a, b);
        oneWay(a, c);
        List<MapNode> aIn = new ArrayList<>(a.incoming), aOut = new ArrayList<>(a.outgoing);
        List<MapNode> bIn = new ArrayList<>(b.incoming), bOut = new ArrayList<>(b.outgoing);

        ConnectionSplitter.Split split = ConnectionSplitter.split(a, b, n);
        List<MapNode> aOutAfter = new ArrayList<>(a.outgoing), nOutAfter = new ArrayList<>(n.outgoing);

        split.undo();
        assertEquals(aIn, a.incoming);
        assertEquals(aOut, a.outgoing);
        assertEquals(bIn, b.incoming);
        assertEquals(bOut, b.outgoing);
        assertTrue(n.incoming.isEmpty());
        assertTrue(n.outgoing.isEmpty());
        assertEquals(Connection.ConnectionType.DUAL, RoadMap.getConnection(a, b));

        split.redo();
        assertEquals(aOutAfter, a.outgoing);
        assertEquals(nOutAfter, n.outgoing);
        assertEquals(Connection.ConnectionType.DUAL, RoadMap.getConnection(a, n));
    }

    //
    // hit test
    //

    @Test
    public void hitProjectsTheClickOnTheSegment() {
        MapNode a = node(0, 0), b = node(10, 0);
        oneWay(a, b);
        ConnectionSplitter.Hit hit = ConnectionSplitter.findClosest(List.of(a, b), 4, 0.5, 1.0);
        assertNotNull(hit);
        assertEquals(4, hit.x, 1e-9);
        assertEquals(0, hit.z, 1e-9);
        assertEquals(0.4, hit.t, 1e-9);
        assertEquals(0.5, hit.distance, 1e-9);
    }

    @Test
    public void hitFindsReverseConnections() {
        MapNode a = node(0, 0), b = node(10, 0);
        reverse(b, a);
        assertNotNull(ConnectionSplitter.findClosest(List.of(a, b), 4, 0.5, 1.0));
    }

    @Test
    public void noHitOutsideTheTolerance() {
        MapNode a = node(0, 0), b = node(10, 0);
        oneWay(a, b);
        assertNull(ConnectionSplitter.findClosest(List.of(a, b), 4, 1.5, 1.0));
    }

    @Test
    public void noHitBeyondTheEndsOfTheSegment() {
        MapNode a = node(0, 0), b = node(10, 0);
        oneWay(a, b);
        assertNull(ConnectionSplitter.findClosest(List.of(a, b), 10.5, 0, 1.0));
        assertNull(ConnectionSplitter.findClosest(List.of(a, b), -0.5, 0, 1.0));
    }

    @Test
    public void closestOfSeveralConnectionsWins() {
        MapNode a = node(0, 0), b = node(10, 0);
        MapNode c = node(0, 1), d = node(10, 1);
        oneWay(a, b);
        oneWay(c, d);
        ConnectionSplitter.Hit hit = ConnectionSplitter.findClosest(List.of(a, b, c, d), 5, 0.7, 1.0);
        assertNotNull(hit);
        assertTrue((hit.start == c && hit.end == d) || (hit.start == d && hit.end == c));
        assertEquals(1, hit.z, 1e-9);
    }

    @Test
    public void heightIsInterpolatedAlongTheSegment() {
        MapNode a = node(0, 10, 0, NODE_FLAG_REGULAR), b = node(10, 20, 0, NODE_FLAG_REGULAR);
        oneWay(a, b);
        ConnectionSplitter.Hit hit = ConnectionSplitter.findClosest(List.of(a, b), 2.5, 0, 1.0);
        assertNotNull(hit);
        assertEquals(12.5, hit.y(), 1e-9);
    }

    //
    // snapping: the node stays on the connection where a snap line crosses it
    //

    @Test
    public void intersectWithAVerticalSnapLine() {
        MapNode a = node(0, 0, 0, NODE_FLAG_REGULAR), b = node(10, 10, 10, NODE_FLAG_REGULAR);
        oneWay(a, b);
        ConnectionSplitter.Hit hit = ConnectionSplitter.findClosest(List.of(a, b), 5, 5.2, 1.0);
        ConnectionSplitter.Hit snapped = ConnectionSplitter.intersect(hit, 3, 100, 0, 1);
        assertNotNull(snapped);
        assertEquals(3, snapped.x, 1e-9);
        assertEquals(3, snapped.z, 1e-9);
        assertEquals(3, snapped.y(), 1e-9);
        assertSame(a, snapped.start);
        assertSame(b, snapped.end);
    }

    @Test
    public void intersectWithAnObliqueLine() {
        MapNode a = node(0, 0), b = node(10, 0);
        oneWay(a, b);
        ConnectionSplitter.Hit hit = ConnectionSplitter.findClosest(List.of(a, b), 5, 0.5, 1.0);
        ConnectionSplitter.Hit snapped = ConnectionSplitter.intersect(hit, 2, -2, 1, 1);
        assertNotNull(snapped);
        assertEquals(4, snapped.x, 1e-9);
        assertEquals(0, snapped.z, 1e-9);
    }

    @Test
    public void noIntersectionWithAParallelLineOrOutsideTheSegment() {
        MapNode a = node(0, 0), b = node(10, 0);
        oneWay(a, b);
        ConnectionSplitter.Hit hit = ConnectionSplitter.findClosest(List.of(a, b), 5, 0.5, 1.0);
        assertNull(ConnectionSplitter.intersect(hit, 0, 1, 1, 0));
        assertNull(ConnectionSplitter.intersect(hit, 12, 0, 0, 1));
        assertNull(ConnectionSplitter.intersect(hit, 0, 0, 0, 1));
    }

    //
    // would a click split: drives the "+" indicator and the click itself
    //

    @Test
    public void clickNearAConnectionOffItsNodesWouldSplit() {
        MapNode a = node(0, 0), b = node(10, 0);
        oneWay(a, b);
        ConnectionSplitter.Hit target = ConnectionSplitter.splitTarget(List.of(a, b), 5, 0.5, 1.0, false);
        assertNotNull(target);
        assertSame(a, target.start);
        assertEquals(5, target.x, 1e-9);
    }

    @Test
    public void clickOnANodeNeverSplits() {
        MapNode a = node(0, 0), b = node(10, 0);
        oneWay(a, b);
        assertNull(ConnectionSplitter.splitTarget(List.of(a, b), 5, 0.5, 1.0, true));
    }

    @Test
    public void clickAwayFromConnectionsWouldNotSplit() {
        MapNode a = node(0, 0), b = node(10, 0);
        oneWay(a, b);
        assertNull(ConnectionSplitter.splitTarget(List.of(a, b), 5, 3, 1.0, false));
    }
}
