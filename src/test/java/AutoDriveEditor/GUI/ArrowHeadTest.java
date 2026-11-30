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

    private static double[] baseCentre(double[] a) { return new double[]{(a[2] + a[4]) / 2, (a[3] + a[5]) / 2}; }

    @Test
    public void centredArrowSitsOnTheMiddleOfTheLink() {
        double[] a = centred(0, 0, 200, 0, 5.5, 12, false);
        double[] base = baseCentre(a);
        assertEquals(100, (a[0] + base[0]) / 2, EPS);
        assertEquals(0, (a[1] + base[1]) / 2, EPS);
        assertTrue("tip points to the end node", a[0] > base[0]);
    }

    @Test
    public void pairedArrowsMeetBaseToBaseAtTheMiddle() {
        double[] there = centred(0, 0, 200, 0, 5.5, 12, true);
        double[] back = centred(200, 0, 0, 0, 5.5, 12, true);
        assertArrayEquals(new double[]{100, 0}, baseCentre(there), EPS);
        assertArrayEquals(new double[]{100, 0}, baseCentre(back), EPS);
        assertTrue(there[0] > 100);
        assertTrue(back[0] < 100);
    }

    @Test
    public void centredArrowsAreWiderThanClassicOnes() {
        double[] centred = centred(0, 0, 200, 0, 5.5, 12, false);
        double[] classic = compute(0, 0, 200, 0, 5.5, 12, false);
        assertEquals(12, dist(centred[0], centred[1], centred[2], centred[3]), EPS);
        assertTrue(Math.abs(centred[3] - centred[5]) > Math.abs(classic[3] - classic[5]));
    }

    @Test
    public void centredArrowShrinksOnShortLinksAndVanishesWithoutRoom() {
        double[] a = centred(0, 0, 25, 0, 5.5, 12, false);
        assertNotNull(a);
        double depth = Math.abs(a[0] - baseCentre(a)[0]);
        assertTrue(depth <= 25 - 2 * (5.5 + TIP_GAP) + EPS);
        assertNull(centred(0, 0, 13, 0, 5.5, 12, false));
        assertNull(centred(0, 0, 0, 0, 5.5, 12, false));
    }
}
