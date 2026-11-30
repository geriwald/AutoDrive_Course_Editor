package AutoDriveEditor.Classes.Curves;

import org.junit.Test;

import static org.junit.Assert.*;

public class CurveHandleDisplayTest {

    // handle size

    @Test
    public void handlesNeverGetSmallerThanTheMinimum() {
        assertEquals(CurveHandleDisplay.MIN_HANDLE_SIZE, CurveHandleDisplay.handleSize(1));
        assertEquals(CurveHandleDisplay.MIN_HANDLE_SIZE, CurveHandleDisplay.handleSize(5));
    }

    @Test
    public void handlesNeverGetLargerThanTheMaximum() {
        assertEquals(CurveHandleDisplay.MAX_HANDLE_SIZE, CurveHandleDisplay.handleSize(40));
        assertEquals(CurveHandleDisplay.MAX_HANDLE_SIZE, CurveHandleDisplay.handleSize(500));
    }

    @Test
    public void handlesAreLargerThanNodesInBetween() {
        int size = CurveHandleDisplay.handleSize(15);
        assertTrue(size > 15);
        assertTrue(size >= CurveHandleDisplay.MIN_HANDLE_SIZE && size <= CurveHandleDisplay.MAX_HANDLE_SIZE);
    }

    @Test
    public void handleSizeIsOddSoTheIconCentresOnThePoint() {
        for (int node = 1; node < 60; node++) {
            assertEquals("node size " + node, 1, CurveHandleDisplay.handleSize(node) % 2);
        }
    }
}
