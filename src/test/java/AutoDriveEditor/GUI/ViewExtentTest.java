package AutoDriveEditor.GUI;

import org.junit.Test;

import static org.junit.Assert.*;

public class ViewExtentTest {

    private static final int W = 1600, H = 900, MAP = 2048;

    @Test
    public void theFitZoomShowsTheWholeBox() {
        double zoom = ViewExtent.fitZoom(-0.3, 0.1, 0.2, 0.6, W, H, MAP, MAP, 30);
        assertTrue(W / (zoom * MAP) >= 0.5);
        assertTrue(H / (zoom * MAP) >= 0.5);
        assertTrue(zoom <= 30);
    }

    @Test
    public void aBoxFarFromTheMapStillFitsBelowTheOldFillThePanelZoom() {
        // nodes spread over 20 map widths: the zoom must go well under the zoom that fills the panel
        double zoom = ViewExtent.fitZoom(-10, 0, 10, 0.5, W, H, MAP, MAP, 30);
        assertTrue(zoom < (double) W / MAP);
        assertTrue(W / (zoom * MAP) >= 20);
    }

    @Test
    public void theZoomNeverGoesBelowTheFloor() {
        assertEquals(ViewExtent.MIN_ZOOM, ViewExtent.fitZoom(-1e6, 0, 1e6, 1, W, H, MAP, MAP, 30), 0);
    }

    @Test
    public void aTinyBoxKeepsTheCurrentZoom() {
        assertEquals(6.0, ViewExtent.fitZoomOrKeep(0.5, 0.5, 0.5, 0.5, 6.0, W, H, MAP, MAP, 30), 0);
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
    public void zoomingKeepsAnyCentreWhereTheAnchorPutsIt() {
        // a centre far beyond the map is not pulled back
        double rx = -7.5;
        double[] c = ZoomAnchor.centreAfterZoom(rx, 0.5, 4, 6.4, W / 2.0, H / 2.0, W, H, MAP, MAP);
        assertEquals(rx, c[0], 1e-9);
        assertEquals(0.5, c[1], 1e-9);
    }
}
