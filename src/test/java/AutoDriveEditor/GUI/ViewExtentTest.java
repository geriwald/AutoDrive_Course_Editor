package AutoDriveEditor.GUI;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.*;

public class ViewExtentTest {

    private static final int W = 1600, H = 900, MAP = 2048;

    @After
    public void reset() { ViewExtent.reset(); }

    // how far past a map edge the view goes, in screen pixels: negative when the edge is off screen
    private static double overscrollLeft(double centre, int panel, double zoom) {
        return -(centre * MAP - panel / zoom / 2) * zoom;
    }

    private static double overscrollRight(double centre, int panel, double zoom) {
        return (centre * MAP + panel / zoom / 2 - MAP) * zoom;
    }

    @Test
    public void byDefaultTheSmallestZoomStillFillsThePanelWithTheMap() {
        assertFalse(ViewExtent.isExtended());
        assertEquals((double) W / MAP, ViewExtent.minZoom(W, H, MAP, MAP), 1e-9);
    }

    @Test
    public void theViewGoesPastTheLeftAndRightEdgesByAThirdOfThePanelWidthAndNoFurther() {
        for (double zoom : new double[]{(double) W / MAP, 2, 6.4, 30}) {
            assertEquals("left at zoom " + zoom, W / 3.0, overscrollLeft(ViewExtent.clampCentreX(-5, W, zoom, MAP), W, zoom), 1e-6);
            assertEquals("right at zoom " + zoom, W / 3.0, overscrollRight(ViewExtent.clampCentreX(5, W, zoom, MAP), W, zoom), 1e-6);
        }
    }

    @Test
    public void theViewGoesPastTheTopAndBottomEdgesByAThirdOfThePanelHeightAndNoFurther() {
        for (double zoom : new double[]{(double) W / MAP, 2, 6.4, 30}) {
            assertEquals("top at zoom " + zoom, H / 3.0, overscrollLeft(ViewExtent.clampCentreY(-5, H, zoom, MAP), H, zoom), 1e-6);
            assertEquals("bottom at zoom " + zoom, H / 3.0, overscrollRight(ViewExtent.clampCentreY(5, H, zoom, MAP), H, zoom), 1e-6);
        }
    }

    @Test
    public void aViewWithinTheOverscrollIsLeftAlone() {
        double zoom = 2;
        // the map's left edge a quarter of the panel in from the left side
        double centre = (W / 2.0 - W / 4.0) / (zoom * MAP);
        assertEquals(centre, ViewExtent.clampCentreX(centre, W, zoom, MAP), 1e-12);
        // the map's top edge at a fifth of the panel height
        double centreY = (H / 2.0 - H / 5.0) / (zoom * MAP);
        assertEquals(centreY, ViewExtent.clampCentreY(centreY, H, zoom, MAP), 1e-12);
    }

    @Test
    public void aMapNarrowerThanAThirdOfThePanelStaysCentred() {
        // only reachable once the view is extended, but the rule holds at any zoom
        double zoom = W / 4.0 / MAP;
        assertEquals(0.5, ViewExtent.clampCentreX(0.1, W, zoom, MAP), 1e-12);
        assertEquals(0.5, ViewExtent.clampCentreX(0.9, W, zoom, MAP), 1e-12);
    }

    @Test
    public void theSavedViewRuleIsTheSameAsThePanelRule() {
        assertEquals(ViewExtent.clampCentreX(-5, W, 3, MAP), ViewExtent.clampToMap(-5, W, 3, MAP), 0);
        assertEquals(ViewExtent.clampCentreY(5, H, 3, MAP), ViewExtent.clampToMap(5, H, 3, MAP), 0);
    }

    @Test
    public void includingAPointBeyondTheEdgeLetsTheViewGoThere() {
        // a node at X = -1669 m on a 2 km map: relative x = (-1669 + 1024) / 2048
        double rx = (-1669 + 1024) / 2048.0;
        ViewExtent.include(rx, 0.5);
        assertTrue(ViewExtent.isExtended());
        assertTrue(ViewExtent.clampCentreX(rx, W, 4, MAP) <= rx + 1e-9);
        // the other side keeps the third-of-the-panel overscroll
        assertEquals(W / 3.0, overscrollRight(ViewExtent.clampCentreX(1.4, W, 4, MAP), W, 4), 1e-6);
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
