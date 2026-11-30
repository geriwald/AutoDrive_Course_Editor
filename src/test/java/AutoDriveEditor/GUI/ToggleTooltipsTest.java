package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.LinerLineBaseButton;
import org.junit.Before;
import org.junit.Test;

import java.util.regex.Pattern;

import static org.junit.Assert.*;

/** Every on/off toggle shows a tooltip and a state that match its model, whatever changed it. */
public class ToggleTooltipsTest {

    private static final Pattern ON = Pattern.compile(":\\s*On\\b");
    private static final Pattern OFF = Pattern.compile(":\\s*Off\\b");

    @Before
    public void setUp() {
        SharedToolbar.get();
    }

    private static void assertShows(BaseButton b, boolean on) {
        String tip = b.getToolTip();
        assertEquals(b.getButtonID() + " button state", on, b.getButton().isSelected());
        assertTrue(b.getButtonID() + " tooltip should say " + (on ? "On" : "Off") + ": " + tip, (on ? ON : OFF).matcher(tip).find());
        assertFalse(b.getButtonID() + " tooltip says both: " + tip, (on ? OFF : ON).matcher(tip).find());
        assertTrue(b.getButtonID() + " tooltip should offer the other state: " + tip, tip.contains("turn " + (on ? "off" : "on")));
    }

    @Test
    public void everyActionBarToggleFollowsItsModel() {
        int toggles = 0;
        for (BaseButton b : ActionBar.barButtons()) {
            Boolean state = b.modelState();
            if (state == null) continue;
            toggles++;
            for (boolean on : new boolean[]{!state, state}) {
                // changed elsewhere than by a click: menu, shortcut, settings, config load
                b.setModelState(on);
                b.refreshState();
                assertShows(b, on);
            }
        }
        assertTrue("toggles found: " + toggles, toggles >= 6);
    }

    @Test
    public void theLabelsToggleSaysWhetherLabelsAreShown() {
        Toolbar.setLabels(true);
        assertTrue(ON.matcher(ActionBar.labelsToggle().getToolTipText()).find());
        Toolbar.setLabels(false);
        assertTrue(OFF.matcher(ActionBar.labelsToggle().getToolTipText()).find());
    }

    @Test
    public void theConnectToolsSayWhichIntermediateNodesTheyAdd() {
        for (String id : new String[]{"NormalConnectionButton", "DualConnectionButton", "ReverseConnectionButton"}) {
            LinerLineBaseButton b = (LinerLineBaseButton) SharedToolbar.byId(id);
            b.setIntermediateSecondary(false);
            assertTrue(id + ": " + b.getToolTip(), b.getToolTip().contains("Intermediate nodes: Normal"));
            b.setIntermediateSecondary(true);
            assertTrue(id + ": " + b.getToolTip(), b.getToolTip().contains("Intermediate nodes: Secondary"));
            b.setIntermediateSecondary(false);
        }
    }
}
