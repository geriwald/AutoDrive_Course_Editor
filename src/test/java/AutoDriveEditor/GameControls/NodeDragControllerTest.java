package AutoDriveEditor.GameControls;

import org.junit.Before;
import org.junit.Test;

import static AutoDriveEditor.GameControls.GameMouseButton.*;
import static org.junit.Assert.*;

/** A right drag on a node moves it; nothing else is a gesture any more (spec 6.2). */
public class NodeDragControllerTest {

    private FakeGraph graph;
    private NodeDragController<FakeGraph.Node> controller;
    private FakeGraph.Node a;

    @Before
    public void setUp() {
        graph = new FakeGraph();
        controller = new NodeDragController<>(graph);
        a = graph.add(0, 0);
    }

    @Test
    public void aRightDragOnANodeMovesIt() {
        assertTrue(controller.mousePressed(RIGHT, a));
        assertTrue(controller.mouseDragged(false, 5, 7));
        assertTrue(controller.mouseReleased(RIGHT));
        assertEquals(5, a.x, 1e-9);
        assertEquals(7, a.z, 1e-9);
        assertEquals(1, graph.finishedMoves);
    }

    @Test
    public void shiftKeepsTheHeight() {
        controller.mousePressed(RIGHT, a);
        controller.mouseDragged(true, 5, 7);
        assertTrue(graph.lastKeepHeight);
    }

    @Test
    public void theLeftAndTheMiddleButtonsMoveNothing() {
        assertFalse(controller.mousePressed(LEFT, a));
        assertFalse(controller.mousePressed(MIDDLE, a));
        assertFalse(controller.mouseDragged(false, 5, 7));
        assertEquals(0, a.x, 1e-9);
    }

    @Test
    public void aRightClickWithoutDragIsNotAMove() {
        controller.mousePressed(RIGHT, a);
        assertFalse(controller.mouseReleased(RIGHT));
        assertEquals(0, graph.finishedMoves);
    }

    @Test
    public void offTheNodesNothingIsCaptured() {
        assertFalse(controller.mousePressed(RIGHT, null));
    }
}
