package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Help.HelpPanels;
import AutoDriveEditor.GUI.View.ViewItem;
import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class ToolPanelDockOrderTest {

    @Test
    public void theToolPanelIsCreatedFirstSoItDocksOnTopAboveHelp() {
        assertEquals(Arrays.asList(ViewItem.TOOL_PANEL, ViewItem.HELP_PANEL, ViewItem.LEGEND_PANEL, ViewItem.CHECKS_PANEL), HelpPanels.DOCK_ORDER);
    }

    @Test
    public void theToolPanelKeepsItsNaturalHeightAndHelpFillsTheRest() {
        assertFalse(HelpPanels.fillsDock(ViewItem.TOOL_PANEL));
        assertTrue(HelpPanels.fillsDock(ViewItem.HELP_PANEL));
    }
}
