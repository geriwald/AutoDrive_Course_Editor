package AutoDriveEditor.GUI;

import org.junit.Test;

import static AutoDriveEditor.GUI.NodeScreenSize.*;
import static org.junit.Assert.*;

public class NodeScreenSizeTest {

    private static final double EPS = 1e-9;

    @Test
    public void smallZoomKeepsTheCurrentSize() {
        // (int) (1.6 * 4 * 0.5) = 3, already odd
        assertEquals(3, nodeSize(1.6, 4));
        // (int) (2 * 4 * 0.5) = 4, bumped to the next odd size
        assertEquals(5, nodeSize(2, 4));
    }

    @Test
    public void nodeSizeStopsGrowingAtTheCap() {
        assertEquals(MAX_NODE_SIZE, nodeSize(1.6, 30));
        assertEquals(MAX_NODE_SIZE, nodeSize(2, 100));
        assertTrue(nodeSize(1.6, 15) <= MAX_NODE_SIZE);
    }

    @Test
    public void nodeSizeIsAlwaysOdd() {
        for (double zoom = 1; zoom < 60; zoom += 0.5) {
            assertEquals("zoom " + zoom, 1, nodeSize(1.6, zoom) % 2);
        }
    }

    @Test
    public void nodeSizeNeverShrinksWhenZoomingIn() {
        int previous = 0;
        for (double zoom = 1; zoom < 60; zoom += 0.25) {
            int size = nodeSize(1.6, zoom);
            assertTrue(size >= previous);
            previous = size;
        }
    }

    @Test
    public void arrowBaseFollowsTheZoomThenStops() {
        assertEquals(1.6 * 4, arrowBase(1.6, 4), EPS);
        assertEquals(MAX_ARROW_BASE, arrowBase(1.6, 40), EPS);
    }
}
