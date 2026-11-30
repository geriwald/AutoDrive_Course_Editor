package AutoDriveEditor.GUI;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.*;

public class ViewExtentTest {

    private static final int W = 1600, H = 900, MAP = 2048;

    @After
    public void reset() { ViewExtent.reset(); }

    @Test
    public void byDefaultTheViewStaysOnTheMapImage() {
        assertFalse(ViewExtent.isExtended());
        double half = W * 0.5 / (2 * MAP);
        assertEquals(half, ViewExtent.clampCentreX(-0.3, W, 2, MAP), 1e-9);
        assertEquals(1 - half, ViewExtent.clampCentreX(1.4, W, 2, MAP), 1e-9);
        // the image covers the panel: the smallest zoom is the larger of the two fits
        assertEquals((double) W / MAP, ViewExtent.minZoom(W, H, MAP, MAP), 1e-9);
    }

    @Test
    public void includingAPointBeyondTheEdgeLetsTheViewGoThere() {
        // a node at X = -1669 m on a 2 km map: relative x = (-1669 + 1024) / 2048
        double rx = (-1669 + 1024) / 2048.0;
        ViewExtent.include(rx, 0.5);
        assertTrue(ViewExtent.isExtended());
        double half = W * 0.5 / (4 * MAP);
        assertTrue(ViewExtent.clampCentreX(rx, W, 4, MAP) <= rx + 1e-9);
        assertEquals(1 - half, ViewExtent.clampCentreX(1.4, W, 4, MAP), 1e-9);
    }

    @Test
    public void anExtendedViewCanZoomOutUntilTheWholeExtentFits() {
        ViewExtent.include(-0.5, -0.25);
        double minZoom = ViewExtent.minZoom(W, H, MAP, MAP);
        // the extent (with its margin) is entirely visible at the smallest zoom
        assertTrue(W / (minZoom * MAP) >= 1.5 - 1e-9);
        assertTrue(H / (minZoom * MAP) >= 1.25 - 1e-9);
    }

    @Test
    public void theFitZoomShowsTheWholeBox() {
        double zoom = ViewExtent.fitZoom(-0.3, 0.1, 0.2, 0.6, W, H, MAP, MAP, 30);
        assertTrue(W / (zoom * MAP) >= 0.5);
        assertTrue(H / (zoom * MAP) >= 0.5);
        assertTrue(zoom <= 30);
    }

    @Test
    public void aTinyBoxKeepsTheCurrentZoom() {
        assertEquals(6.0, ViewExtent.fitZoomOrKeep(0.5, 0.5, 0.5, 0.5, 6.0, W, H, MAP, MAP, 30), 0);
    }

    @Test
    public void resetGoesBackToTheMapImage() {
        ViewExtent.include(-0.5, 2);
        ViewExtent.reset();
        assertFalse(ViewExtent.isExtended());
    }

    @Test
    public void worldPositionsMapToTheImageLikeTheNodesAreDrawn() {
        int scale = MapPanel.mapScale;
        try {
            MapPanel.mapScale = 1;
            assertEquals(0, MapPanel.worldToRelative(-1024, MAP), 1e-12);
            assertEquals(1, MapPanel.worldToRelative(1024, MAP), 1e-12);
            assertTrue(MapPanel.worldToRelative(-1669, MAP) < 0);
            MapPanel.mapScale = 2;
            assertEquals(0, MapPanel.worldToRelative(-2048, MAP), 1e-12);
        } finally {
            MapPanel.mapScale = scale;
        }
    }

    @Test
    public void zoomingKeepsTheExtendedCentreReachable() {
        double rx = (-1669 + 1024) / 2048.0;
        ViewExtent.include(rx, 0.5);
        double[] c = ZoomAnchor.centreAfterZoom(rx, 0.5, 4, 6.4, W / 2.0, H / 2.0, W, H, MAP, MAP);
        assertEquals(rx, c[0], 1e-9);
    }
}
