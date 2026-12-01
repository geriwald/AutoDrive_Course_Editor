package AutoDriveEditor.GUI;

import AutoDriveEditor.Classes.UI_Components.ModeMarkIcon;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

public class ToolbarModeMarkTest {

    // tools with a second state: a right click on the button, or a shared shortcut that cycles a group
    private static final Set<String> WITH_MODES = new HashSet<>(Arrays.asList(
            "MultiSelectButton"));

    @Before
    public void iconsOnly() { SharedToolbar.reset(); }

    @After
    public void back() {
        SharedToolbar.reset();
    }

    private static void assertMarks() {
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) {
            assertEquals(b.getButtonID(), WITH_MODES.contains(b.getButtonID()), b.getButton().getIcon() instanceof ModeMarkIcon);
        }
    }

    @Test
    public void modeToolsCarryTheMarkWithIconsOnly() {
        assertMarks();
    }

    @Test
    public void modeToolsCarryTheMarkInLabelledRows() {
        SharedToolbar.get().getLabelToggle().doClick();
        assertMarks();
        assertEquals(18, SharedToolbar.byId("MultiSelectButton").getButton().getIcon().getIconHeight());
    }

}
