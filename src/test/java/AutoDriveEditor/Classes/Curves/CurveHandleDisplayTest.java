package AutoDriveEditor.Classes.Curves;

import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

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

    // control polygon

    @Test
    public void bezierPolygonRunsFromStartThroughEachHandleInOrderToEnd() {
        Point2D s = new Point2D.Double(0, 0);
        Point2D a = new Point2D.Double(10, 5);
        Point2D b = new Point2D.Double(20, 5);
        Point2D e = new Point2D.Double(30, 0);
        List<Point2D> polygon = CurveHandleDisplay.bezierPolygon(s, Arrays.asList(a, b), e);
        assertEquals(Arrays.asList(s, a, b, e), polygon);
    }

    @Test
    public void bezierPolygonWithoutHandlesIsTheChord() {
        Point2D s = new Point2D.Double(0, 0);
        Point2D e = new Point2D.Double(30, 0);
        assertEquals(Arrays.asList(s, e), CurveHandleDisplay.bezierPolygon(s, Collections.emptyList(), e));
    }

    @Test
    public void arcPolygonJoinsStartAndEndThroughTheCentre() {
        Point2D c = new Point2D.Double(0, 0);
        Point2D s = new Point2D.Double(-8, 0);
        Point2D e = new Point2D.Double(8, 0);
        assertEquals(Arrays.asList(s, c, e), CurveHandleDisplay.arcPolygon(c, s, e));
    }
}
