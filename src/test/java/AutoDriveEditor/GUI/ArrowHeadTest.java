package AutoDriveEditor.GUI;

import org.junit.Test;

import static AutoDriveEditor.GUI.ArrowHead.*;
import static org.junit.Assert.*;

public class ArrowHeadTest {

    private static final double EPS = 1e-6;

    private static double dist(double x1, double y1, double x2, double y2) { return Math.hypot(x2 - x1, y2 - y1); }

    @Test
    public void tipSitsJustOutsideTheEndNode() {
        for (double r : new double[]{1.5, 5.5, 6.5, 13.5}) {
            double[] a = compute(0, 0, 200, 0, r, 9.5, false);
            assertNotNull(a);
            assertEquals(r + TIP_GAP, dist(a[0], a[1], 200, 0), EPS);
            assertTrue("tip on the start side", a[0] < 200);
        }
    }

    @Test
    public void wingsHaveTheArrowLengthAndPointBackTowardsTheStart() {
        double[] a = compute(0, 0, 200, 0, 5.5, 9.5, false);
        assertEquals(9.5, dist(a[0], a[1], a[2], a[3]), EPS);
        assertEquals(9.5, dist(a[0], a[1], a[4], a[5]), EPS);
        assertTrue(a[2] < a[0] && a[4] < a[0]);
        assertEquals(-a[3], a[5], EPS);
        assertEquals(9.5 * Math.sin(Math.toRadians(20)), Math.abs(a[3]), EPS);
    }

    @Test
    public void shortLinksGetShorterArrows() {
        // 30 px apart, radius 5.5: 30 - 11 - 2 = 17 px free
        assertEquals(9.5, arrowLength(compute(0, 0, 30, 0, 5.5, 9.5, false)), EPS);
        // 20 px apart: 20 - 11 - 2 = 7 px free
        assertEquals(7, arrowLength(compute(0, 0, 20, 0, 5.5, 9.5, false)), EPS);
        // dual links share the free space between two arrows
        assertEquals(3.5, arrowLength(compute(0, 0, 20, 0, 5.5, 9.5, true)), EPS);
    }

    @Test
    public void noArrowWhenThereIsNoRoom() {
        assertNull(compute(0, 0, 13, 0, 5.5, 9.5, false));
        assertNull(compute(0, 0, 0, 0, 5.5, 9.5, false));
    }

    private static double arrowLength(double[] a) { return dist(a[0], a[1], a[2], a[3]); }

    private static double halfWidth(double[] a) { return dist(a[2], a[3], a[4], a[5]) / 2; }

    @Test
    public void aWideArrowReachesTheRequestedHalfWidthWithTheSameTip() {
        double[] normal = compute(0, 0, 200, 0, 5.5, 9.5, false);
        double[] wide = compute(0, 0, 200, 0, 5.5, 9.5, false, 6.4);
        assertEquals(normal[0], wide[0], EPS);
        assertEquals(normal[1], wide[1], EPS);
        assertEquals(6.4, halfWidth(wide), 1e-3);
    }

    @Test
    public void aWideArrowIsUnchangedWhenAlreadyWideEnough() {
        assertArrayEquals(compute(0, 0, 200, 0, 5.5, 9.5, false), compute(0, 0, 200, 0, 5.5, 9.5, false, 1), EPS);
    }
}
