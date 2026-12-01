package AutoDriveEditor.Classes.Util_Classes;

import org.junit.Test;

import static AutoDriveEditor.Classes.Util_Classes.NodeSpacing.Target.*;
import static org.junit.Assert.assertEquals;

public class NodeSpacingTest {

    private static final double EPS = 1e-9;

    @Test
    public void wheelUpRaisesInHalfMetreStepsBelowFive() {
        assertEquals(2.5, NodeSpacing.adjust(2.0, -1), EPS);
        assertEquals(4.5, NodeSpacing.adjust(4.0, -1), EPS);
    }

    @Test
    public void wheelUpFromFiveGoesInWholeMetres() {
        assertEquals(6.0, NodeSpacing.adjust(5.0, -1), EPS);
        assertEquals(9.0, NodeSpacing.adjust(8.0, -1), EPS);
    }

    @Test
    public void wheelDownLowersInWholeMetresAboveFive() {
        assertEquals(8.0, NodeSpacing.adjust(9.0, 1), EPS);
        assertEquals(5.0, NodeSpacing.adjust(6.0, 1), EPS);
    }

    @Test
    public void wheelDownFromFiveGoesInHalfMetres() {
        assertEquals(4.5, NodeSpacing.adjust(5.0, 1), EPS);
        assertEquals(1.5, NodeSpacing.adjust(2.0, 1), EPS);
    }

    @Test
    public void spacingIsClampedToRange() {
        assertEquals(1.0, NodeSpacing.adjust(1.0, 1), EPS);
        assertEquals(12.0, NodeSpacing.adjust(12.0, -1), EPS);
        assertEquals(11.0, NodeSpacing.adjust(10.0, -1), EPS);
        assertEquals(1.0, NodeSpacing.clamp(0.2), EPS);
        assertEquals("12 m at most, AutoDrive's recorder maximum", 12.0, NodeSpacing.clamp(80), EPS);
    }

    @Test
    public void severalNotchesApplyStepByStep() {
        assertEquals(6.0, NodeSpacing.adjust(4.0, -3), EPS);
    }

    @Test
    public void zeroRotationChangesNothing() {
        assertEquals(7.0, NodeSpacing.adjust(7.0, 0), EPS);
    }

    @Test
    public void formatShowsOneDecimalAndUnit() {
        assertEquals("4.0 m", NodeSpacing.format(4.0));
        assertEquals("4.5 m", NodeSpacing.format(4.5));
        assertEquals("12.0 m", NodeSpacing.format(12));
    }

    @Test
    public void modifierWheelDuringALineAdjustsTheLine() {
        assertEquals(LINE, NodeSpacing.decide(true, true, false));
    }

    @Test
    public void modifierWheelDuringACurveAdjustsTheCurve() {
        assertEquals(CURVE, NodeSpacing.decide(true, false, true));
    }

    @Test
    public void wheelWithoutModifierOrOutsideADrawingIsLeftAlone() {
        assertEquals(NONE, NodeSpacing.decide(false, true, true));
        assertEquals(NONE, NodeSpacing.decide(true, false, false));
        assertEquals(NONE, NodeSpacing.decide(false, false, false));
    }

    @Test
    public void theSliderHasHalfMetreStepsFromOneToTwelve() {
        assertEquals(0, NodeSpacing.toSliderIndex(1.0));
        assertEquals(1, NodeSpacing.toSliderIndex(1.5));
        assertEquals(8, NodeSpacing.toSliderIndex(5.0));
        assertEquals(10, NodeSpacing.toSliderIndex(6.0));
        assertEquals(18, NodeSpacing.toSliderIndex(10.0));
        assertEquals(22, NodeSpacing.toSliderIndex(12.0));
        assertEquals(22, NodeSpacing.SLIDER_MAX_INDEX);
        assertEquals(1.0, NodeSpacing.fromSliderIndex(0), EPS);
        assertEquals(4.5, NodeSpacing.fromSliderIndex(7), EPS);
        assertEquals(5.5, NodeSpacing.fromSliderIndex(9), EPS);
        assertEquals(10.0, NodeSpacing.fromSliderIndex(18), EPS);
    }

    @Test
    public void everySliderStepRoundTripsAndOffGridValuesTakeTheNearestStep() {
        for (int i = 0; i <= NodeSpacing.SLIDER_MAX_INDEX; i++) assertEquals(i, NodeSpacing.toSliderIndex(NodeSpacing.fromSliderIndex(i)));
        assertEquals(NodeSpacing.toSliderIndex(7.0), NodeSpacing.toSliderIndex(7.2));
        assertEquals(NodeSpacing.toSliderIndex(12.0), NodeSpacing.toSliderIndex(80));
    }
}
