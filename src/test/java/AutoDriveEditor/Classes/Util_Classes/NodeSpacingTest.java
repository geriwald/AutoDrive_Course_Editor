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
        assertEquals(13.0, NodeSpacing.adjust(12.0, -1), EPS);
    }

    @Test
    public void wheelDownLowersInWholeMetresAboveFive() {
        assertEquals(11.0, NodeSpacing.adjust(12.0, 1), EPS);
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
        assertEquals(50.0, NodeSpacing.adjust(50.0, -1), EPS);
        assertEquals(1.0, NodeSpacing.clamp(0.2), EPS);
        assertEquals(50.0, NodeSpacing.clamp(80), EPS);
    }

    @Test
    public void severalNotchesApplyStepByStep() {
        assertEquals(6.0, NodeSpacing.adjust(4.0, -3), EPS);
    }

    @Test
    public void zeroRotationChangesNothing() {
        assertEquals(12.0, NodeSpacing.adjust(12.0, 0), EPS);
    }

    @Test
    public void formatShowsOneDecimalAndUnit() {
        assertEquals("4.0 m", NodeSpacing.format(4.0));
        assertEquals("4.5 m", NodeSpacing.format(4.5));
        assertEquals("12.0 m", NodeSpacing.format(12));
    }

    @Test
    public void curveNodeCountMovesByOneAndIsClamped() {
        assertEquals(7, NodeSpacing.adjustCount(6, -1, 50));
        assertEquals(5, NodeSpacing.adjustCount(6, 1, 50));
        assertEquals(1, NodeSpacing.adjustCount(1, 1, 50));
        assertEquals(50, NodeSpacing.adjustCount(50, -1, 50));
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
}
