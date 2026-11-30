package AutoDriveEditor.GUI;

import AutoDriveEditor.Classes.UI_Components.ModeMarkIcon;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.LinerLineBaseButton;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

public class ToolbarModeMarkTest {

    // tools with a second state: a right click on the button, or a shared shortcut that cycles a group
    private static final Set<String> WITH_MODES = new HashSet<>(Arrays.asList(
            "MultiSelectButton", "AddPrimaryNodeButton",
            "NormalConnectionButton", "DualConnectionButton", "ReverseConnectionButton"));

    @Before
    public void iconsOnly() { SharedToolbar.reset(); }

    @After
    public void back() {
        ((LinerLineBaseButton) SharedToolbar.byId("DualConnectionButton")).setIntermediateSecondary(false);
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

    @Test
    public void labelledRowNamesANonDefaultMode() {
        SharedToolbar.get().getLabelToggle().doClick();
        LinerLineBaseButton dual = (LinerLineBaseButton) SharedToolbar.byId("DualConnectionButton");
        assertFalse(dual.getButton().getText(), dual.getButton().getText().contains("2nd"));
        dual.setIntermediateSecondary(true);
        assertTrue(dual.getButton().getText(), dual.getButton().getText().contains("Two-way · 2nd"));
    }

    @Test
    public void addNodeRowNamesItsModeInFullWhenItFits() {
        SharedToolbar.get().getLabelToggle().doClick();
        AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.AddPrimaryNodeButton add =
                (AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.AddPrimaryNodeButton) SharedToolbar.byId("AddPrimaryNodeButton");
        add.setSecondary(false);
        assertTrue(add.getButton().getText(), add.getButton().getText().contains(">Add main node<"));
        add.setSecondary(true);
        String row = add.getButton().getText();
        assertTrue(row, row.contains(">Add secondary node<") || row.contains(">Add node \u00b7 2nd<"));
        add.setSecondary(false);
    }
}
