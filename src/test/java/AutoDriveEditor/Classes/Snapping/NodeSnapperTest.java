package AutoDriveEditor.Classes.Snapping;

import AutoDriveEditor.Classes.Snapping.NodeSnapper.Kind;
import AutoDriveEditor.Classes.Snapping.NodeSnapper.SnapResult;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

public class NodeSnapperTest {

    private static final double EPS = 1e-9;
    // 8 px at zoom 1 and map scale 1
    private static final double TOL = 8.0;

    static final class N {
        final String name;
        final double x, z;
        final List<N> links = new ArrayList<>();
        N(String name, double x, double z) { this.name = name; this.x = x; this.z = z; }
        @Override public String toString() { return name; }
    }

    static final NodeSnapper.Geometry<N> GEOMETRY = new NodeSnapper.Geometry<N>() {
        @Override public double x(N n) { return n.x; }
        @Override public double z(N n) { return n.z; }
        @Override public Iterable<N> neighbours(N n) { return n.links; }
    };

    private static void link(N a, N b) {
        a.links.add(b);
        b.links.add(a);
    }

    private static NodeSnapper<N> snapper(Collection<N> nodes, N... excluded) {
        return new NodeSnapper<>(nodes, GEOMETRY, new HashSet<>(Arrays.asList(excluded)));
    }

    // --- node snap ---

    @Test
    public void snapsOntoANodeWithinRange() {
        N a = new N("a", 100, 100);
        SnapResult<N> r = snapper(List.of(a)).snap(105, 103, TOL, false);
        assertEquals(Kind.NODE, r.kind);
        assertSame(a, r.target);
        assertEquals(100, r.x, EPS);
        assertEquals(100, r.z, EPS);
    }

    @Test
    public void doesNotSnapOntoANodeOutOfRange() {
        N a = new N("a", 100, 100);
        // 20 m away on both axes: out of node, axis and extension range
        SnapResult<N> r = snapper(List.of(a)).snap(120, 120, TOL, false);
        assertEquals(Kind.NONE, r.kind);
        assertEquals(120, r.x, EPS);
        assertEquals(120, r.z, EPS);
    }

    @Test
    public void picksTheClosestNode() {
        N a = new N("a", 100, 100);
        N b = new N("b", 106, 100);
        SnapResult<N> r = snapper(List.of(a, b)).snap(104, 100, TOL, false);
        assertSame(b, r.target);
    }

    @Test
    public void toleranceScalesTheRange() {
        N a = new N("a", 100, 100);
        // at zoom 4 the 8 px radius is 2 m: a point 5 m away no longer snaps
        SnapResult<N> r = snapper(List.of(a)).snap(105, 130, 2.0, false);
        assertEquals(Kind.NONE, r.kind);
    }

    // --- axis snap ---

    @Test
    public void axisSnapOnXOnly() {
        N a = new N("a", 100, 0);
        SnapResult<N> r = snapper(List.of(a)).snap(103, 20, TOL, false);
        assertEquals(Kind.AXIS, r.kind);
        assertTrue(r.snappedX);
        assertFalse(r.snappedZ);
        assertEquals(100, r.x, EPS);
        assertEquals(20, r.z, EPS);
        assertSame(a, r.alignX);
        assertNull(r.alignZ);
    }

    @Test
    public void axisSnapOnZOnly() {
        N a = new N("a", 0, 100);
        SnapResult<N> r = snapper(List.of(a)).snap(20, 97, TOL, false);
        assertEquals(Kind.AXIS, r.kind);
        assertFalse(r.snappedX);
        assertTrue(r.snappedZ);
        assertEquals(20, r.x, EPS);
        assertEquals(100, r.z, EPS);
        assertSame(a, r.alignZ);
    }

    @Test
    public void axisSnapOnBothAxesFromDifferentNodes() {
        N a = new N("a", 100, 0);
        N b = new N("b", 80, 22);
        SnapResult<N> r = snapper(List.of(a, b)).snap(102, 20, TOL, false);
        assertEquals(Kind.AXIS, r.kind);
        assertTrue(r.snappedX);
        assertTrue(r.snappedZ);
        assertEquals(100, r.x, EPS);
        assertEquals(22, r.z, EPS);
        assertSame(a, r.alignX);
        assertSame(b, r.alignZ);
    }

    @Test
    public void axisSnapIgnoresNodesBeyondTheSearchRadius() {
        N far = new N("far", 100, 500);
        SnapResult<N> r = snapper(List.of(far)).snap(103, 0, TOL, false);
        assertEquals(Kind.NONE, r.kind);
    }

    @Test
    public void axisOnlyQueryRestrictsTheAxis() {
        N a = new N("a", 100, 0);
        N b = new N("b", 80, 22);
        SnapResult<N> r = snapper(List.of(a, b)).snapAxisOnly(102, 20, TOL, false, true, false);
        assertEquals(Kind.AXIS, r.kind);
        assertTrue(r.snappedX);
        assertFalse(r.snappedZ);
        assertEquals(20, r.z, EPS);
    }

    // --- extension line ---

    @Test
    public void snapsOntoTheExtensionOfAConnection() {
        // a road going east along z = x * 0.5, ending at e
        N p = new N("p", 0, 0);
        N e = new N("e", 40, 20);
        link(p, e);
        // a point past e, 3 m off the line, not aligned with any node
        double ux = 2 / Math.sqrt(5), uz = 1 / Math.sqrt(5);
        double cx = 40 + 20 * ux - 3 * uz;
        double cz = 20 + 20 * uz + 3 * ux;
        SnapResult<N> r = snapper(List.of(p, e)).snap(cx, cz, TOL, false);
        assertEquals(Kind.EXTENSION, r.kind);
        assertSame(p, r.lineFrom);
        assertSame(e, r.lineTo);
        // the snapped point lies on the line z = x / 2, 20 m past e
        assertEquals(r.x / 2, r.z, 1e-6);
        assertEquals(40 + 20 * ux, r.x, 1e-6);
    }

    @Test
    public void ignoresTheExtensionBehindTheEndpoint() {
        N p = new N("p", 0, 0);
        N e = new N("e", 40, 20);
        link(p, e);
        // a point between p and e, next to the connection itself: the
        // extension only starts past the endpoint
        SnapResult<N> r = snapper(List.of(p, e)).snap(20, 10.0 + 1, TOL, false);
        assertNotEquals(Kind.EXTENSION, r.kind);
    }

    @Test
    public void ignoresAnExtensionWhoseEndpointIsTooFar() {
        N p = new N("p", 0, 0);
        N e = new N("e", 100, 0);
        link(p, e);
        // 40 m past e, near the line: the endpoint is out of the 30 m range
        SnapResult<N> r = snapper(List.of(p, e)).snap(140, 2, TOL, false);
        assertNotEquals(Kind.EXTENSION, r.kind);
    }

    @Test
    public void extensionIgnoresConnectionsToMovingNodes() {
        // dragging the end of a road: a-b-c, c moves. The extension of a-b
        // still applies, the one of b-c (c is moving) does not.
        N a = new N("a", 0, 0);
        N b = new N("b", 30, 30);
        N c = new N("c", 50, 30);
        link(a, b);
        link(b, c);
        SnapResult<N> r = snapper(List.of(a, b, c), c).snap(51, 49, TOL, false);
        assertEquals(Kind.EXTENSION, r.kind);
        assertSame(a, r.lineFrom);
        assertSame(b, r.lineTo);
        assertEquals(r.x, r.z, 1e-6);
    }

    // --- priority ---

    @Test
    public void nodeBeatsExtensionAndAxis() {
        N p = new N("p", 0, 0);
        N e = new N("e", 40, 0);
        N target = new N("t", 60, 0);
        link(p, e);
        SnapResult<N> r = snapper(List.of(p, e, target)).snap(62, 1, TOL, false);
        assertEquals(Kind.NODE, r.kind);
        assertSame(target, r.target);
    }

    @Test
    public void extensionBeatsAxis() {
        N p = new N("p", 0, 0);
        N e = new N("e", 40, 40);
        link(p, e);
        // a lone node whose x the cursor nearly matches
        N side = new N("side", 63, 0);
        SnapResult<N> r = snapper(List.of(p, e, side)).snap(60, 61, TOL, false);
        assertEquals(Kind.EXTENSION, r.kind);
        assertEquals(r.x, r.z, 1e-6);
    }

    @Test
    public void axisAppliesWhenNothingElseDoes() {
        N a = new N("a", 10, 0);
        SnapResult<N> r = snapper(List.of(a)).snap(12, 25, TOL, false);
        assertEquals(Kind.AXIS, r.kind);
    }

    // --- exclusion and bypass ---

    @Test
    public void movingSelectionIsNeverATarget() {
        N moving = new N("m", 100, 100);
        N other = new N("o", 300, 300);
        SnapResult<N> r = snapper(List.of(moving, other), moving).snap(101, 101, TOL, false);
        assertEquals(Kind.NONE, r.kind);
    }

    @Test
    public void movingSelectionIsNotUsedForAlignment() {
        N moving = new N("m", 100, 0);
        SnapResult<N> r = snapper(List.of(moving), moving).snap(103, 50, TOL, false);
        assertEquals(Kind.NONE, r.kind);
    }

    @Test
    public void bypassDisablesSnapping() {
        N a = new N("a", 100, 100);
        SnapResult<N> r = snapper(List.of(a)).snap(101, 101, TOL, true);
        assertEquals(Kind.NONE, r.kind);
        assertEquals(101, r.x, EPS);
        assertEquals(101, r.z, EPS);
    }

    @Test
    public void emptyNetworkNeverSnaps() {
        SnapResult<N> r = snapper(Collections.emptyList()).snap(1, 2, TOL, false);
        assertEquals(Kind.NONE, r.kind);
    }

    // --- performance ---

    @Test
    public void oneQueryOn15kNodesTakesUnderOneMillisecond() {
        Random rnd = new Random(42);
        List<N> nodes = new ArrayList<>();
        // 15k nodes on a 2 km map, chained into roads of 50 nodes
        N prev = null;
        for (int i = 0; i < 15000; i++) {
            N n = new N("n" + i, rnd.nextDouble() * 2048 - 1024, rnd.nextDouble() * 2048 - 1024);
            if (prev != null && i % 50 != 0) link(prev, n);
            nodes.add(n);
            prev = n;
        }
        long buildStart = System.nanoTime();
        NodeSnapper<N> s = snapper(nodes);
        long buildNs = System.nanoTime() - buildStart;

        double[] qx = new double[2000], qz = new double[2000];
        for (int i = 0; i < qx.length; i++) {
            qx[i] = rnd.nextDouble() * 2048 - 1024;
            qz[i] = rnd.nextDouble() * 2048 - 1024;
        }
        // warm up the JIT
        for (int i = 0; i < qx.length; i++) s.snap(qx[i], qz[i], TOL, false);

        long start = System.nanoTime();
        int hits = 0;
        for (int i = 0; i < qx.length; i++) {
            if (s.snap(qx[i], qz[i], TOL, false).kind != Kind.NONE) hits++;
        }
        double avgMs = (System.nanoTime() - start) / 1e6 / qx.length;
        System.out.printf("NodeSnapper perf: build %.2f ms, %.4f ms per query, %d/%d snapped%n",
                buildNs / 1e6, avgMs, hits, qx.length);
        assertTrue("average query took " + avgMs + " ms", avgMs < 1.0);
    }
}
