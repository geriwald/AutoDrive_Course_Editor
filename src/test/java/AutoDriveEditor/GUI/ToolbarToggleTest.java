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
    public void clickingTheActiveToolTurnsItOff() {
        StringBuilder failures = new StringBuilder();
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) {
            // the Move tool builds its widget on a loaded map; it toggles through the same code
            if (b.getButtonID().equals("MoveNodeButton")) continue;
            // plain buttons (Merge nodes) are actions, not tools
            if (!(b.getButton() instanceof JToggleButton)) continue;
            try {
                b.getButton().doClick();
                if (buttonManager.getCurrentButton() != b) failures.append(b.getButtonID()).append(" not on; ");
                b.getButton().doClick();
                if (buttonManager.getCurrentButton() != null) failures.append(b.getButtonID()).append(" still on; ");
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
    public void pressingTheShortcutOfTheActiveToolTurnsItOff() {
        for (Object[] tool : new Object[][]{
                {NODE_PRIORITY_SHORTCUT, "SwapNodePriorityButton"}, {FLIP_CONNECTION_SHORTCUT, "FlipDirectionButton"}, {CYCLE_CONNECTION_TYPE_SHORTCUT, "CycleConnectionTypeButton"}, {CUT_LINK_SHORTCUT, "CutLinkButton"},
                {ROTATE_NODES_SHORTCUT, "RotateButton"}, {BEZIER_CURVE_SHORTCUT, "BezierCurveButton"},
                {ALIGN_NODES_HORIZONTALLY_SHORTCUT, "HorizontalAlignButton"}, {ALIGN_NODES_VERTICALLY_SHORTCUT, "VerticalAlignButton"},
                {ALIGN_NODES_ON_LINE_SHORTCUT, "LineAlignButton"}, {DISTRIBUTE_NODES_EVENLY_SHORTCUT, "DistributeEvenlyButton"}}) {
            press((ShortcutID) tool[0]);
            assertSame(tool[1].toString(), SharedToolbar.byId((String) tool[1]), buttonManager.getCurrentButton());
            press((ShortcutID) tool[0]);
            assertNull(tool[1].toString(), buttonManager.getCurrentButton());
        }
    }

    @Test
    public void sharedShortcutsKeepCyclingTheirGroup() {
        AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.AddPrimaryNodeButton add =
                (AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.AddPrimaryNodeButton) SharedToolbar.byId("AddPrimaryNodeButton");
        add.setSecondary(false);
        press(NEW_NODE_SHORTCUT);
        assertSame(add, buttonManager.getCurrentButton());
        assertFalse(add.isSecondary());
        press(NEW_NODE_SHORTCUT);
        assertSame(add, buttonManager.getCurrentButton());
        assertTrue(add.isSecondary());
        press(NEW_NODE_SHORTCUT);
        assertFalse(add.isSecondary());
        buttonManager.deSelectAll();
        press(NEW_LINEAR_LINE_SHORTCUT);
        assertSame(SharedToolbar.byId("NormalConnectionButton"), buttonManager.getCurrentButton());
        press(NEW_LINEAR_LINE_SHORTCUT);
        assertSame(SharedToolbar.byId("DualConnectionButton"), buttonManager.getCurrentButton());
    }

    @Test
    public void deleteKeyTogglesTheDeleteToolWhenNothingIsSelected() {
        AutoDriveEditor.Managers.MultiSelectManager.multiSelectList.clear();
        press(DELETE_SHORTCUT);
        assertSame(SharedToolbar.byId("DeleteNodeButton"), buttonManager.getCurrentButton());
        press(DELETE_SHORTCUT);
        assertNull(buttonManager.getCurrentButton());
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

    @Test
    public void cycleTypeShortcutIsCAndShows() {
        assertEquals(java.awt.event.KeyEvent.VK_C, AutoDriveEditor.Managers.ShortcutManager.getDefaultShortcutByName("CYCLE_TYPE").getKeyCode());
        String tooltip = SharedToolbar.byId("CycleConnectionTypeButton").getButton().getToolTipText();
        assertTrue(tooltip, tooltip.contains("Shortcut") && tooltip.contains(">C<"));
        assertEquals("C", SharedToolbar.byId("CycleConnectionTypeButton").getRowShortcut());
    }

    @Test
    public void rightClickSwitchesTheAddNodeMode() {
        AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.AddPrimaryNodeButton add =
                (AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.AddPrimaryNodeButton) SharedToolbar.byId("AddPrimaryNodeButton");
        add.setSecondary(false);
        AbstractButton b = add.getButton();
        b.dispatchEvent(new java.awt.event.MouseEvent(b, java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, 2, 2, 1, false, java.awt.event.MouseEvent.BUTTON3));
        assertTrue(add.isSecondary());
        assertTrue(add.getToolTip(), add.getToolTip().contains("Secondary"));
        assertEquals("2nd", add.getModeSuffix());
        add.setSecondary(false);
        assertNull(add.getModeSuffix());
    }
}
