package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.*;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static org.junit.Assert.*;

public class ToolbarToggleTest {

    @Before
    public void noTool() {
        SharedToolbar.reset();
        buttonManager.enableAllButtons();
        buttonManager.deSelectAll();
    }

    @After
    public void back() {
        buttonManager.deSelectAll();
        SharedToolbar.reset();
    }

    @Test
    public void clickingTheActiveToolReturnsToSelect() {
        StringBuilder failures = new StringBuilder();
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) {
            // the Move tool builds its widget on a loaded map; it toggles through the same code
            if (b.getButtonID().equals("MoveNodeButton")) continue;
            // plain buttons (Merge nodes) are actions, not tools; Select is the default tool itself
            if (!(b.getButton() instanceof JToggleButton) || b.getButtonID().equals("MultiSelectButton")) continue;
            // on/off switches (Speed View) are not tools
            if (b.modelState() != null) continue;
            try {
                b.getButton().doClick();
                if (buttonManager.getCurrentButton() != b) failures.append(b.getButtonID()).append(" not on; ");
                b.getButton().doClick();
                if (buttonManager.getCurrentButton() != SharedToolbar.byId("MultiSelectButton")) failures.append(b.getButtonID()).append(" did not return to Select; ");
                if (b.getButton().isSelected()) failures.append(b.getButtonID()).append(" still pressed; ");
            } catch (RuntimeException e) {
                failures.append(b.getButtonID()).append(" threw ").append(e).append("; ");
                buttonManager.deSelectAll();
            }
        }
        assertEquals("", failures.toString());
    }

    private static void press(ShortcutID id) {
        Action action = getMapPanel().getActionMap().get(id);
        assertNotNull(id.name(), action);
        action.actionPerformed(null);
    }

    @Test
    public void pressingTheShortcutOfTheActiveToolReturnsToSelect() {
        for (Object[] tool : new Object[][]{
                {FLIP_CONNECTION_SHORTCUT, "FlipDirectionButton"}, {CUT_LINK_SHORTCUT, "CutLinkButton"},
                {ROTATE_NODES_SHORTCUT, "RotateButton"},
                {ALIGN_NODES_HORIZONTALLY_SHORTCUT, "HorizontalAlignButton"}, {ALIGN_NODES_VERTICALLY_SHORTCUT, "VerticalAlignButton"},
                {ALIGN_NODES_ON_LINE_SHORTCUT, "LineAlignButton"}, {DISTRIBUTE_NODES_EVENLY_SHORTCUT, "DistributeEvenlyButton"}}) {
            press((ShortcutID) tool[0]);
            assertSame(tool[1].toString(), SharedToolbar.byId((String) tool[1]), buttonManager.getCurrentButton());
            press((ShortcutID) tool[0]);
            assertSame(tool[1].toString(), SharedToolbar.byId("MultiSelectButton"), buttonManager.getCurrentButton());
        }
    }

    @Test
    public void deleteKeyTogglesTheDeleteToolWhenNothingIsSelected() {
        AutoDriveEditor.Managers.MultiSelectManager.multiSelectList.clear();
        press(DELETE_SHORTCUT);
        assertSame(SharedToolbar.byId("DeleteNodeButton"), buttonManager.getCurrentButton());
        press(DELETE_SHORTCUT);
        assertSame(SharedToolbar.byId("MultiSelectButton"), buttonManager.getCurrentButton());
    }

    @Test
    public void backspaceDoesWhatDeleteDoes() {
        Object id = getMapPanel().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .get(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_BACK_SPACE, 0));
        assertNotNull(id);
        assertSame(getMapPanel().getActionMap().get(DELETE_SHORTCUT), getMapPanel().getActionMap().get(id));
    }

    @Test
    public void deleteToolTooltipNamesBothKeys() {
        String tooltip = SharedToolbar.byId("DeleteNodeButton").getButton().getToolTipText();
        assertTrue(tooltip, tooltip.contains("Delete / Backspace"));
        // the labelled row is too narrow for both keys
        assertEquals("Del", SharedToolbar.byId("DeleteNodeButton").getRowShortcut());
    }

}
