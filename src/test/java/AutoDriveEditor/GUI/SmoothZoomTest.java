package AutoDriveEditor.GUI;

import org.junit.Test;

import static org.junit.Assert.*;

/** One animation, retargeted by every wheel step, ends at the last target (spec 2.7). */
public class SmoothZoomTest {

    @Test
    public void aStepAnimatesFromTheCurrentZoomToItsTarget() {
        SmoothZoom z = new SmoothZoom();
        z.zoomTo(1.0, 1.6, 0);
        double mid = z.valueAt(SmoothZoom.DURATION_MS / 2);
        assertTrue("the zoom moves, it does not jump", mid > 1.0 && mid < 1.6);
        assertTrue(z.isRunning());
        assertEquals(1.6, z.valueAt(SmoothZoom.DURATION_MS), 1e-9);
        assertFalse(z.isRunning());
    }

    @Test
    public void aBurstOfWheelStepsEndsAtTheLastTarget() {
        SmoothZoom z = new SmoothZoom();
        double current = 1.0;
        long now = 0;
        for (int step = 0; step < 5; step++) {
            // each step goes 1.6 times further than the previous target, not than the zoom on screen
            double target = z.targetOr(current) * 1.6;
            z.zoomTo(current, target, now);
            now += 10;
            current = z.valueAt(now);
        }
        double last = Math.pow(1.6, 5);
        assertEquals(last, z.targetOr(current), 1e-9);
        for (long t = now; t < now + SmoothZoom.DURATION_MS; t += 16) assertTrue("never past the target", z.valueAt(t) <= last + 1e-9);
        double end = z.valueAt(now + SmoothZoom.DURATION_MS);
        assertEquals("no wheel step is lost", last, end, 1e-9);
        assertFalse(z.isRunning());
    }

    @Test
    public void withoutAnAnimationTheTargetIsTheCurrentZoom() {
        assertEquals(2.5, new SmoothZoom().targetOr(2.5), 0);
    }

    @Test
    public void theSmoothZoomIsAlwaysOnAndNoLongerASetting() throws Exception {
        AutoDriveEditor.Locale.LocaleManager.setLocale();
        new AutoDriveEditor.Managers.ShortcutManager();
        AutoDriveEditor.Managers.ShortcutManager.addAllDefaultShortcuts();
        org.w3c.dom.Element root = AutoDriveEditor.XMLConfig.EditorXML.buildConfigDocument().getDocumentElement();
        assertEquals(0, root.getElementsByTagName("InterpolateZoom").getLength());
    }
}
