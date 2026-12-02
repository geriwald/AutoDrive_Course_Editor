package AutoDriveEditor.GUI;

import org.junit.Test;

import static org.junit.Assert.*;

public class ZoomAnchorTest {

    private static final int W = 1600, H = 900, MAP = 2048;

    /** Image pixel under a screen point, as MapPanel.screenPosToWorldPos() computes it before map scaling. */
    private static double imageX(double centre, double zoom, double screenX) {
        return centre * MAP - (W / zoom) / 2 + screenX / zoom;
    }

    private static double imageY(double centre, double zoom, double screenY) {
        return centre * MAP - (H / zoom) / 2 + screenY / zoom;
    }

    private static void assertAnchored(double cx, double cy, double z0, double z1, int mx, int my) {
        double[] c = ZoomAnchor.centreAfterZoom(cx, cy, z0, z1, mx, my, W, H, MAP, MAP);
        double dx = (imageX(c[0], z1, mx) - imageX(cx, z0, mx)) * z1;
        double dy = (imageY(c[1], z1, my) - imageY(cy, z0, my)) * z1;
        String at = "zoom " + z0 + " -> " + z1 + " at " + mx + "," + my;
        assertEquals(at, 0, dx, 0.5);
        assertEquals(at, 0, dy, 0.5);
    }

    @Test
    public void thePointUnderTheCursorStaysPutWhenZoomingIn() {
        for (int mx : new int[]{0, 211, 800, 1599})
            for (int my : new int[]{0, 450, 899})
                assertAnchored(0.5, 0.5, 4, 6.4, mx, my);
    }

    @Test
    public void thePointUnderTheCursorStaysPutWhenZoomingOut() {
        assertAnchored(0.4, 0.6, 30, 18.75, 1200, 100);
        assertAnchored(0.31, 0.72, 2.56, 1.6, 37, 880);
    }

    @Test
    public void staysAnchoredAcrossAWholeRangeOfZoomSteps() {
        double cx = 0.47, cy = 0.53, z = 0.8;
        while (z < 30) {
            double next = Math.min(z * 1.6, 30);
            assertAnchored(cx, cy, z, next, 1000, 300);
            double[] c = ZoomAnchor.centreAfterZoom(cx, cy, z, next, 1000, 300, W, H, MAP, MAP);
            cx = c[0];
            cy = c[1];
            z = next;
        }
    }

    @Test
    public void anUnchangedZoomLeavesTheViewAlone() {
        // at the max or min zoom the wheel does not change the zoom, so nothing may move
        double[] c = ZoomAnchor.centreAfterZoom(0.42, 0.58, 30, 30, 1500, 20, W, H, MAP, MAP);
        assertEquals(0.42, c[0], 1e-12);
        assertEquals(0.58, c[1], 1e-12);
    }

    @Test
    public void theViewGoesNoFurtherThanAThirdOfThePanelPastAnEdge() {
        // zooming out with the cursor at the left edge of a view at the map's left edge
        double z1 = 1.0;
        double[] c = ZoomAnchor.centreAfterZoom(0.25, 0.5, 1.6, z1, 0, 450, W, H, MAP, MAP);
        double half = W * 0.5 / (z1 * MAP), third = W / 3.0 / (z1 * MAP);
        assertTrue(c[0] >= half - third - 1e-12);
        assertTrue(c[0] <= 1 - half + third + 1e-12);
    }

    @Test
    public void zoomingAtTheMapEdgeShownPastTheSideDoesNotSnapBack() {
        // the map's left edge sits a third of the panel in from the left, the furthest allowed;
        // the cursor on that edge keeps it there, zooming in or out
        double z0 = 4;
        double cx = (W / 2.0 - W / 3.0) / (z0 * MAP);
        int edge = (int) Math.round(W / 3.0);
        assertAnchored(cx, 0.5, z0, 6.4, edge, 450);
        assertAnchored(cx, 0.5, z0, 2.5, edge, 450);
        // the same at the bottom edge
        double cy = 1 - (H / 2.0 - H / 3.0) / (z0 * MAP);
        int bottom = (int) Math.round(H * 2 / 3.0);
        assertAnchored(0.5, cy, z0, 6.4, 800, bottom);
    }
}
