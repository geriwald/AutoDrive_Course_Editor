package AutoDriveEditor.Classes.Session;

import AutoDriveEditor.GUI.ViewExtent;
import org.junit.Test;

import static org.junit.Assert.*;

public class ViewClampTest {

    private static final double EPS = 1e-9;
    // 1000x800 panel on a 2048x2048 map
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
    public void zoomBelowTheFloorIsClampedUp() {
        FileView v = ViewClamp.clamp(new FileView(0.0001, 0.5, 0.5), PW, PH, IW, IH, MAX_ZOOM);
        assertEquals(ViewExtent.MIN_ZOOM, v.zoom, EPS);
    }

    @Test
    public void zoomBelowTheOldFitLevelIsKept() {
        FileView v = ViewClamp.clamp(new FileView(0.1, 0.5, 0.5), PW, PH, IW, IH, MAX_ZOOM);
        assertEquals(0.1, v.zoom, EPS);
    }

    @Test
    public void aCentreFarOutsideTheMapIsKept() {
        FileView v = ViewClamp.clamp(new FileView(2, -3, 7), PW, PH, IW, IH, MAX_ZOOM);
        assertEquals(-3, v.centreX, EPS);
        assertEquals(7, v.centreY, EPS);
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
    public void panelNotLaidOutYetStillClampsTheZoomOnly() {
        FileView v = ViewClamp.clamp(new FileView(100, 1.5, -0.2), 0, 0, IW, IH, MAX_ZOOM);
        assertNotNull(v);
        assertEquals(MAX_ZOOM, v.zoom, EPS);
        assertEquals(1.5, v.centreX, EPS);
        assertEquals(-0.2, v.centreY, EPS);
    }
}
