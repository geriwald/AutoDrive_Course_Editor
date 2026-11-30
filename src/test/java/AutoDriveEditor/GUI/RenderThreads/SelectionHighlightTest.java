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
    public void onlyLinksBetweenTwoSelectedNodesAreHighlighted() {
        assertTrue(isHighlightedLink(true, true));
        assertFalse(isHighlightedLink(true, false));
        assertFalse(isHighlightedLink(false, true));
        assertFalse(isHighlightedLink(false, false));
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
    public void linkCasingIsWiderThanItsColouredCore() {
        assertEquals(5, casingOuterWidth(5), EPS);
        assertEquals(3, casingInnerWidth(5), EPS);
        assertEquals(13.5, casingOuterWidth(30), EPS);
        assertEquals(9, casingInnerWidth(30), EPS);
        assertTrue(casingOuterWidth(11) > casingInnerWidth(11));
    }
}
