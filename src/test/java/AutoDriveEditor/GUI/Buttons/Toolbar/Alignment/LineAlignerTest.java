package AutoDriveEditor.GUI.Buttons.Toolbar.Alignment;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class LineAlignerTest {

    private static final double EPS = 1e-9;

    private static MapNode node(int id, double x, double y, double z) {
        return new MapNode(id, x, y, z, MapNode.NODE_FLAG_REGULAR, false);
    }

    private static void connect(MapNode from, MapNode to) {
        from.outgoing.add(to);
        to.incoming.add(from);
    }

    private static void connectDual(MapNode a, MapNode b) {
        connect(a, b);
        connect(b, a);
    }

    private static void assertEndpoints(MapNode[] ends, MapNode a, MapNode b) {
        assertTrue("unexpected endpoints " + ends[0].id + "," + ends[1].id,
                (ends[0] == a && ends[1] == b) || (ends[0] == b && ends[1] == a));
    }

    // --- endpoint detection ---

    @Test
    public void chainEndpointsAreTheEndsOfTheChainNotTheFarthestPair() {
        // The chain doubles back: 1 -> 2 -> 3 -> 4, and node 2 is farther from 4
        // than node 1 is, so a farthest-pair search would pick 2 and 4.
        MapNode n1 = node(1, 0, 0, 0);
        MapNode n2 = node(2, -5, 0, 1);
        MapNode n3 = node(3, 5, 0, -1);
        MapNode n4 = node(4, 10, 0, 0);
        connect(n1, n2);
        connect(n2, n3);
        connect(n3, n4);
        List<MapNode> selection = Arrays.asList(n3, n1, n4, n2);

        assertEndpoints(LineAligner.findEndpoints(selection), n1, n4);
    }

    @Test
    public void chainWithDualAndReverseConnectionsIsStillAChain() {
        MapNode n1 = node(1, 0, 0, 0);
        MapNode n2 = node(2, 4, 0, 1);
        MapNode n3 = node(3, 8, 0, -1);
        connectDual(n1, n2);
        n3.outgoing.add(n2); // reverse connection: only the start node knows it
        List<MapNode> selection = Arrays.asList(n2, n3, n1);

        assertEndpoints(LineAligner.findEndpoints(selection), n1, n3);
    }

    @Test
    public void connectionsLeavingTheSelectionAreIgnored() {
        MapNode outside = node(99, 50, 0, 50);
        MapNode n1 = node(1, 0, 0, 0);
        MapNode n2 = node(2, 4, 0, 1);
        MapNode n3 = node(3, 8, 0, 0);
        connect(outside, n1);
        connect(n1, n2);
        connect(n2, n3);
        connect(n3, outside);

        assertEndpoints(LineAligner.findEndpoints(Arrays.asList(n1, n2, n3)), n1, n3);
    }

    @Test
    public void unconnectedNodesUseTheFarthestPair() {
        MapNode a = node(1, 0, 0, 0);
        MapNode b = node(2, 3, 0, 1);
        MapNode c = node(3, 20, 0, 2);
        MapNode d = node(4, 7, 0, -1);

        assertEndpoints(LineAligner.findEndpoints(Arrays.asList(b, a, d, c)), a, c);
    }

    @Test
    public void aBranchingSelectionUsesTheFarthestPair() {
        // a Y shape is not a chain
        MapNode hub = node(1, 0, 0, 0);
        MapNode a = node(2, -10, 0, 0);
        MapNode b = node(3, 10, 0, 1);
        MapNode c = node(4, 2, 0, 8);
        connect(a, hub);
        connect(hub, b);
        connect(hub, c);

        assertEndpoints(LineAligner.findEndpoints(Arrays.asList(hub, a, b, c)), a, b);
    }

    @Test
    public void aClosedLoopUsesTheFarthestPair() {
        MapNode a = node(1, 0, 0, 0);
        MapNode b = node(2, 10, 0, 0);
        MapNode c = node(3, 10, 0, 3);
        connect(a, b);
        connect(b, c);
        connect(c, a);

        assertEndpoints(LineAligner.findEndpoints(Arrays.asList(a, b, c)), a, c);
    }

    @Test
    public void farthestPairIgnoresHeight() {
        MapNode a = node(1, 0, 0, 0);
        MapNode b = node(2, 5, 500, 0);
        MapNode c = node(3, 6, 0, 0);

        assertEndpoints(LineAligner.findEndpoints(Arrays.asList(a, b, c)), a, c);
    }

    @Test
    public void fewerThanTwoNodesHaveNoEndpoints() {
        assertNull(LineAligner.findEndpoints(new ArrayList<>()));
        assertNull(LineAligner.findEndpoints(Arrays.asList(node(1, 0, 0, 0))));
    }

    // --- projection and clamping ---

    @Test
    public void middleNodesAreProjectedOrthogonallyOntoTheSegment() {
        MapNode a = node(1, 0, 10, 0);
        MapNode m = node(2, 4, 10, 3);
        MapNode b = node(3, 10, 10, 0);

        LineAligner.apply(LineAligner.computeMoves(Arrays.asList(a, m, b), LineAligner.NO_HEIGHTMAP));

        assertEquals(4, m.x, EPS);
        assertEquals(0, m.z, EPS);
    }

    @Test
    public void projectionWorksOnADiagonalLine() {
        MapNode a = node(1, 0, 0, 0);
        MapNode m = node(2, 0, 0, 10);
        MapNode b = node(3, 20, 0, 20);

        LineAligner.apply(LineAligner.computeMoves(Arrays.asList(a, m, b), LineAligner.NO_HEIGHTMAP));

        assertEquals(5, m.x, EPS);
        assertEquals(5, m.z, EPS);
    }

    @Test
    public void nodesProjectingBeyondTheEndsAreClamped() {
        // a and b are the chain ends, the two middle nodes overshoot the segment
        MapNode a = node(1, 0, 0, 0);
        MapNode before = node(2, -3, 0, 1);
        MapNode after = node(3, 14, 0, -1);
        MapNode b = node(4, 10, 0, 0);
        connect(a, before);
        connect(before, after);
        connect(after, b);

        LineAligner.apply(LineAligner.computeMoves(Arrays.asList(a, before, after, b), LineAligner.NO_HEIGHTMAP));

        assertEquals(0, before.x, EPS);
        assertEquals(0, before.z, EPS);
        assertEquals(10, after.x, EPS);
        assertEquals(0, after.z, EPS);
    }

    @Test
    public void chainOrderIsKeptAlongTheLine() {
        // 1 -> 2 -> 3 -> 4 -> 5, but node 3 sits behind node 2 along the line:
        // it must not be placed before node 2, or the lane would fold back.
        MapNode n1 = node(1, 0, 0, 0);
        MapNode n2 = node(2, 6, 0, 1);
        MapNode n3 = node(3, 4, 0, -1);
        MapNode n4 = node(4, 8, 0, 1);
        MapNode n5 = node(5, 10, 0, 0);
        connect(n1, n2);
        connect(n2, n3);
        connect(n3, n4);
        connect(n4, n5);

        LineAligner.apply(LineAligner.computeMoves(Arrays.asList(n1, n2, n3, n4, n5), LineAligner.NO_HEIGHTMAP));

        assertEquals(6, n2.x, EPS);
        assertTrue("node 3 went behind node 2: " + n3.x, n3.x >= n2.x);
        assertEquals(8, n4.x, EPS);
    }

    @Test
    public void spacingIsNotChanged() {
        MapNode a = node(1, 0, 0, 0);
        MapNode m1 = node(2, 1, 0, 0.5);
        MapNode m2 = node(3, 2, 0, -0.5);
        MapNode b = node(4, 10, 0, 0);

        LineAligner.apply(LineAligner.computeMoves(Arrays.asList(a, m1, m2, b), LineAligner.NO_HEIGHTMAP));

        assertEquals(1, m1.x, EPS);
        assertEquals(2, m2.x, EPS);
    }

    // --- endpoints stay put ---

    @Test
    public void endpointsAreNotMoved() {
        MapNode a = node(1, 1.25, 7.5, -2.5);
        MapNode m = node(2, 4, 3, 3);
        MapNode b = node(3, 11.75, 9.25, 4.5);
        List<MapNode> selection = Arrays.asList(m, b, a);

        List<LineAligner.NodeMove> moves = LineAligner.computeMoves(selection, (x, z) -> 42);
        LineAligner.apply(moves);

        assertEquals(1.25, a.x, 0);
        assertEquals(7.5, a.y, 0);
        assertEquals(-2.5, a.z, 0);
        assertEquals(11.75, b.x, 0);
        assertEquals(9.25, b.y, 0);
        assertEquals(4.5, b.z, 0);
        for (LineAligner.NodeMove move : moves) {
            assertTrue(move.node != a && move.node != b);
        }
    }

    @Test
    public void fewerThanThreeNodesOrADegenerateLineGiveNoMoves() {
        assertTrue(LineAligner.computeMoves(Arrays.asList(node(1, 0, 0, 0), node(2, 5, 0, 0)), LineAligner.NO_HEIGHTMAP).isEmpty());
        assertTrue(LineAligner.computeMoves(Arrays.asList(node(1, 0, 0, 0), node(2, 0, 3, 0), node(3, 0, 5, 0)), LineAligner.NO_HEIGHTMAP).isEmpty());
    }

    // --- height ---

    @Test
    public void heightComesFromTheHeightmapAtTheNewPosition() {
        MapNode a = node(1, 0, 10, 0);
        MapNode m = node(2, 4, 99, 3);
        MapNode b = node(3, 10, 20, 0);
        double[] asked = new double[2];

        LineAligner.apply(LineAligner.computeMoves(Arrays.asList(a, m, b), (x, z) -> {
            asked[0] = x;
            asked[1] = z;
            return 31.642;
        }));

        assertEquals(31.642, m.y, EPS);
        assertEquals(4, asked[0], EPS);
        assertEquals(0, asked[1], EPS);
    }

    @Test
    public void withoutAHeightmapTheHeightIsInterpolatedBetweenTheEndpoints() {
        MapNode a = node(1, 0, 10, 0);
        MapNode m = node(2, 4, 99, 3);
        MapNode b = node(3, 10, 20, 0);

        LineAligner.apply(LineAligner.computeMoves(Arrays.asList(a, m, b), LineAligner.NO_HEIGHTMAP));

        assertEquals(14, m.y, EPS);
    }

    @Test
    public void aNonFiniteHeightmapValueFallsBackToInterpolation() {
        // an unpatched editor divides by a zero heightmap scale
        MapNode a = node(1, 0, 10, 0);
        MapNode m = node(2, 5, 99, 3);
        MapNode b = node(3, 10, 20, 0);

        LineAligner.apply(LineAligner.computeMoves(Arrays.asList(a, m, b), (x, z) -> Double.POSITIVE_INFINITY));

        assertEquals(15, m.y, EPS);
    }

    @Test
    public void aZeroHeightmapValueIsAValidHeight() {
        MapNode a = node(1, 0, 10, 0);
        MapNode m = node(2, 5, 99, 3);
        MapNode b = node(3, 10, 20, 0);

        LineAligner.apply(LineAligner.computeMoves(Arrays.asList(a, m, b), (x, z) -> 0));

        assertEquals(0, m.y, EPS);
    }

    // --- undo / redo ---

    @Test
    public void undoRestoresTheExactPreviousPosition() {
        MapNode a = node(1, 0.001, 10.123, 0.007);
        MapNode m1 = node(2, 3.333, 12.789, 2.221);
        MapNode m2 = node(3, 6.667, 13.457, -1.113);
        MapNode b = node(4, 10.009, 20.011, 0.003);
        List<MapNode> selection = Arrays.asList(a, m1, m2, b);
        double[][] before = {{m1.x, m1.y, m1.z}, {m2.x, m2.y, m2.z}};

        List<LineAligner.NodeMove> moves = LineAligner.computeMoves(selection, (x, z) -> 17.5);
        LineAlignmentChanger changer = new LineAlignmentChanger(moves);
        LineAligner.apply(moves);
        double[][] after = {{m1.x, m1.y, m1.z}, {m2.x, m2.y, m2.z}};

        changer.revertPositions();
        assertEquals(before[0][0], m1.x, 0);
        assertEquals(before[0][1], m1.y, 0);
        assertEquals(before[0][2], m1.z, 0);
        assertEquals(before[1][0], m2.x, 0);
        assertEquals(before[1][1], m2.y, 0);
        assertEquals(before[1][2], m2.z, 0);

        changer.reapplyPositions();
        assertEquals(after[0][0], m1.x, 0);
        assertEquals(after[0][1], m1.y, 0);
        assertEquals(after[0][2], m1.z, 0);
        assertEquals(after[1][0], m2.x, 0);
        assertEquals(after[1][1], m2.y, 0);
        assertEquals(after[1][2], m2.z, 0);
    }

    @Test
    public void movesReferenceTheSelectedNodes() {
        MapNode a = node(1, 0, 0, 0);
        MapNode m = node(2, 5, 0, 3);
        MapNode b = node(3, 10, 0, 0);
        List<LineAligner.NodeMove> moves = LineAligner.computeMoves(Arrays.asList(a, m, b), LineAligner.NO_HEIGHTMAP);
        assertEquals(1, moves.size());
        assertSame(m, moves.get(0).node);
    }
}
