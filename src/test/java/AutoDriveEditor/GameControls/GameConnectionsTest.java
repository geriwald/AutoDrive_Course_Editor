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

    @Test
    public void setDirectionBackwardReplacesTheLink() {
        g.link(a, b);
        GameConnections.setDirection(g, a, b, GameConnections.BACKWARD);
        assertTrue(a.out.isEmpty());
        assertEquals(List.of(a), b.out);
        assertEquals(List.of(b), a.in);
    }

    @Test
    public void aDeadEndAtTheEndOfASectionIsDeletedToo() {
        Node j = g.node("J"), x = g.node("x"), y = g.node("y"), s1 = g.node("s1"), end = g.node("end");
        g.link(x, j);
        g.link(y, j);
        g.link(j, s1);
        g.link(s1, end);
        assertEquals(GameConnections.AHEAD, GameConnections.junctionDirection(g, j, s1));
        List<Node> section = GameConnections.sectionNodes(g, j, s1, GameConnections.AHEAD);
        assertEquals(List.of(j, s1, end), section);
        assertEquals(List.of(s1, end), GameConnections.sectionNodesToDelete(g, section));
    }

    @Test
    public void noSectionFromANodeThatIsNotAJunction() {
        g.link(a, b);
        assertEquals(GameConnections.NO_JUNCTION, GameConnections.junctionDirection(g, a, b));
    }
}
