package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.ToolPanel.SpacingSlider;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;

/** The Tool panel's node spacing slider and the Ctrl + wheel gesture drive one value. */
public class SpacingSliderTest {

    private double saved;

    @Before
    public void save() {
        SharedToolbar.get();
        saved = EditorXML.linearLineNodeDistance;
    }

    @After
    public void restore() { ToolSettings.setSpacing(saved); }

    @Test
    public void theSliderShowsTheSpacingAndFollowsTheWheel() {
        ToolSettings.setSpacing(8);
        SpacingSlider slider = new SpacingSlider();
        assertEquals("8.0 m", slider.getValueText());
        ToolSettings.setSpacing(3.5);
        assertEquals("3.5 m", slider.getValueText());
        assertEquals(5, slider.getSlider().getValue());
    }

    @Test
    public void theHintIsTheShortcutConventionWithACtrlCapAndTheWheel() {
        javax.swing.JComponent hint = new SpacingSlider().getHint();
        java.util.List<java.awt.Component> parts = java.util.Arrays.asList(hint.getComponents());
        assertTrue(parts.get(0) instanceof javax.swing.JLabel);
        assertEquals("Shortcut:", ((javax.swing.JLabel) parts.get(0)).getText());
        AutoDriveEditor.GUI.Help.GestureGlyph glyph = (AutoDriveEditor.GUI.Help.GestureGlyph) parts.get(1);
        assertEquals(java.util.Collections.singletonList("Ctrl"), glyph.getRow().keys);
        assertEquals(AutoDriveEditor.GUI.Help.GestureRow.Mouse.WHEEL, glyph.getRow().mouse);
        assertEquals(2, parts.size());
    }

    @Test
    public void movingTheSliderSetsTheSpacing() {
        SpacingSlider slider = new SpacingSlider();
        slider.getSlider().setValue(10);
        assertEquals(6.0, EditorXML.linearLineNodeDistance, 1e-9);
        assertEquals("6.0 m", slider.getValueText());
    }

    @Test
    public void theSliderShowsATickAtEveryWholeMetre() {
        javax.swing.JSlider s = new SpacingSlider().getSlider();
        assertTrue(s.getPaintTicks());
        assertEquals("no tick between whole metres", 0, s.getMinorTickSpacing());
        int ticks = 0;
        for (int i = s.getMinimum(); i <= s.getMaximum(); i += s.getMajorTickSpacing()) {
            double metres = AutoDriveEditor.Classes.Util_Classes.NodeSpacing.fromSliderIndex(i);
            assertEquals("tick at " + metres, Math.rint(metres), metres, 1e-9);
            ticks++;
        }
        assertEquals("1 to 12 m", 12, ticks);
        assertFalse("half metres stay reachable", s.getSnapToTicks());
    }

    @Test
    public void theLinkToolShowsTheSpacingInTheToolPanel() {
        for (String id : new String[]{"LinkButton"}) {
            assertNotNull(id, SharedToolbar.byId(id).createToolOptions());
        }
    }
}
