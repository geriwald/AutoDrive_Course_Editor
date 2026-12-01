package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.Managers.ButtonManager;
import org.junit.After;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** The Tool panel: header (icon, name, shortcut), the tool's options page, its live state line, the cancel rule. */
public class ToolPanelTest {

    private static <T> List<T> all(Container c, Class<T> type, List<T> into) {
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) all((Container) ch, type, into);
        }
        return into;
    }

    private static ToolPanel panelFor(String id) {
        SharedToolbar.get();
        BaseButton tool = SharedToolbar.byId(id);
        ToolPanel panel = new ToolPanel();
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
        panel.refresh(true);
        return panel;
    }

    @After
    public void deselect() { AutoDriveEditor.buttonManager.deSelectAll(); }

    @Test
    public void theHeaderShowsTheToolIconNameAndShortcut() {
        for (String id : new String[]{"MultiSelectButton", "DeleteNodeButton", "FlipDirectionButton", "LineAlignButton"}) {
            ToolPanel panel = panelFor(id);
            BaseButton tool = SharedToolbar.byId(id);
            JLabel name = panel.getNameLabel();
            assertEquals(id, ToolPanel.toolName(tool), name.getText());
            assertFalse(id, name.getText().isEmpty());
            assertTrue(id + " bold name", name.getFont().isBold());
            assertNotNull(id + " icon", panel.getIconLabel().getIcon());
            assertEquals(24, panel.getIconLabel().getIcon().getIconWidth());
            List<LegendSymbols.KeyCaps> caps = all(panel, LegendSymbols.KeyCaps.class, new ArrayList<>());
            assertEquals(id + " shortcut caps", tool.getShortcutKey().isEmpty() ? 0 : 1, caps.size());
        }
    }

    @Test
    public void theFooterStatesTheCancelRuleForEveryTool() {
        for (String id : new String[]{"MultiSelectButton", "CutLinkButton"}) {
            assertEquals("Right click or Esc cancels what is in progress; again: Select tool.", panelFor(id).getFooterText());
        }
    }

    @Test
    public void aToolWithoutOptionsShowsNoPage() {
        assertNull(SharedToolbar.byId("CutLinkButton").createToolOptions());
        assertNull(panelFor("CutLinkButton").getOptionsPage());
    }

    @Test
    public void theStateLineShowsTheInstructionsOfTheToolJustSelected() {
        ToolPanel panel = panelFor("CutLinkButton");
        BaseButton tool = SharedToolbar.byId("CutLinkButton");
        assertFalse(tool.getInfoText().isEmpty());
        assertEquals(tool.getInfoText(), panel.getStateText());
    }

    @Test
    public void globalMessagesStayInTheTextPanelAndLeaveTheStateLineAlone() {
        ToolPanel panel = panelFor("CutLinkButton");
        BaseButton tool = SharedToolbar.byId("CutLinkButton");
        String scan = "Network scan completed, Checked 14012 Roadmap nodes --- Found 51 nodes overlapping --- Time Taken 38.67ms";
        TextPanel.showInTextArea(scan, true, true);
        assertEquals("the text panel shows the scan result", scan, TextPanel.getMessage());
        assertEquals("the Tool panel keeps the tool's own state", tool.getInfoText(), panel.getStateText());
    }

    @Test
    public void selectingAnyToolResetsTheStateLineToItsInstructionsOrEmpty() {
        SharedToolbar.get();
        ToolPanel panel = new ToolPanel();
        for (BaseButton tool : SharedToolbar.get().getToolbarButtons()) {
            TextPanel.showToolState("stale line of the previous tool");
            AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
            if (AutoDriveEditor.buttonManager.getCurrentButton() != tool) continue;
            String expected = tool.getInfoText() == null ? "" : tool.getInfoText();
            assertEquals(tool.getButtonID(), expected, panel.getStateText());
        }
    }

    @Test
    public void withoutToolThePanelIsEmpty() {
        SharedToolbar.get();
        // only during start-up is there no tool
        ButtonManager.currentButton = null;
        ToolPanel panel = new ToolPanel();
        panel.refresh(true);
        assertEquals(0, panel.getComponentCount());
    }
}
