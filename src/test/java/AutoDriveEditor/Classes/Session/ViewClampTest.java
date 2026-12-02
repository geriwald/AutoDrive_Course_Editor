package AutoDriveEditor.Classes.Session;

import org.junit.Test;

import static org.junit.Assert.*;

public class ViewClampTest {

    private static final double EPS = 1e-9;
    // 1000x800 panel on a 2048x2048 map: the smallest zoom that fills the panel is 1000/2048.
    private static final int PW = 1000, PH = 800, IW = 2048, IH = 2048;
    private static final double MAX_ZOOM = 30;

    @Test
    public void validViewIsKeptAsIs() {
        FileView v = ViewClamp.clamp(new FileView(4, 0.3, 0.6), PW, PH, IW, IH, MAX_ZOOM);
        assertNotNull(v);
        assertEquals(4, v.zoom, EPS);
        assertEquals(0.3, v.centreX, EPS);
        assertEquals(0.6, v.centreY, EPS);
    }

    @Test
    public void zoomAboveTheMaximumIsClampedDown() {
        FileView v = ViewClamp.clamp(new FileView(500, 0.5, 0.5), PW, PH, IW, IH, MAX_ZOOM);
        assertEquals(MAX_ZOOM, v.zoom, EPS);
    }

    @Test
    public void zoomBelowTheFitLevelIsClampedUp() {
        FileView v = ViewClamp.clamp(new FileView(0.01, 0.5, 0.5), PW, PH, IW, IH, MAX_ZOOM);
        assertEquals((double) PW / IW, v.zoom, EPS);
    }

    @Test
    public void centreFarOutsideTheMapIsPulledBackToAThirdOfThePanelPastTheEdge() {
        FileView v = ViewClamp.clamp(new FileView(2, -3, 7), PW, PH, IW, IH, MAX_ZOOM);
        double halfW = PW * 0.5 / (2 * IW), thirdW = PW / 3.0 / (2 * IW);
        double halfH = PH * 0.5 / (2 * IH), thirdH = PH / 3.0 / (2 * IH);
        assertEquals(halfW - thirdW, v.centreX, EPS);
        assertEquals(1 - halfH + thirdH, v.centreY, EPS);
    }

    @Test
    public void atFitZoomTheViewStillGoesAThirdOfThePanelPastTheEdge() {
        // at fit zoom the whole width is visible; the map may still slide a third of the panel aside
        FileView v = ViewClamp.clamp(new FileView((double) PW / IW, 0.1, 0.5), PW, PH, IW, IH, MAX_ZOOM);
        assertEquals(0.5 - 1 / 3.0, v.centreX, EPS);
    }

    @Test
    public void brokenValuesFallBackToDefault() {
        assertNull(ViewClamp.clamp(null, PW, PH, IW, IH, MAX_ZOOM));
        assertNull(ViewClamp.clamp(new FileView(Double.NaN, 0.5, 0.5), PW, PH, IW, IH, MAX_ZOOM));
        assertNull(ViewClamp.clamp(new FileView(0, 0.5, 0.5), PW, PH, IW, IH, MAX_ZOOM));
        assertNull(ViewClamp.clamp(new FileView(-2, 0.5, 0.5), PW, PH, IW, IH, MAX_ZOOM));
        assertNull(ViewClamp.clamp(new FileView(2, Double.POSITIVE_INFINITY, 0.5), PW, PH, IW, IH, MAX_ZOOM));
        assertNull(ViewClamp.clamp(new FileView(2, 0.5, Double.NaN), PW, PH, IW, IH, MAX_ZOOM));
    }

    @Test
    public void unknownImageSizeFallsBackToDefault() {
        assertNull(ViewClamp.clamp(new FileView(2, 0.5, 0.5), PW, PH, 0, 0, MAX_ZOOM));
    }

    @Test
    public void panelNotLaidOutYetStillClampsZoomAndCentreToTheMap() {
        FileView v = ViewClamp.clamp(new FileView(100, 1.5, -0.2), 0, 0, IW, IH, MAX_ZOOM);
        assertNotNull(v);
        assertEquals(MAX_ZOOM, v.zoom, EPS);
        assertEquals(1, v.centreX, EPS);
        assertEquals(0, v.centreY, EPS);
    }
}
