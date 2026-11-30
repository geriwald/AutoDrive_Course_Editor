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
        assertEquals(MAX_NODE_SIZE, nodeSize(DEFAULT_NODE_SIZE_SETTING, 100));
        assertEquals(maxNodeSize(1.6), nodeSize(1.6, 30));
        assertTrue(nodeSize(1.6, 15) <= maxNodeSize(1.6));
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
        assertEquals(MAX_ARROW_BASE, arrowBase(DEFAULT_NODE_SIZE_SETTING, 40), EPS);
        assertEquals(maxArrowBase(1.6), arrowBase(1.6, 40), EPS);
    }

    @Test
    public void theDefaultSettingKeepsTodaysCaps() {
        assertEquals(13, maxNodeSize(DEFAULT_NODE_SIZE_SETTING));
        assertEquals(17, maxArrowBase(DEFAULT_NODE_SIZE_SETTING), EPS);
    }

    @Test
    public void aLargerSettingRaisesTheCaps() {
        assertEquals(27, maxNodeSize(4));
        assertEquals(34, maxArrowBase(4), EPS);
        assertEquals(11, maxNodeSize(1.6));
        assertEquals(13.6, maxArrowBase(1.6), EPS);
    }

    @Test
    public void sizePlusAndMinusStillChangeTheSizeAtStrongZoom() {
        assertTrue(nodeSize(2.4, 100) > nodeSize(2, 100));
        assertTrue(nodeSize(1.6, 100) < nodeSize(2, 100));
        assertTrue(arrowBase(2.4, 100) > arrowBase(2, 100));
    }

    @Test
    public void capsAreOddAndAtLeastOnePixel() {
        for (double s = 0.1; s < 6; s += 0.1) {
            assertEquals(1, maxNodeSize(s) % 2);
            assertTrue(maxNodeSize(s) >= 1);
        }
    }
}
