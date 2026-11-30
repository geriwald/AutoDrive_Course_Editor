package AutoDriveEditor.GUI.RenderThreads;

import org.junit.Test;

import static AutoDriveEditor.GUI.RenderThreads.SelectionHighlight.*;
import static org.junit.Assert.*;

public class SelectionHighlightTest {

    private static final double EPS = 1e-6;

    @Test
    public void aPendingSelectionChangeFlipsWhatIsShown() {
        assertTrue(isShownSelected(true, false));
        assertFalse(isShownSelected(true, true));
        assertTrue(isShownSelected(false, true));
        assertFalse(isShownSelected(false, false));
    }

    @Test
    public void ringStrokeHasAFloorAtSmallZoomAndGrowsWithTheNode() {
        assertEquals(2.5, ringStroke(5), EPS);
        assertEquals(6, ringStroke(30), EPS);
    }

    @Test
    public void ringSitsOutsideTheNode() {
        for (double size : new double[]{5, 11, 30}) {
            double inner = ringRadius(size) - ringStroke(size) / 2 - 1;
            assertTrue("ring must not cover the node at size " + size, inner >= size / 2);
        }
    }

    @Test
    public void ringImageHoldsTheRingAndItsDarkEdge() {
        for (double size : new double[]{5, 11, 30}) {
            double outer = ringRadius(size) + ringStroke(size) / 2 + 1;
            assertTrue(ringImageSize(size) >= 2 * outer);
        }
    }

    @Test
    public void arrowTipClearsTheRingOfASelectedEndNode() {
        for (double size : new double[]{5, 11, 13, 27}) {
            double ringOuter = ringRadius(size) + ringStroke(size) / 2 + 1;
            assertTrue(arrowTipRadius(size, true) >= ringOuter);
            assertEquals(size / 2, arrowTipRadius(size, false), EPS);
        }
    }
}
