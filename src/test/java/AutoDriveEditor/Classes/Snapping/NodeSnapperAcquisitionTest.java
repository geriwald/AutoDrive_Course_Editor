package AutoDriveEditor.Classes.Snapping;

import AutoDriveEditor.Classes.Snapping.NodeSnapper.Kind;
import AutoDriveEditor.Classes.Snapping.NodeSnapper.SnapResult;
import AutoDriveEditor.Classes.Snapping.NodeSnapperTest.N;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

public class NodeSnapperAcquisitionTest {

    private static final double TOL = 8.0;

    private static NodeSnapper<N> snapper(Collection<N> nodes, N... excluded) {
        return new NodeSnapper<>(nodes, NodeSnapperTest.GEOMETRY, new HashSet<>(Arrays.asList(excluded)));
    }

    private static void link(N a, N b) {
        a.links.add(b);
        b.links.add(a);
    }

    // --- ranking of the plain alignment ---

    @Test
    public void alignmentPrefersTheNearestNodeOverTheExactestAxis() {
        N near = new N("near", 103, 20);
        N far = new N("far", 100.5, 90);
        SnapResult<N> r = snapper(List.of(near, far)).snap(100, 0, TOL, false);
        assertEquals(Kind.AXIS, r.kind);
        assertSame(near, r.alignX);
        assertEquals(103, r.x, 1e-9);
    }

    // --- line through two acquired nodes ---

    @Test
    public void snapsOntoTheLineThroughTwoAcquiredNodes() {
        N g1 = new N("g1", 0, 0);
        N g2 = new N("g2", 10, 10);
        SnapResult<N> r = snapper(List.of(g1, g2)).snap(30, 32, TOL, false, List.of(g2, g1));
        assertEquals(Kind.LINE, r.kind);
        assertTrue(r.acquired);
        assertEquals(31, r.x, 1e-9);
        assertEquals(31, r.z, 1e-9);
        assertEquals(1, r.guides.size());
    }

    @Test
    public void theAcquiredLineReachesBeyondTheSearchRadius() {
        N g1 = new N("g1", 0, 0);
        N g2 = new N("g2", 10, 10);
        SnapResult<N> r = snapper(List.of(g1, g2)).snap(300, 303, TOL, false, List.of(g1, g2));
        assertEquals(Kind.LINE, r.kind);
        assertEquals(r.x, r.z, 1e-9);
    }

    @Test
    public void theAcquiredLineBeatsExtensionAndNearbyAlignment() {
        N g1 = new N("g1", 0, 0);
        N g2 = new N("g2", 10, 10);
        // a road whose extension also passes near the cursor
        N p = new N("p", 30, 0);
        N e = new N("e", 30, 20);
        link(p, e);
        // and a nearby node the cursor is aligned with
        N side = new N("side", 50, 33);
        SnapResult<N> r = snapper(List.of(g1, g2, p, e, side)).snap(31, 33, TOL, false, List.of(g1, g2));
        assertEquals(Kind.LINE, r.kind);
        assertEquals(32, r.x, 1e-9);
        assertEquals(32, r.z, 1e-9);
    }

    @Test
    public void aNodeStillBeatsTheAcquiredLine() {
        N g1 = new N("g1", 0, 0);
        N g2 = new N("g2", 10, 10);
        N t = new N("t", 40, 41);
        SnapResult<N> r = snapper(List.of(g1, g2, t)).snap(40, 40, TOL, false, List.of(g1, g2));
        assertEquals(Kind.NODE, r.kind);
        assertSame(t, r.target);
    }

    // --- intersections ---

    @Test
    public void snapsOntoTheCrossingOfAnAcquiredLineAndAnAcquiredAxis() {
        N g1 = new N("g1", 0, 0);
        N g2 = new N("g2", 10, 10);
        N g3 = new N("g3", 50, -40);
        // x = z crosses x = 50 at (50, 50)
        SnapResult<N> r = snapper(List.of(g1, g2, g3)).snap(51, 48, TOL, false, List.of(g1, g2, g3));
        assertEquals(Kind.INTERSECTION, r.kind);
        assertEquals(50, r.x, 1e-9);
        assertEquals(50, r.z, 1e-9);
        assertEquals(2, r.guides.size());
    }

    // --- alignment with an acquired node ---

    @Test
    public void alignsWithAnAcquiredNodeFarAway() {
        N a = new N("a", 0, 0);
        SnapResult<N> r = snapper(List.of(a)).snap(2, 300, TOL, false, List.of(a));
        assertEquals(Kind.AXIS, r.kind);
        assertTrue(r.acquired);
        assertSame(a, r.alignX);
        assertEquals(0, r.x, 1e-9);
    }

    @Test
    public void acquiredAlignmentBeatsExtension() {
        // the extension of p-e is x = 30, past e
        N p = new N("p", 30, 0);
        N e = new N("e", 30, 20);
        link(p, e);
        // a far acquired node whose x is 2 m from the cursor
        N b = new N("b", 33, -300);
        SnapResult<N> r = snapper(List.of(p, e, b)).snap(31, 40, TOL, false, List.of(b));
        assertEquals(Kind.AXIS, r.kind);
        assertTrue(r.acquired);
        assertEquals(33, r.x, 1e-9);
    }

    // --- perpendicular from a third acquired node onto a pair line ---

    @Test
    public void snapsOntoTheFootOfThePerpendicularFromTheThirdAcquiredNode() {
        N g1 = new N("g1", 0, 0);
        N g2 = new N("g2", 10, 10);
        N p = new N("p", 60, 0);
        // the foot of p on the line x = z is (30, 30); the cursor is also near that line
        SnapResult<N> r = snapper(List.of(g1, g2, p)).snap(31, 29.5, TOL, false, List.of(g1, g2, p));
        assertEquals(Kind.INTERSECTION, r.kind);
        assertEquals(30, r.x, 1e-9);
        assertEquals(30, r.z, 1e-9);
        boolean perpendicularGuide = false;
        for (NodeSnapper.Guide<N> guide : r.guides) {
            if (guide.from == p && guide.baseFrom == g1 && guide.baseTo == g2) perpendicularGuide = true;
        }
        assertTrue(perpendicularGuide);
    }

    @Test
    public void snapsOntoThePerpendicularLineAwayFromTheFoot() {
        N g1 = new N("g1", 0, 0);
        N g2 = new N("g2", 10, 10);
        N p = new N("p", 30, 0);
        // the perpendicular through p is x + z = 30
        SnapResult<N> r = snapper(List.of(g1, g2, p)).snap(-19, 50, TOL, false, List.of(g1, g2, p));
        assertEquals(Kind.PERPENDICULAR, r.kind);
        assertEquals(30, r.x + r.z, 1e-9);
        assertEquals(-19.5, r.x, 1e-9);
    }

    @Test
    public void aNodeStillBeatsTheFoot() {
        N g1 = new N("g1", 0, 0);
        N g2 = new N("g2", 10, 10);
        N p = new N("p", 30, 0);
        N t = new N("t", 16, 13);
        SnapResult<N> r = snapper(List.of(g1, g2, p, t)).snap(16, 14, TOL, false, List.of(g1, g2, p));
        assertEquals(Kind.NODE, r.kind);
    }

    @Test
    public void noPerpendicularWhenTheThirdNodeIsOnTheLine() {
        N g1 = new N("g1", 0, 0);
        N g2 = new N("g2", 10, 10);
        N p = new N("p", 30, 30);
        // on what would be the perpendicular through p, x + z = 60, away from every other line
        SnapResult<N> r = snapper(List.of(g1, g2, p)).snap(-10, 70, TOL, false, List.of(g1, g2, p));
        assertEquals(Kind.NONE, r.kind);
    }

    // --- exclusion and bypass ---

    @Test
    public void movingNodesAreNotUsedAsAcquiredReferences() {
        N g1 = new N("g1", 0, 0);
        N g2 = new N("g2", 10, 10);
        SnapResult<N> r = snapper(List.of(g1, g2), g2).snap(300, 303, TOL, false, List.of(g1, g2));
        assertEquals(Kind.NONE, r.kind);
    }

    @Test
    public void altBypassesTheAcquiredReferencesToo() {
        N g1 = new N("g1", 0, 0);
        N g2 = new N("g2", 10, 10);
        SnapResult<N> r = snapper(List.of(g1, g2)).snap(30, 32, TOL, true, List.of(g1, g2));
        assertEquals(Kind.NONE, r.kind);
    }

    // --- hover target ---

    @Test
    public void findsTheNodeUnderTheCursorWithoutTheMovingOnes() {
        N a = new N("a", 0, 0);
        N m = new N("m", 1, 0);
        NodeSnapper<N> s = snapper(List.of(a, m), m);
        assertSame(a, s.nodeNear(1, 0, TOL));
        assertNull(s.nodeNear(50, 50, TOL));
    }

    // --- performance ---

    @Test
    public void oneQueryWithThreeAcquiredNodesOn15kNodesTakesUnderOneMillisecond() {
        Random rnd = new Random(7);
        List<N> nodes = new ArrayList<>();
        N prev = null;
        for (int i = 0; i < 15000; i++) {
            N n = new N("n" + i, rnd.nextDouble() * 2048 - 1024, rnd.nextDouble() * 2048 - 1024);
            if (prev != null && i % 50 != 0) link(prev, n);
            nodes.add(n);
            prev = n;
        }
        NodeSnapper<N> s = snapper(nodes);
        List<N> acquired = List.of(nodes.get(10), nodes.get(5000), nodes.get(9000));
        double[] qx = new double[2000], qz = new double[2000];
        for (int i = 0; i < qx.length; i++) {
            qx[i] = rnd.nextDouble() * 2048 - 1024;
            qz[i] = rnd.nextDouble() * 2048 - 1024;
        }
        for (int i = 0; i < qx.length; i++) s.snap(qx[i], qz[i], TOL, false, acquired);
        long start = System.nanoTime();
        for (int i = 0; i < qx.length; i++) s.snap(qx[i], qz[i], TOL, false, acquired);
        double avgMs = (System.nanoTime() - start) / 1e6 / qx.length;
        System.out.printf("NodeSnapper perf with 3 acquired: %.4f ms per query%n", avgMs);
        assertTrue("average query took " + avgMs + " ms", avgMs < 1.0);
    }
}
