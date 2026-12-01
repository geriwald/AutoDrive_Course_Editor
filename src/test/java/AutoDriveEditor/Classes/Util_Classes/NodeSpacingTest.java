package AutoDriveEditor.Classes.Util_Classes;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class NodeSpacingTest {

    private static final double EPS = 1e-9;

    @Test
    public void spacingIsClampedToRange() {
        assertEquals(1.0, NodeSpacing.clamp(0.2), EPS);
        assertEquals("12 m at most, AutoDrive's recorder maximum", 12.0, NodeSpacing.clamp(80), EPS);
    }

    @Test
    public void formatShowsOneDecimalAndUnit() {
        assertEquals("4.0 m", NodeSpacing.format(4.0));
        assertEquals("4.5 m", NodeSpacing.format(4.5));
        assertEquals("12.0 m", NodeSpacing.format(12));
    }

    @Test
    public void theSliderHasHalfMetreStepsUnderFiveThenWholeMetresToTwelve() {
        assertEquals(0, NodeSpacing.toSliderIndex(1.0));
        assertEquals(1, NodeSpacing.toSliderIndex(1.5));
        assertEquals(8, NodeSpacing.toSliderIndex(5.0));
        assertEquals(9, NodeSpacing.toSliderIndex(6.0));
        assertEquals(13, NodeSpacing.toSliderIndex(10.0));
        assertEquals(15, NodeSpacing.toSliderIndex(12.0));
        assertEquals(15, NodeSpacing.SLIDER_MAX_INDEX);
        assertEquals(1.0, NodeSpacing.fromSliderIndex(0), EPS);
        assertEquals(4.5, NodeSpacing.fromSliderIndex(7), EPS);
        assertEquals(5.0, NodeSpacing.fromSliderIndex(8), EPS);
        assertEquals(6.0, NodeSpacing.fromSliderIndex(9), EPS);
        assertEquals(12.0, NodeSpacing.fromSliderIndex(15), EPS);
    }

    @Test
    public void everySliderStepRoundTripsAndOffGridValuesTakeTheNearestStep() {
        for (int i = 0; i <= NodeSpacing.SLIDER_MAX_INDEX; i++) assertEquals(i, NodeSpacing.toSliderIndex(NodeSpacing.fromSliderIndex(i)));
        assertEquals(NodeSpacing.toSliderIndex(7.0), NodeSpacing.toSliderIndex(7.2));
        assertEquals(NodeSpacing.toSliderIndex(6.0), NodeSpacing.toSliderIndex(5.6));
        assertEquals(NodeSpacing.toSliderIndex(5.0), NodeSpacing.toSliderIndex(5.4));
        assertEquals(NodeSpacing.toSliderIndex(2.5), NodeSpacing.toSliderIndex(2.6));
        assertEquals(NodeSpacing.toSliderIndex(12.0), NodeSpacing.toSliderIndex(80));
    }
}
