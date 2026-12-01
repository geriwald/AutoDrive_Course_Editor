package AutoDriveEditor.RoadNetwork;

import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

/** Who moves and by how much when a node is dragged (spec 2026-12-01-path-deform-tool, 3.2 to 3.4). */
public class PathDeformTest {

    private final List<MapNode> network = new ArrayList<>();

    private MapNode node(double x, double z) {
        MapNode n = new MapNode(network.size() + 1, x, 0, z, MapNode.NODE_FLAG_REGULAR, false);
        network.add(n);
        return n;
    }

    private static void link(LinkType type, MapNode... chain) {
        for (int i = 0; i + 1 < chain.length; i++) LinkKinds.set(chain[i], chain[i + 1], type);
    }

    // a straight two-way road along x, one node per metre, from x = 0 to x = count - 1
    private MapNode[] road(int count) {
        MapNode[] n = new MapNode[count];
        for (int i = 0; i < count; i++) n[i] = node(i, 0);
        link(LinkType.TWO_WAY, n);
        return n;
    }

    private Map<MapNode, Double> weights(MapNode grabbed, double radius) {
        return PathDeform.of(new PathWalk(network), grabbed).weights(radius, Falloff.SMOOTH);
    }

    private static double w(Map<MapNode, Double> weights, MapNode n) {
        Double v = weights.get(n);
        return v == null ? 0 : v;
    }

    @Test
    public void theGrabbedNodeHasWeightOneAndTheFalloffFollowsTheDistanceAlongThePath() {
        MapNode[] n = road(41);
        Map<MapNode, Double> w = weights(n[20], 10);
        assertEquals(1, w(w, n[20]), 0);
        assertEquals(Falloff.SMOOTH.weight(0.5), w(w, n[25]), 1e-12);
        assertEquals(Falloff.SMOOTH.weight(0.5), w(w, n[15]), 1e-12);
        assertEquals(0, w(w, n[30]), 0);
        assertEquals(0, w(w, n[10]), 0);
        assertFalse("no zero weights are listed", w.containsValue(0.0));
        assertEquals(19, w.size());
    }

    @Test
    public void aJunctionCloserThanTheRadiusStaysAndTheFalloffEndsThere() {
        MapNode[] n = road(41);
        MapNode side = node(25, 10);
        link(LinkType.TWO_WAY, n[25], side);
        Map<MapNode, Double> w = weights(n[20], 10);
        assertEquals(0, w(w, n[25]), 0);
        assertEquals(0, w(w, side), 0);
        assertEquals(0, w(w, n[26]), 0);
        // effective radius 5 on that side
        assertEquals(Falloff.SMOOTH.weight(4 / 5.0), w(w, n[24]), 1e-12);
        // the other side keeps the full radius
        assertEquals(Falloff.SMOOTH.weight(0.5), w(w, n[15]), 1e-12);
    }

    @Test
    public void aDestinationStopsTheInfluence() {
        MapNode[] n = road(41);
        n[23].createMapMarker("Farm", "All");
        Map<MapNode, Double> w = weights(n[20], 10);
        assertEquals(0, w(w, n[23]), 0);
        assertEquals(0, w(w, n[24]), 0);
        assertEquals(Falloff.SMOOTH.weight(2 / 3.0), w(w, n[22]), 1e-12);
    }

    @Test
    public void aPathEndStaysWhenItIsNotTheGrabbedNode() {
        MapNode[] n = road(41);
        Map<MapNode, Double> w = weights(n[38], 10);
        assertEquals(0, w(w, n[40]), 0);
        assertEquals(Falloff.SMOOTH.weight(0.5), w(w, n[39]), 1e-12);
    }

    @Test
    public void aNodeWithNoWayOutStopsTheInfluence() {
        MapNode[] n = new MapNode[21];
        for (int i = 0; i < n.length; i++) n[i] = node(i, 0);
        link(LinkType.ONE_WAY, Arrays.copyOfRange(n, 0, 15));
        // n15 is reached from both sides, so it has a way in and no way out
        link(LinkType.ONE_WAY, n[14], n[15]);
        for (int i = 20; i > 15; i--) LinkKinds.set(n[i], n[i - 1], LinkType.ONE_WAY);
        Map<MapNode, Double> w = weights(n[10], 10);
        assertEquals(0, w(w, n[15]), 0);
        assertEquals(0, w(w, n[16]), 0);
        assertTrue(w(w, n[14]) > 0);
    }

    @Test
    public void theInfluenceFollowsThePathNotTheStraightDistance() {
        // a hairpin: out along z = 0, back along z = 2
        MapNode[] out = new MapNode[21], back = new MapNode[21];
        for (int i = 0; i <= 20; i++) out[i] = node(i, 0);
        for (int i = 0; i <= 20; i++) back[i] = node(20 - i, 2);
        link(LinkType.TWO_WAY, out);
        link(LinkType.TWO_WAY, out[20], back[0]);
        link(LinkType.TWO_WAY, back);
        // a separate road 1 m away
        MapNode[] other = new MapNode[21];
        for (int i = 0; i <= 20; i++) other[i] = node(i, -1);
        link(LinkType.TWO_WAY, other);
        Map<MapNode, Double> w = weights(out[10], 8);
        assertEquals("2 m away in a straight line, 22 m along the path", 0, w(w, back[10]), 0);
        for (MapNode o : other) assertEquals(0, w(w, o), 0);
        assertTrue(w(w, out[14]) > 0);
    }

    @Test
    public void aGrabbedPathEndMovesOneSide() {
        MapNode[] n = road(41);
        PathDeform d = PathDeform.of(new PathWalk(network), n[0]);
        assertEquals(1, d.rays().size());
        Map<MapNode, Double> w = d.weights(10, Falloff.SMOOTH);
        assertEquals(1, w(w, n[0]), 0);
        assertEquals(Falloff.SMOOTH.weight(0.5), w(w, n[5]), 1e-12);
    }

    @Test
    public void aGrabbedJunctionBendsEveryBranchToItsOwnAnchor() {
        MapNode j = node(0, 0);
        MapNode[] a = new MapNode[12], b = new MapNode[12], c = new MapNode[4];
        for (int i = 0; i < a.length; i++) a[i] = node(i + 1, 0);
        for (int i = 0; i < b.length; i++) b[i] = node(-(i + 1), 0);
        for (int i = 0; i < c.length; i++) c[i] = node(0, i + 1);
        link(LinkType.TWO_WAY, j, a[0]);
        link(LinkType.TWO_WAY, a);
        link(LinkType.TWO_WAY, j, b[0]);
        link(LinkType.TWO_WAY, b);
        link(LinkType.TWO_WAY, j, c[0]);
        link(LinkType.TWO_WAY, c);
        PathDeform d = PathDeform.of(new PathWalk(network), j);
        assertEquals(3, d.rays().size());
        Map<MapNode, Double> w = d.weights(10, Falloff.SMOOTH);
        assertEquals(1, w(w, j), 0);
        assertEquals(Falloff.SMOOTH.weight(0.5), w(w, a[4]), 1e-12);
        assertEquals(Falloff.SMOOTH.weight(0.5), w(w, b[4]), 1e-12);
        // the short branch ends at its dead end, 4 m away: effective radius 4
        assertEquals(0, w(w, c[3]), 0);
        assertEquals(Falloff.SMOOTH.weight(0.5), w(w, c[1]), 1e-12);
    }

    @Test
    public void aGrabbedDestinationMovesWithItsPath() {
        MapNode[] n = road(41);
        n[20].createMapMarker("Silo", "All");
        Map<MapNode, Double> w = weights(n[20], 10);
        assertEquals(1, w(w, n[20]), 0);
        assertTrue(w(w, n[22]) > 0);
    }

    @Test
    public void anIsolatedNodeMovesAlone() {
        MapNode g = node(0, 0);
        node(1, 0);
        Map<MapNode, Double> w = weights(g, 10);
        assertEquals(Collections.singletonMap(g, 1.0), w);
    }

    @Test
    public void aClosedLoopDeformsSymmetricallyAndTheRadiusIsHalfItsLength() {
        int count = 40;
        MapNode[] n = new MapNode[count];
        for (int i = 0; i < count; i++) {
            double a = 2 * Math.PI * i / count;
            n[i] = node(20 * Math.cos(a), 20 * Math.sin(a));
        }
        link(LinkType.TWO_WAY, n);
        link(LinkType.TWO_WAY, n[count - 1], n[0]);
        Map<MapNode, Double> w = weights(n[0], 200);
        for (int k = 1; k < count / 2; k++) assertEquals("node " + k, w(w, n[k]), w(w, n[count - k]), 1e-9);
        assertEquals("the far side stays", 0, w(w, n[count / 2]), 1e-12);
        assertTrue(w(w, n[count / 2 - 1]) > 0);
    }

    @Test
    public void theFixedEndsAreTheFirstNodesThatDoNotMove() {
        MapNode[] n = road(41);
        PathDeform d = PathDeform.of(new PathWalk(network), n[20]);
        Map<MapNode, Double> w = d.weights(10, Falloff.SMOOTH);
        assertEquals(new HashSet<>(Arrays.asList(n[10], n[30])), new HashSet<>(d.fixedEnds(w)));
    }

    @Test
    public void theWalkStopsBeyondTheLargestRadius() {
        MapNode[] n = road(600);
        PathDeform d = PathDeform.of(new PathWalk(network), n[300]);
        for (PathDeform.Ray r : d.rays()) assertTrue(r.nodes.size() <= PathDeform.MAX_RADIUS + 2);
        Map<MapNode, Double> w = d.weights(PathDeform.MAX_RADIUS, Falloff.LINEAR);
        assertEquals(Falloff.LINEAR.weight(0.5), w(w, n[400]), 1e-12);
        assertEquals(0, w(w, n[500]), 0);
    }

    @Test
    public void theRadiusIsClampedAndTheWheelScalesIt() {
        assertEquals(PathDeform.MIN_RADIUS, PathDeform.clampRadius(0.1), 0);
        assertEquals(PathDeform.MAX_RADIUS, PathDeform.clampRadius(1e6), 0);
        assertEquals(25 * 1.15, PathDeform.wheel(25, -1), 1e-9);
        assertEquals(25 / 1.15, PathDeform.wheel(25, 1), 1e-9);
        assertEquals(25, PathDeform.wheel(PathDeform.wheel(25, -3), 3), 1e-9);
    }
}
