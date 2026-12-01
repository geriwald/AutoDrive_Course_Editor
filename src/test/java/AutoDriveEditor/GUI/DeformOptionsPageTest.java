package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeformPathButton;
import AutoDriveEditor.GUI.ToolPanel.DeformOptionsPage;
import AutoDriveEditor.GUI.ToolPanel.OptionCard;
import AutoDriveEditor.GUI.ToolPanel.OptionRow;
import AutoDriveEditor.GUI.ToolPanel.SpeedRow;
import AutoDriveEditor.RoadNetwork.*;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** The Deform tool's page: Falloff, Radius, Resample, and Speed during a drag (spec 2026-12-01-path-deform-tool, 4.2). */
public class DeformOptionsPageTest {

    private double radius;
    private Falloff falloff;
    private boolean resample;

    @Before
    public void save() {
        SharedToolbar.get();
        radius = ToolSettings.getDeformRadius();
        falloff = ToolSettings.getDeformFalloff();
        resample = ToolSettings.isDeformResample();
    }

    @After
    public void restore() {
        DeformPathButton.cancelDrag();
        ToolSettings.setDeformRadius(radius);
        ToolSettings.setDeformFalloff(falloff);
        ToolSettings.setDeformResample(resample);
    }

    private static List<OptionRow> rows(Container c) {
        List<OptionRow> rows = new ArrayList<>();
        for (Component k : c.getComponents()) {
            if (k instanceof OptionRow) rows.add((OptionRow) k);
            else if (k instanceof Container) rows.addAll(rows((Container) k));
        }
        return rows;
    }

    private static OptionRow row(DeformOptionsPage page, String key) {
        for (OptionRow r : rows(page)) if (r.getLabelKey().equals(key)) return r;
        throw new AssertionError("no row " + key);
    }

    @Test
    public void thePageHasFalloffRadiusResampleAndSpeedInThatOrder() {
        DeformOptionsPage page = new DeformOptionsPage();
        List<String> keys = new ArrayList<>();
        for (OptionRow r : rows(page)) keys.add(r.getLabelKey());
        assertEquals(java.util.Arrays.asList("toolpanel_deform_falloff_label", "toolpanel_deform_radius_label",
                "toolpanel_deform_resample_label", "toolpanel_speed_label"), keys);
        assertEquals(3, row(page, "toolpanel_deform_falloff_label").getCards().size());
        assertFalse("Speed shows only during a drag", ((SpeedRow) page.getClientProperty("speedRow")).isVisible());
    }

    @Test
    public void aCardPicksTheFalloffAndTheToggleTheResample() {
        DeformOptionsPage page = new DeformOptionsPage();
        List<OptionCard> cards = row(page, "toolpanel_deform_falloff_label").getCards();
        cards.get(2).doClick(0);
        assertEquals(Falloff.SHARP, ToolSettings.getDeformFalloff());
        ToolSettings.setDeformFalloff(Falloff.LINEAR);
        assertTrue("the page follows the setting", cards.get(1).isSelected());
        OptionCard toggle = row(page, "toolpanel_deform_resample_label").getCards().get(0);
        ToolSettings.setDeformResample(true);
        assertTrue(toggle.isSelected());
        toggle.doClick(0);
        assertFalse(ToolSettings.isDeformResample());
    }

    @Test
    public void theSliderIsLogarithmicAndFollowsTheRadius() {
        DeformOptionsPage page = new DeformOptionsPage();
        JSlider slider = (JSlider) page.getClientProperty("radiusSlider");
        JLabel value = (JLabel) page.getClientProperty("radiusValue");
        slider.setValue(slider.getMinimum());
        assertEquals(PathDeform.MIN_RADIUS, ToolSettings.getDeformRadius(), 1e-9);
        slider.setValue(slider.getMaximum());
        assertEquals(PathDeform.MAX_RADIUS, ToolSettings.getDeformRadius(), 1e-9);
        slider.setValue((slider.getMinimum() + slider.getMaximum()) / 2);
        assertEquals("the middle of 2 to 200 m on a log scale", 20, ToolSettings.getDeformRadius(), 1e-6);
        ToolSettings.setDeformRadius(25);
        assertEquals("25 m", value.getText());
        assertEquals(25, ToolSettings.getDeformRadius(), 1e-9);
    }
}
