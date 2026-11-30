package AutoDriveEditor.Classes.Snapping;

import AutoDriveEditor.Classes.Snapping.NodeSnapper.Kind;
import AutoDriveEditor.Classes.Snapping.NodeSnapper.SnapResult;
import AutoDriveEditor.Classes.Snapping.NodeSnapperTest.N;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

/** Nearby geometry before plain X/Z alignment, which is short range, tight and optional. */
public class NodeSnapperNearbyGeometryTest {

    private static final double TOL = 8.0;

    private static NodeSnapper<N> snapper(Collection<N> nodes, N... excluded) {
        return new NodeSnapper<>(nodes, NodeSnapperTest.GEOMETRY, new HashSet<>(Arrays.asList(excluded)));
    }

    private static void link(N a, N b) {
        a.links.add(b);
        b.links.add(a);
    }

    // --- plain X/Z alignment: 30 m, half the tolerance, can be turned off ---

    @Test
    public void plainAlignmentIgnoresNodesBeyond30m() {
        N a = new N("a", 100, 0);
        SnapResult<N> r = snapper(List.of(a)).snap(101, 40, TOL, false);
        assertEquals(Kind.NONE, r.kind);
    }

    @Test
    public void plainAlignmentUsesHalfTheTolerance() {
        N a = new N("a", 100, 0);
        assertEquals(Kind.NONE, snapper(List.of(a)).snap(105, 20, TOL, false).kind);
        assertEquals(Kind.AXIS, snapper(List.of(a)).snap(103.5, 20, TOL, false).kind);
    }

    @Test
    public void plainAlignmentCanBeTurnedOff() {
        N a = new N("a", 100, 0);
        NodeSnapper<N> s = snapper(List.of(a)).setNearbyAxisAlignment(false);
        assertEquals(Kind.NONE, s.snap(101, 20, TOL, false).kind);
        assertEquals(Kind.NONE, s.snapAxisOnly(101, 20, TOL, false, true, true).kind);
    }

    @Test
    public void turningPlainAlignmentOffKeepsAcquiredAlignment() {
        N a = new N("a", 100, 0);
        NodeSnapper<N> s = snapper(List.of(a)).setNearbyAxisAlignment(false);
        assertEquals(Kind.AXIS, s.snap(101, 200, TOL, false, List.of(a)).kind);
    }

    // --- extensions: endpoint within 30 m, nearest endpoint first ---

    @Test
    public void extensionsComeFromEndpointsWithin30m() {
        N p = new N("p", 0, 0);
        N e = new N("e", 10, 0);
        link(p, e);
        assertEquals(Kind.EXTENSION, snapper(List.of(p, e)).snap(35, 1, TOL, false).kind);
        assertNotEquals(Kind.EXTENSION, snapper(List.of(p, e)).snap(45, 1, TOL, false).kind);
    }

    @Test
    public void theExtensionFromTheNearestEndpointWins() {
        // two roads ending near the cursor: e1 is near, e2 is far, but the cursor is
        // closer to e2's extension line
        N p1 = new N("p1", -27, 3);
        N e1 = new N("e1", -12, 3);
        link(p1, e1);
        N p2 = new N("p2", 0, -40);
        N e2 = new N("e2", 0, -25);
        link(p2, e2);
        SnapResult<N> r = snapper(List.of(p1, e1, p2, e2)).snap(1, 0, TOL, false);
        assertEquals(Kind.EXTENSION, r.kind);
        assertSame(e1, r.lineTo);
        assertEquals(3, r.z, 1e-9);
    }

    // --- the line through the moved node's neighbours ---

    @Test
    public void keepsTheMovedNodeOnTheLineThroughItsNeighbours() {
        N a = new N("a", 0, 0);
        N m = new N("m", 10, 6);
        N b = new N("b", 20, 0);
        link(a, m);
        link(m, b);
        NodeSnapper<N> s = snapper(List.of(a, m, b), m).setMovingNode(m);
        SnapResult<N> r = s.snap(10, 3, TOL, false);
        assertEquals(Kind.NEIGHBOURS, r.kind);
        assertEquals(10, r.x, 1e-9);
        assertEquals(0, r.z, 1e-9);
    }

    @Test
    public void noNeighbourLineWithoutTwoNeighbours() {
        N a = new N("a", 0, 0);
        N m = new N("m", 10, 6);
        link(a, m);
        NodeSnapper<N> s = snapper(List.of(a, m), m).setMovingNode(m);
        assertNotEquals(Kind.NEIGHBOURS, s.snap(10, 1, TOL, false).kind);
    }

    @Test
    public void neighbourLinesAndExtensionsRankByTheDistanceOfTheirNodes() {
        // the neighbours of m are far (40 m), the endpoint e is near
        N a = new N("a", -40, 0);
        N m = new N("m", 0, 10);
        N b = new N("b", 40, 0);
        link(a, m);
        link(m, b);
        N p = new N("p", 3, -20);
        N e = new N("e", 3, -10);
        link(p, e);
        NodeSnapper<N> s = snapper(List.of(a, m, b, p, e), m).setMovingNode(m);
        SnapResult<N> r = s.snap(1, 1, TOL, false);
        assertEquals(Kind.EXTENSION, r.kind);
        assertEquals(3, r.x, 1e-9);
    }

    @Test
    public void nearbyGeometryBeatsPlainAlignment() {
        N a = new N("a", 0, 0);
        N m = new N("m", 10, 6);
        N b = new N("b", 20, 0);
        link(a, m);
        link(m, b);
        N side = new N("side", 12, 20);
        NodeSnapper<N> s = snapper(List.of(a, m, b, side), m).setMovingNode(m);
        assertEquals(Kind.NEIGHBOURS, s.snap(11, 2, TOL, false).kind);
    }

    @Test
    public void acquiredReferencesBeatTheNeighbourLine() {
        N a = new N("a", 0, 0);
        N m = new N("m", 10, 6);
        N b = new N("b", 20, 0);
        link(a, m);
        link(m, b);
        N g = new N("g", 13, 80);
        NodeSnapper<N> s = snapper(List.of(a, m, b, g), m).setMovingNode(m);
        SnapResult<N> r = s.snap(11, 2, TOL, false, List.of(g));
        assertEquals(Kind.AXIS, r.kind);
        assertTrue(r.acquired);
        assertEquals(13, r.x, 1e-9);
    }
}
