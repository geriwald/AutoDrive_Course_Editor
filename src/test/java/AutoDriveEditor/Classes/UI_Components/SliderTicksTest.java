package AutoDriveEditor.Classes.UI_Components;

import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.*;
import java.util.Dictionary;

import static org.junit.Assert.*;

public class SliderTicksTest {

    @BeforeClass
    public static void headless() {
        System.setProperty("java.awt.headless", "true");
    }

    private static JLabel label(Dictionary<Integer, JComponent> table, int value) {
        return (JLabel) table.get(value);
    }

    @Test
    public void applyPaintsTicksAndLabels() {
        JSlider s = new JSlider(0, 50, 20);
        SliderTicks.apply(s, 10, 5);
        assertTrue(s.getPaintTicks());
        assertTrue(s.getPaintLabels());
        assertEquals(10, s.getMajorTickSpacing());
        assertEquals(5, s.getMinorTickSpacing());
    }

    @Test
    public void automaticLabelsSitOnMajorTicks() {
        JSlider s = new JSlider(1, 10, 3);
        SliderTicks.apply(s, 3, 1);
        Dictionary<Integer, JComponent> t = s.getLabelTable();
        assertEquals(4, t.size());
        for (int v : new int[]{1, 4, 7, 10}) assertEquals(String.valueOf(v), label(t, v).getText());
    }

    @Test
    public void labelsFollowRangeChanges() {
        JSlider s = new JSlider(1, 20, 5);
        SliderTicks.apply(s, 5, 1);
        assertNull(s.getLabelTable().get(26));
        s.setMaximum(31);
        assertNotNull(s.getLabelTable().get(26));
        s.setMaximum(10);
        assertNull(s.getLabelTable().get(11));
        assertEquals(2, s.getLabelTable().size());
    }

    @Test
    public void explicitLabelsAreKeptAsIs() {
        JSlider s = new JSlider(0, 100, 50);
        SliderTicks.apply(s, 50, 10, SliderTicks.labelsAt("%", 0, 50, 100));
        assertEquals(3, s.getLabelTable().size());
        assertEquals("50%", label(s.getLabelTable(), 50).getText());
        s.setValue(10);
        assertEquals(3, s.getLabelTable().size());
    }

    @Test
    public void majorLabelsCarrySuffix() {
        assertEquals("20 px", label(SliderTicks.majorLabels(10, 30, 10, " px"), 20).getText());
    }

    @Test
    public void noMinorSpacingIsAllowed() {
        JSlider s = new JSlider(0, 255, 255);
        SliderTicks.apply(s, 51, 0);
        assertEquals(0, s.getMinorTickSpacing());
    }

    @Test(expected = IllegalArgumentException.class)
    public void zeroMajorIsRejected() {
        SliderTicks.apply(new JSlider(), 0, 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeMinorIsRejected() {
        SliderTicks.apply(new JSlider(), 10, -1);
    }
}
