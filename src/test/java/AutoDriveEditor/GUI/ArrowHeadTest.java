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
    public void linksLongEnoughKeepTheirFullArrow() {
        assertEquals(9.5, arrowLength(compute(0, 0, 30, 0, 5.5, 9.5, false)), EPS);
        // a dual link shares the free space between its two arrows: 40 - 11 - 2 = 27, so 13.5 each
        assertEquals(9.5, arrowLength(compute(0, 0, 40, 0, 2, 9.5, true)), EPS);
    }

    @Test
    public void linksShorterThanThreeArrowsGetNoArrow() {
        // far out, links are a few pixels long: arrows would only be specks
        assertTrue(arrowVisible(28.5, 9.5));
        assertFalse(arrowVisible(28.4, 9.5));
        assertNull(compute(0, 0, 20, 0, 5.5, 9.5, false));
        assertNull(compute(0, 0, 10, 0, 1.5, 4.2, true));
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
    public void centredArrowsVanishOnLinksShorterThanThreeArrows() {
        assertNotNull(centred(0, 0, 36, 0, 5.5, 12, false));
        assertNull(centred(0, 0, 35, 0, 5.5, 12, false));
        assertNull(centred(0, 0, 0, 0, 5.5, 12, false));
    }
}
