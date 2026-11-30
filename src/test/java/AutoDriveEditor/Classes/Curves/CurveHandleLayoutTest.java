package AutoDriveEditor.Classes.Curves;

import org.junit.Test;

import java.awt.geom.Point2D;

import static org.junit.Assert.*;

public class CurveHandleLayoutTest {

    private static final double EPS = 1e-9;

    private static void assertPoint(double x, double z, Point2D p) {
        assertEquals("x", x, p.getX(), EPS);
        assertEquals("z", z, p.getY(), EPS);
    }

    @Test
    public void quadraticHandleSitsAtChordMidpointOffsetPerpendicular() {
        Point2D[] h = CurveHandleLayout.defaultHandles(0, 0, 30, 0, 1, +1);
        assertEquals(1, h.length);
        // offset = 0.2 * 30 = 6 along the left normal (0, 1)
        assertPoint(15, 6, h[0]);
    }

    @Test
    public void cubicHandlesSitAtOneThirdAndTwoThirdsOnAStraightChord() {
        Point2D[] h = CurveHandleLayout.defaultHandles(0, 0, 30, 0, 2, +1);
        assertEquals(2, h.length);
        assertPoint(10, 6, h[0]);
        assertPoint(20, 6, h[1]);
    }

    @Test
    public void negativeSideMirrorsTheHandles() {
        Point2D[] h = CurveHandleLayout.defaultHandles(0, 0, 30, 0, 2, -1);
        assertPoint(10, -6, h[0]);
        assertPoint(20, -6, h[1]);
    }

    @Test
    public void cubicHandlesOnADiagonalChord() {
        // chord (30, 40), length 50, left normal (-0.8, 0.6), offset 10
        Point2D[] h = CurveHandleLayout.defaultHandles(0, 0, 30, 40, 2, +1);
        assertPoint(10 - 8, 40.0 / 3 + 6, h[0]);
        assertPoint(20 - 8, 80.0 / 3 + 6, h[1]);
    }

    @Test
    public void higherOrderCurvesSpreadHandlesEvenly() {
        Point2D[] h = CurveHandleLayout.defaultHandles(0, 0, 40, 0, 3, +1);
        assertPoint(10, 8, h[0]);
        assertPoint(20, 8, h[1]);
        assertPoint(30, 8, h[2]);
    }

    @Test
    public void shortChordKeepsAMinimumOffset() {
        Point2D[] h = CurveHandleLayout.defaultHandles(0, 0, 5, 0, 1, +1);
        assertPoint(2.5, CurveHandleLayout.MIN_OFFSET, h[0]);
    }

    @Test
    public void zeroLengthChordStillGivesDistinctHandlesAwayFromTheAnchor() {
        Point2D[] h = CurveHandleLayout.defaultHandles(5, 5, 5, 5, 2, +1);
        assertEquals(2, h.length);
        assertNotEquals(h[0], h[1]);
        for (Point2D p : h) {
            assertFalse(Double.isNaN(p.getX()) || Double.isNaN(p.getY()));
            assertTrue("handle must not sit on the anchor", p.distance(5, 5) >= CurveHandleLayout.MIN_OFFSET - EPS);
        }
    }

    @Test
    public void sideFollowsTheMousePosition() {
        assertEquals(+1, CurveHandleLayout.sideOf(0, 0, 30, 0, new Point2D.Double(15, 3)));
        assertEquals(-1, CurveHandleLayout.sideOf(0, 0, 30, 0, new Point2D.Double(15, -3)));
    }

    @Test
    public void sideDefaultsToPositiveWhenUnknownOrOnTheChord() {
        assertEquals(+1, CurveHandleLayout.sideOf(0, 0, 30, 0, null));
        assertEquals(+1, CurveHandleLayout.sideOf(0, 0, 30, 0, new Point2D.Double(30, 0)));
        assertEquals(+1, CurveHandleLayout.sideOf(5, 5, 5, 5, new Point2D.Double(8, 9)));
    }
}
