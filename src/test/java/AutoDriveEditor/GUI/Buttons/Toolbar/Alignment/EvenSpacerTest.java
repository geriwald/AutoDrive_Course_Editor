package AutoDriveEditor.GUI.Buttons.Toolbar.Alignment;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EvenSpacerTest {

    private static final double EPS = 1e-9;
    /** Positions are rounded to 3 decimals like every other edit, so geometry checks allow that much. */
    private static final double TOL = 1e-3;

    private static MapNode node(int id, double x, double y, double z) {
        return new MapNode(id, x, y, z, MapNode.NODE_FLAG_REGULAR, false);
    }

    private static void connect(MapNode from, MapNode to) {
        from.outgoing.add(to);
        to.incoming.add(from);
    }

    private static List<MapNode> chain(MapNode... nodes) {
        for (int i = 0; i + 1 < nodes.length; i++) connect(nodes[i], nodes[i + 1]);
        return Arrays.asList(nodes);
    }

    /** X/Z polyline snapshot of the nodes, in order. */
    private static double[][] snapshot(List<MapNode> nodes) {
        double[][] points = new double[nodes.size()][];
        for (int i = 0; i < nodes.size(); i++) points[i] = new double[]{nodes.get(i).x, nodes.get(i).z};
        return points;
    }

    /** Distance from (x, z) to the polyline, and the arc length of the closest point. */
    private static double[] locateOnPolyline(double[][] poly, double x, double z) {
        double bestDistance = Double.MAX_VALUE;
        double bestArc = 0;
        double arc = 0;
        for (int i = 0; i + 1 < poly.length; i++) {
            double ax = poly[i][0], az = poly[i][1];
            double dx = poly[i + 1][0] - ax, dz = poly[i + 1][1] - az;
            double len = Math.hypot(dx, dz);
            double t = len == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (z - az) * dz) / (len * len)));
            double px = ax + t * dx, pz = az + t * dz;
            double distance = Math.hypot(x - px, z - pz);
            if (distance < bestDistance) {
                bestDistance = distance;
                bestArc = arc + t * len;
            }
            arc += len;
        }
        return new double[]{bestDistance, bestArc};
    }

    private static double polylineLength(double[][] poly) {
        double length = 0;
        for (int i = 0; i + 1 < poly.length; i++) length += Math.hypot(poly[i + 1][0] - poly[i][0], poly[i + 1][1] - poly[i][1]);
        return length;
    }

    // --- chain: arc-length spacing ---

    @Test
    public void aCurvedChainIsSpacedEvenlyAlongItsOwnPolyline() {
        // an L-shaped lane with uneven node spacing: 0 -> 1 -> 7 -> corner (10,0) -> (10,2) -> (10,10)
        List<MapNode> lane = chain(
                node(1, 0, 0, 0), node(2, 1, 0, 0), node(3, 7, 0, 0),
                node(4, 10, 0, 0), node(5, 10, 0, 2), node(6, 10, 0, 10));
        double[][] before = snapshot(lane);
        double total = polylineLength(before);
        MapNode first = lane.get(0), last = lane.get(5);

        EvenSpacer.apply(EvenSpacer.computeMoves(lane, LineAligner.NO_HEIGHTMAP));

        assertEquals(0, first.x, 0);
        assertEquals(0, first.z, 0);
        assertEquals(10, last.x, 0);
        assertEquals(10, last.z, 0);
        double step = total / (lane.size() - 1);
        for (int i = 0; i < lane.size(); i++) {
            double[] located = locateOnPolyline(before, lane.get(i).x, lane.get(i).z);
            assertEquals("node " + i + " left the lane", 0, located[0], TOL);
            assertEquals("node " + i + " arc position", i * step, located[1], TOL);
        }
    }

    @Test
    public void aCurvedChainGivesEqualStepsBetweenConsecutiveNodes() {
        // a quarter circle sampled unevenly: the corner cutting of each new
        // chord is the same when the arc steps are the same
        double r = 50;
        double[] angles = {0, 0.05, 0.1, 0.6, 1.2, 1.4, Math.PI / 2};
        MapNode[] nodes = new MapNode[angles.length];
        for (int i = 0; i < angles.length; i++) nodes[i] = node(i + 1, r * Math.cos(angles[i]), 0, r * Math.sin(angles[i]));
        List<MapNode> lane = chain(nodes);
        double[][] before = snapshot(lane);

        EvenSpacer.apply(EvenSpacer.computeMoves(lane, LineAligner.NO_HEIGHTMAP));

        double[] arcs = new double[lane.size()];
        for (int i = 0; i < lane.size(); i++) {
            double[] located = locateOnPolyline(before, lane.get(i).x, lane.get(i).z);
            assertEquals(0, located[0], TOL);
            arcs[i] = located[1];
        }
        double step = arcs[1] - arcs[0];
        for (int i = 1; i < arcs.length; i++) {
            assertEquals("step " + i, step, arcs[i] - arcs[i - 1], TOL);
        }
    }

    @Test
    public void chainOrderIsKeptWhateverTheSelectionOrder() {
        MapNode a = node(1, 0, 0, 0), b = node(2, 9, 0, 0), c = node(3, 10, 0, 0), d = node(4, 30, 0, 0);
        chain(a, b, c, d);

        EvenSpacer.apply(EvenSpacer.computeMoves(Arrays.asList(c, d, a, b), LineAligner.NO_HEIGHTMAP));

        assertEquals(10, b.x, TOL);
        assertEquals(20, c.x, TOL);
    }

    // --- chain: straight lane ---

    @Test
    public void aStraightChainGetsEqualStepsOnTheLine() {
        MapNode a = node(1, 0, 0, 0), b = node(2, 1, 0, 1), c = node(3, 2, 0, 2), d = node(4, 9, 0, 9), e = node(5, 12, 0, 12);
        List<MapNode> lane = chain(a, b, c, d, e);

        EvenSpacer.apply(EvenSpacer.computeMoves(lane, LineAligner.NO_HEIGHTMAP));

        for (int i = 0; i < lane.size(); i++) {
            assertEquals(3 * i, lane.get(i).x, TOL);
            assertEquals(3 * i, lane.get(i).z, TOL);
        }
    }

    // --- not a chain ---

    @Test
    public void unconnectedNodesAreSpacedOnTheSegmentBetweenTheFarthestPairInProjectionOrder() {
        // farthest pair: a (0,0) and b (20,0). Projections: q at 15, p at 2, so p comes first.
        MapNode a = node(1, 0, 0, 0);
        MapNode q = node(2, 15, 0, 4);
        MapNode b = node(3, 20, 0, 0);
        MapNode p = node(4, 2, 0, -3);

        List<LineAligner.NodeMove> moves = EvenSpacer.computeMoves(Arrays.asList(q, a, b, p), LineAligner.NO_HEIGHTMAP);
        EvenSpacer.apply(moves);

        assertEquals(2, moves.size());
        assertEquals(0, a.x, 0);
        assertEquals(20, b.x, 0);
        assertEquals(20.0 / 3, p.x, TOL);
        assertEquals(0, p.z, TOL);
        assertEquals(40.0 / 3, q.x, TOL);
        assertEquals(0, q.z, TOL);
    }

    @Test
    public void aBranchingSelectionUsesTheSegmentFallback() {
        MapNode hub = node(1, 5, 0, 0);
        MapNode left = node(2, 0, 0, 0);
        MapNode right = node(3, 30, 0, 0);
        MapNode spur = node(4, 6, 0, 3);
        connect(left, hub);
        connect(hub, right);
        connect(hub, spur);

        EvenSpacer.apply(EvenSpacer.computeMoves(Arrays.asList(hub, left, right, spur), LineAligner.NO_HEIGHTMAP));

        // projections: hub 5, spur 6 -> hub then spur
        assertEquals(10, hub.x, TOL);
        assertEquals(20, spur.x, TOL);
        assertEquals(0, spur.z, TOL);
    }

    // --- height ---

    @Test
    public void heightComesFromTheHeightmapAtTheNewPosition() {
        List<MapNode> lane = chain(node(1, 0, 10, 0), node(2, 1, 99, 0), node(3, 10, 20, 0));
        List<double[]> asked = new ArrayList<>();

        EvenSpacer.apply(EvenSpacer.computeMoves(lane, (x, z) -> {
            asked.add(new double[]{x, z});
            return 31.642;
        }));

        assertEquals(31.642, lane.get(1).y, EPS);
        assertEquals(1, asked.size());
        assertEquals(5, asked.get(0)[0], TOL);
        assertEquals(0, asked.get(0)[1], TOL);
    }

    @Test
    public void withoutAHeightmapTheHeightIsInterpolatedAlongTheLane() {
        // lane x 0, 2, 4, 12 with heights 10, 12, 99, 20; targets at x 4 and 8
        List<MapNode> lane = chain(node(1, 0, 10, 0), node(2, 2, 12, 0), node(3, 4, 99, 0), node(4, 12, 20, 0));

        EvenSpacer.apply(EvenSpacer.computeMoves(lane, LineAligner.NO_HEIGHTMAP));

        assertEquals(4, lane.get(1).x, TOL);
        assertEquals(8, lane.get(2).x, TOL);
        // the heights are read on the lane as it was before the move
        assertEquals(99, lane.get(1).y, TOL);
        assertEquals(99 + 0.5 * (20 - 99), lane.get(2).y, TOL);
    }

    @Test
    public void nonFiniteHeightmapValuesFallBackToInterpolation() {
        List<MapNode> a = chain(node(1, 0, 10, 0), node(2, 1, 99, 0), node(3, 10, 20, 0));
        List<MapNode> b = chain(node(1, 0, 10, 0), node(2, 1, 99, 0), node(3, 10, 20, 0));

        EvenSpacer.apply(EvenSpacer.computeMoves(a, (x, z) -> Double.POSITIVE_INFINITY));
        EvenSpacer.apply(EvenSpacer.computeMoves(b, (x, z) -> Double.NaN));

        // x=5 is on the second segment (1..10), heights 99..20
        assertEquals(99 + (4.0 / 9) * (20 - 99), a.get(1).y, TOL);
        assertEquals(99 + (4.0 / 9) * (20 - 99), b.get(1).y, TOL);
    }

    @Test
    public void theSegmentFallbackInterpolatesHeightBetweenTheEndpoints() {
        MapNode a = node(1, 0, 10, 0);
        MapNode m = node(2, 3, 99, 2);
        MapNode b = node(3, 10, 20, 0);

        EvenSpacer.apply(EvenSpacer.computeMoves(Arrays.asList(a, m, b), LineAligner.NO_HEIGHTMAP));

        assertEquals(5, m.x, TOL);
        assertEquals(15, m.y, TOL);
    }

    @Test
    public void aZeroHeightmapValueIsAValidHeight() {
        List<MapNode> lane = chain(node(1, 0, 10, 0), node(2, 1, 99, 0), node(3, 10, 20, 0));

        EvenSpacer.apply(EvenSpacer.computeMoves(lane, (x, z) -> 0));

        assertEquals(0, lane.get(1).y, EPS);
    }

    // --- undo / redo ---

    @Test
    public void undoAndRedoRestoreExactPositions() {
        List<MapNode> lane = chain(
                node(1, 0.001, 10.123, 0.007), node(2, 1.333, 12.789, 2.221),
                node(3, 2.667, 13.457, -1.113), node(4, 10.009, 20.011, 0.003));
        MapNode m1 = lane.get(1), m2 = lane.get(2);
        double[][] before = {{m1.x, m1.y, m1.z}, {m2.x, m2.y, m2.z}};

        List<LineAligner.NodeMove> moves = EvenSpacer.computeMoves(lane, (x, z) -> 17.5);
        LineAlignmentChanger changer = new LineAlignmentChanger(moves);
        EvenSpacer.apply(moves);
        double[][] after = {{m1.x, m1.y, m1.z}, {m2.x, m2.y, m2.z}};
        assertTrue(after[0][0] != before[0][0]);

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

    // --- degenerate cases ---

    @Test
    public void fewerThanThreeNodesGiveNoMoves() {
        assertTrue(EvenSpacer.computeMoves(new ArrayList<>(), LineAligner.NO_HEIGHTMAP).isEmpty());
        assertTrue(EvenSpacer.computeMoves(Arrays.asList(node(1, 0, 0, 0)), LineAligner.NO_HEIGHTMAP).isEmpty());
        assertTrue(EvenSpacer.computeMoves(chain(node(1, 0, 0, 0), node(2, 5, 0, 0)), LineAligner.NO_HEIGHTMAP).isEmpty());
    }

    @Test
    public void zeroLengthGivesNoMoves() {
        // all on the same X/Z spot, as a chain and as loose nodes
        assertTrue(EvenSpacer.computeMoves(chain(node(1, 3, 0, 3), node(2, 3, 5, 3), node(3, 3, 9, 3)), LineAligner.NO_HEIGHTMAP).isEmpty());
        assertTrue(EvenSpacer.computeMoves(Arrays.asList(node(1, 3, 0, 3), node(2, 3, 5, 3), node(3, 3, 9, 3)), LineAligner.NO_HEIGHTMAP).isEmpty());
    }

    @Test
    public void aUTurnChainIsSpacedAlongThePathNotTheChord() {
        // the chain ends are 10 m apart but the lane is 30 m long
        List<MapNode> lane = chain(node(1, 0, 0, 0), node(2, 10, 0, 0), node(3, 10, 0, 1), node(4, 10, 0, 10), node(5, 0, 0, 10.001));
        double[][] before = snapshot(lane);
        double total = polylineLength(before);

        EvenSpacer.apply(EvenSpacer.computeMoves(lane, LineAligner.NO_HEIGHTMAP));

        for (int i = 0; i < lane.size(); i++) {
            assertEquals(i * total / 4, locateOnPolyline(before, lane.get(i).x, lane.get(i).z)[1], TOL);
        }
    }
}
