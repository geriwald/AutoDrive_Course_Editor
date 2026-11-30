package AutoDriveEditor.GameControls;

import AutoDriveEditor.GameControls.FakeGraph.Node;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/** AutoDrive's toggleConnectionBetween() and setConnectionBetween() rules. */
public class GameConnectionsTest {

    private final FakeGraph g = new FakeGraph();
    private final Node a = g.node("A");
    private final Node b = g.node("B");

    @Test
    public void toggleRegular() {
        GameConnections.toggle(g, a, b, false, false);
        assertEquals(List.of(b), a.out);
        assertEquals(List.of(a), b.in);
        assertTrue(a.in.isEmpty() && b.out.isEmpty());
    }

    @Test
    public void toggleDual() {
        GameConnections.toggle(g, a, b, false, true);
        assertEquals(List.of(b), a.out);
        assertEquals(List.of(b), a.in);
        assertEquals(List.of(a), b.out);
        assertEquals(List.of(a), b.in);
    }

    @Test
    public void toggleReverseOnlyAddsTheOutgoingLink() {
        GameConnections.toggle(g, a, b, true, true);
        assertEquals(List.of(b), a.out);
        assertTrue(b.in.isEmpty() && b.out.isEmpty() && a.in.isEmpty());
    }

    @Test
    public void toggleOnADualConnectionLeavesTheWayBack() {
        g.dual(a, b);
        GameConnections.toggle(g, a, b, false, true);
        assertTrue(a.out.isEmpty());
        assertTrue(b.in.isEmpty());
        assertEquals("B -> A stays, as in game", List.of(a), b.out);
    }

}
