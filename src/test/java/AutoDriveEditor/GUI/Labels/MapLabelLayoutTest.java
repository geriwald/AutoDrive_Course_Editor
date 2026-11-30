package AutoDriveEditor.GUI.Labels;

import org.junit.Test;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.GUI.Labels.MapLabelLayout.*;
import static org.junit.Assert.*;

public class MapLabelLayoutTest {

    private static final double EPS = 1e-9;

    @Test
    public void chipSizeAddsTightPaddingAroundText() {
        assertEquals(48, chipWidth(40), EPS);
        assertEquals(15, chipHeight(10, 3), EPS);
    }

    @Test
    public void chipWidthMakesRoomForALeadingIcon() {
        assertEquals(chipWidth(40) + 14 + ICON_GAP, chipWidth(40, 14), EPS);
        assertEquals(chipWidth(40), chipWidth(40, 0), EPS);
    }

    @Test
    public void iconSitsAtTheStartOfTheChipVerticallyCentred() {
        Rectangle2D chip = new Rectangle2D.Double(100, 50, 80, 20);
        Rectangle2D icon = chipIconBounds(chip, 14);
        assertEquals(100 + CHIP_PAD_X, icon.getX(), EPS);
        assertEquals(53, icon.getY(), EPS);
        assertEquals(14, icon.getWidth(), EPS);
        assertEquals(14, icon.getHeight(), EPS);
    }

    @Test
    public void pinTipLandsOnTheTopEdgeOfTheNode() {
        java.awt.geom.Point2D c = markerPinCentre(100, 200, 25, 6);
        assertEquals(100, c.getX(), EPS);
        assertEquals(194, c.getY() + 25 * PIN_TIP_RATIO, EPS);
        assertTrue("the pin is drawn above its node", c.getY() < 200);
    }

    @Test
    public void markerLabelSitsRightOfPinAndIsVerticallyCentred() {
        Rectangle2D r = markerLabelBounds(100, 50, 60, 20, false);
        assertEquals(100 + PIN_GAP, r.getX(), EPS);
        assertEquals(40, r.getY(), EPS);
        assertEquals(60, r.getWidth(), EPS);
        assertEquals(20, r.getHeight(), EPS);
    }

    @Test
    public void markerLabelOnTheLeftEndsBeforeThePin() {
        Rectangle2D r = markerLabelBounds(100, 50, 60, 20, true);
        assertEquals(100 - PIN_GAP, r.getMaxX(), EPS);
        assertEquals(40, r.getY(), EPS);
    }

    @Test
    public void placeMarkerLabelUsesRightSideWhenFree() {
        List<Rectangle2D> placed = new ArrayList<>();
        Rectangle2D r = placeMarkerLabel(100, 50, 60, 20, placed);
        assertEquals(100 + PIN_GAP, r.getX(), EPS);
        assertEquals(1, placed.size());
        assertSame(r, placed.get(0));
    }

    @Test
    public void placeMarkerLabelFlipsLeftWhenRightOverlapsAnEarlierLabel() {
        List<Rectangle2D> placed = new ArrayList<>();
        placed.add(new Rectangle2D.Double(120, 45, 50, 20));
        Rectangle2D r = placeMarkerLabel(100, 50, 60, 20, placed);
        assertEquals(100 - PIN_GAP, r.getMaxX(), EPS);
        assertEquals(2, placed.size());
    }

    @Test
    public void placeMarkerLabelKeepsRightWhenBothSidesOverlap() {
        List<Rectangle2D> placed = new ArrayList<>();
        placed.add(new Rectangle2D.Double(0, 40, 300, 20));
        Rectangle2D r = placeMarkerLabel(100, 50, 60, 20, placed);
        assertEquals(100 + PIN_GAP, r.getX(), EPS);
    }

    @Test
    public void centredLabelIsCentredOnThePoint() {
        Rectangle2D r = centredLabelBounds(100, 50, 40, 20);
        assertEquals(80, r.getX(), EPS);
        assertEquals(40, r.getY(), EPS);
    }

    @Test
    public void hoverBoxSitsRightOfTheNode() {
        Rectangle2D r = hoverBoxBounds(100, 50, 6, 80, 40, 1000, 1000);
        assertEquals(100 + 6 + HOVER_GAP, r.getX(), EPS);
        assertEquals(50 - 20, r.getY(), EPS);
    }

    @Test
    public void hoverBoxStaysInsideThePanel() {
        Rectangle2D r = hoverBoxBounds(980, 990, 6, 80, 40, 1000, 1000);
        assertEquals(1000, r.getMaxX(), EPS);
        assertEquals(1000, r.getMaxY(), EPS);
        Rectangle2D top = hoverBoxBounds(0, 0, 6, 80, 40, 1000, 1000);
        assertEquals(0, top.getY(), EPS);
    }

    @Test
    public void splitSeparatesTrailingNumberFromItsHeader() {
        assertArrayEquals(new String[]{"Node ID", "10454"}, splitLabelValue("Node ID 10454"));
        assertArrayEquals(new String[]{"Park Destination", "3"}, splitLabelValue("Park Destination 3"));
    }

    @Test
    public void splitSeparatesColonLabels() {
        assertArrayEquals(new String[]{"X:", "12.5"}, splitLabelValue("X: 12.5"));
        assertArrayEquals(new String[]{"Vehicle ID :", "42"}, splitLabelValue("Vehicle ID : 42"));
        assertArrayEquals(new String[]{"Flag:", "0 (Regular)"}, splitLabelValue("Flag: 0 (Regular)"));
    }

    @Test
    public void splitLeavesPlainTextWhole() {
        assertArrayEquals(new String[]{"Hidden Connections"}, splitLabelValue("Hidden Connections"));
        assertArrayEquals(new String[]{"3 Overlapping Nodes"}, splitLabelValue("3 Overlapping Nodes"));
        assertArrayEquals(new String[]{"  10453"}, splitLabelValue("  10453"));
    }

    @Test
    public void hoverBoxKeepsItsUsualPlaceWhenNothingIsInTheWay() {
        List<Rectangle2D> labels = new ArrayList<>();
        labels.add(new Rectangle2D.Double(500, 500, 40, 16));
        assertEquals(hoverBoxBounds(100, 50, 6, 80, 40, 1000, 1000),
                hoverBoxBounds(100, 50, 6, 80, 40, 1000, 1000, labels));
    }

    @Test
    public void hoverBoxMovesLeftWhenALabelSitsOnItsRight() {
        List<Rectangle2D> labels = new ArrayList<>();
        labels.add(new Rectangle2D.Double(115, 40, 60, 16));
        Rectangle2D r = hoverBoxBounds(100, 50, 6, 80, 40, 1000, 1000, labels);
        assertEquals(100 - 6 - HOVER_GAP, r.getMaxX(), EPS);
        assertFalse(r.intersects(labels.get(0)));
    }

    @Test
    public void hoverBoxGoesBelowWhenBothSidesAreTaken() {
        List<Rectangle2D> labels = new ArrayList<>();
        labels.add(new Rectangle2D.Double(110, 25, 100, 30));
        labels.add(new Rectangle2D.Double(-10, 25, 100, 30));
        Rectangle2D r = hoverBoxBounds(100, 50, 6, 80, 40, 1000, 1000, labels);
        assertEquals(50 + 6 + HOVER_GAP, r.getY(), EPS);
        for (Rectangle2D l : labels) assertFalse(r.intersects(l));
    }

    @Test
    public void hoverBoxTakesTheLeastCoveredPlaceWhenAllAreTaken() {
        List<Rectangle2D> labels = new ArrayList<>();
        labels.add(new Rectangle2D.Double(0, 0, 1000, 1000));
        labels.add(new Rectangle2D.Double(110, 30, 100, 40));
        Rectangle2D r = hoverBoxBounds(100, 50, 6, 80, 40, 1000, 1000, labels);
        assertTrue("not on the right, where two labels overlap it", r.getMaxX() <= 100);
    }

    @Test
    public void theDefaultGroupIsNotShown() {
        assertEquals("", groupSuffix("All"));
        assertEquals("", groupSuffix(null));
        assertEquals("", groupSuffix(""));
        assertEquals("  Ferme", groupSuffix("Ferme"));
    }
}
