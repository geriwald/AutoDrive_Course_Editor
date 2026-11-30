package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;

import static org.junit.Assert.*;

/** Each snap dropdown repeats its button's on/off switch as its first item, in step both ways. */
public class SnapDropdownMirrorTest {

    private static final String[][] SNAPS = {
            {"GridSnapSelectButton", "Snap to the grid"}, {"RotationSnapButton", "Snap rotation"}, {"NodeSnapButton", "Snap to nodes"}};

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
    public void theDropdownsHaveNoTitleTheSwitchSaysIt() {
        for (String[] snap : SNAPS) {
            JCheckBox mirror = bar(snap[0]).getToggleMirror();
            java.awt.Container popout = javax.swing.SwingUtilities.getAncestorOfClass(AutoDriveEditor.Classes.UI_Components.PopoutJPanel.class, mirror);
            assertNotNull(snap[0], popout);
            // no header label above the content: the switch is the first line
            for (java.awt.Component c : popout.getComponents()) assertFalse(snap[0] + " has a title", c instanceof JLabel);
        }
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
