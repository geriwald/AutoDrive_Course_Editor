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
                {NODE_PRIORITY_SHORTCUT, "SwapNodePriorityButton"}, {FLIP_CONNECTION_SHORTCUT, "FlipDirectionButton"},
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
        press(NEW_NODE_SHORTCUT);
        assertSame(SharedToolbar.byId("AddPrimaryNodeButton"), buttonManager.getCurrentButton());
        press(NEW_NODE_SHORTCUT);
        assertSame(SharedToolbar.byId("AddSecondaryNodeButton"), buttonManager.getCurrentButton());
        press(NEW_NODE_SHORTCUT);
        assertSame(SharedToolbar.byId("AddPrimaryNodeButton"), buttonManager.getCurrentButton());
        buttonManager.deSelectAll();
        press(NEW_LINEAR_LINE_SHORTCUT);
        assertSame(SharedToolbar.byId("NormalConnectionButton"), buttonManager.getCurrentButton());
        press(NEW_LINEAR_LINE_SHORTCUT);
        assertSame(SharedToolbar.byId("DualConnectionButton"), buttonManager.getCurrentButton());
    }
}
