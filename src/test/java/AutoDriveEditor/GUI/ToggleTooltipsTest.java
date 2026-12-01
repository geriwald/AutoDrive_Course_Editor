package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import org.junit.Before;
import org.junit.Test;

import java.util.regex.Pattern;

import static org.junit.Assert.*;

/**
 * Every on/off toggle shows a state that matches its model, whatever changed it. Its tooltip is its
 * one description (ToolTooltipsTest), so the state shows on the button, not in the tooltip.
 */
public class ToggleTooltipsTest {

    private static final Pattern ON = Pattern.compile(":\\s*On\\b");
    private static final Pattern OFF = Pattern.compile(":\\s*Off\\b");

    @Before
    public void setUp() {
        SharedToolbar.get();
    }

    private static void assertShows(BaseButton b, boolean on) {
        assertEquals(b.getButtonID() + " button state", on, b.getButton().isSelected());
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
        assertTrue("toggles found: " + toggles, toggles >= 5);
    }

    @Test
    public void theLabelsToggleSaysWhetherLabelsAreShown() {
        Toolbar.setLabels(true);
        assertTrue(ON.matcher(ActionBar.labelsToggle().getToolTipText()).find());
        Toolbar.setLabels(false);
        assertTrue(OFF.matcher(ActionBar.labelsToggle().getToolTipText()).find());
    }

}
