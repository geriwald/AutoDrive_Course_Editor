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
    public void selectedLinkKeepsAThickCoreInItsOwnColour() {
        assertEquals(3, linkCoreWidth(5), EPS);
        assertEquals(4.4, linkCoreWidth(11), EPS);
        assertTrue("the core grows with the node", linkCoreWidth(13) > linkCoreWidth(9));
    }

    @Test
    public void selectionOutlineIsThinOnEachSide() {
        assertEquals(1, linkOutlineWidth(5), EPS);
        assertEquals(1.1, linkOutlineWidth(11), EPS);
        for (double size : new double[]{5, 11, 13, 27}) {
            assertTrue("core readable at size " + size, linkCoreWidth(size) >= 2 * linkOutlineWidth(size));
        }
    }

    @Test
    public void outlineWrapsTheCoreAndTheDarkEdgeWrapsTheOutline() {
        assertEquals(linkCoreWidth(11) + 2 * linkOutlineWidth(11), linkOutlineStroke(11), EPS);
        assertEquals(linkOutlineStroke(11) + 2, linkEdgeStroke(11), EPS);
    }

    @Test
    public void arrowTipClearsTheRingOfASelectedEndNode() {
        for (double size : new double[]{5, 11, 13, 27}) {
            double ringOuter = ringRadius(size) + ringStroke(size) / 2 + 1;
            assertTrue(arrowTipRadius(size, true) >= ringOuter);
            assertEquals(size / 2, arrowTipRadius(size, false), EPS);
        }
    }

    @Test
    public void highlightedArrowIsWiderThanTheLinkCasing() {
        for (double size : new double[]{5, 11, 13, 27}) {
            assertTrue(highlightedArrowHalfWidth(size) > linkEdgeStroke(size) / 2);
        }
    }
}
