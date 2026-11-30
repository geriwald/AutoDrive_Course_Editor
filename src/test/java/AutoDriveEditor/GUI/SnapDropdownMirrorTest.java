package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;

import static org.junit.Assert.*;

/** Each snap dropdown repeats its button's on/off switch as its first item, in step both ways. */
public class SnapDropdownMirrorTest {

    private static final String[][] SNAPS = {
            {"GridSnapSelectButton", "Enabled"}, {"RotationSnapButton", "Enabled"}, {"NodeSnapButton", "Enabled"}};

    @Before
    public void setUp() {
        SharedToolbar.get();
    }

    private static BaseButton bar(String id) {
        for (BaseButton b : ActionBar.barButtons()) if (b.getButtonID().equals(id)) return b;
        throw new AssertionError("no " + id);
    }

    @Test
    public void theDropdownSwitchDrivesTheButton() {
        for (String[] snap : SNAPS) {
            BaseButton b = bar(snap[0]);
            JCheckBox mirror = b.getToggleMirror();
            assertNotNull(snap[0], mirror);
            assertEquals(snap[1], mirror.getText());
            for (int i = 0; i < 2; i++) {
                mirror.doClick();
                boolean on = mirror.isSelected();
                assertEquals(snap[0], on, b.modelState());
                assertEquals(snap[0], on, b.getButton().isSelected());
                assertTrue(snap[0] + ": " + b.getToolTip(), b.getToolTip().contains("turn " + (on ? "off" : "on")));
            }
        }
    }

    @Test
    public void theDropdownTitlesNameTheSnap() {
        java.util.ResourceBundle en = java.util.ResourceBundle.getBundle("locale.AutoDriveEditor", new java.util.Locale("en", "US"));
        assertEquals("Grid snap", en.getString("actionbar_options_grid_snap_popup_title"));
        assertEquals("Rotation snap", en.getString("actionbar_options_rotation_popup_title"));
        assertEquals("Nodes snap", en.getString("actionbar_options_node_snap_popup_title"));
    }

    @Test
    public void theButtonDrivesTheDropdownSwitch() {
        for (String[] snap : SNAPS) {
            BaseButton b = bar(snap[0]);
            boolean was = b.modelState();
            for (boolean on : new boolean[]{!was, was}) {
                // a click, a shortcut, the settings or a config load: all end in the model and the button
                b.setModelState(on);
                b.refreshState();
                assertEquals(snap[0], on, b.getToggleMirror().isSelected());
            }
        }
    }
}
