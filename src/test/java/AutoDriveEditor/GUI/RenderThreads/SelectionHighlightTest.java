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
    public void ringStrokeShrinksWithASmallNodeAndGrowsWithALargeOne() {
        assertEquals(1.5, ringStroke(5), EPS);
        assertEquals(6, ringStroke(30), EPS);
    }

    @Test
    public void ringSitsOutsideTheNodeOnceTheNodeIsBigEnough() {
        // the coloured stroke from 7 px; its dark edge from the full size, below it may outline the rim
        for (double size : new double[]{7, 11, 13, 30}) {
            double inner = ringRadius(size) - ringStroke(size) / 2;
            assertTrue("ring must not cover the node at size " + size, inner >= size / 2 - EPS);
        }
        for (double size : new double[]{13, 30}) {
            assertTrue(ringRadius(size) - ringStroke(size) / 2 - edgeWidth(size) >= size / 2 - EPS);
        }
    }

    @Test
    public void onATinyNodeTheRingLeavesItsCoreVisible() {
        for (double size : new double[]{3, 5}) {
            double inner = ringRadius(size) - ringStroke(size) / 2 - edgeWidth(size);
            assertTrue("core hidden at size " + size + ": " + inner, inner >= size / 6);
        }
    }

    @Test
    public void ringImageHoldsTheRingAndItsDarkEdge() {
        for (double size : new double[]{3, 5, 11, 30}) {
            assertTrue(ringImageSize(size) >= 2 * ringOuterRadius(size, ringStroke(size)));
        }
    }

    @Test
    public void arrowTipClearsTheRingOfASelectedEndNode() {
        for (double size : new double[]{3, 5, 11, 13, 27}) {
            assertTrue(arrowTipRadius(size, true) >= ringOuterRadius(size, ringStroke(size)) - EPS);
            assertEquals(size / 2, arrowTipRadius(size, false), EPS);
        }
    }

    // on a dense curve at a far zoom, the rings of selected nodes must not merge into a thick band
    @Test
    public void atSmallNodeSizesTheRingStaysWithin1Point6TimesTheNode() {
        for (double size : new double[]{3, 5, 7}) {
            double outer = 2 * ringOuterRadius(size, ringStroke(size));
            assertTrue("size " + size + ": ring " + outer, outer / size <= 1.6 + EPS);
        }
    }

    @Test
    public void atTheDefaultFullNodeSizeTheRingLooksAsBefore() {
        // 13 px: the largest node at the default Node size setting; values from before the change
        assertEquals(2.6, ringStroke(13), EPS);
        assertEquals(1, edgeWidth(13), EPS);
        assertEquals(6.5 + 1.5 + 1.3, ringRadius(13), EPS);
        assertEquals(26, ringImageSize(13));
        // larger nodes (bigger Node size setting) keep it too
        assertEquals(5.4, ringStroke(27), EPS);
        assertEquals(13.5 + 1.5 + 2.7, ringRadius(27), EPS);
    }

    @Test
    public void theRingNeverGrowsWhenTheNodeShrinks() {
        double last = 0;
        for (int size = 3; size <= 41; size += 2) {
            double outer = ringOuterRadius(size, ringStroke(size));
            assertTrue("size " + size, outer >= last - EPS);
            last = outer;
        }
    }

    @Test
    public void everyRingIsAtLeastOnePixelThick() {
        for (double size : new double[]{1, 3, 5}) {
            assertTrue(ringStroke(size) >= 1);
            assertTrue(scaledStroke(size, 2) >= 1);
        }
    }

    @Test
    public void theNodeToolTypeRingKeepsItsLookAtFullSizeAndShrinksOnSmallNodes() {
        // before: radius (int) half + 3, 2 px stroke, no dark edge
        assertEquals(2, scaledStroke(13, 2), EPS);
        assertEquals(9, ringRadius(13, scaledStroke(13, 2)), EPS);
        for (double size : new double[]{3, 5, 7}) {
            double stroke = scaledStroke(size, 2);
            double outer = ringRadius(size, stroke) + stroke / 2;
            assertTrue("size " + size, 2 * outer / size <= 1.6 + EPS);
        }
    }
}
