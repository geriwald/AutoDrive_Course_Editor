package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.ShortcutManager.ShortcutID;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.After;
import org.junit.Test;

import javax.swing.*;

import static org.junit.Assert.*;

/** V, Esc and Enter are actions of the keybinds now (spec 2.6). */
public class KeyActionsTest {

    private static Action action(ShortcutID id) {
        Action a = AutoDriveEditor.getMapPanel().getActionMap().get(id);
        assertNotNull(id.name(), a);
        return a;
    }

    @After
    public void back() {
        MultiSelectManager.clearMultiSelection();
        AutoDriveEditor.buttonManager.deSelectAll();
    }

    @Test
    public void vSelectsTheSelectTool() {
        SharedToolbar.get();
        AutoDriveEditor.buttonManager.enableAllButtons();
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("CutLinkButton").buttonNode);
        action(ShortcutID.SELECT_SHORTCUT).actionPerformed(null);
        assertEquals("MultiSelectButton", AutoDriveEditor.buttonManager.getCurrentButtonID());
    }

    @Test
    public void escIsTheCancelAction() {
        SharedToolbar.get();
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("HorizontalAlignButton").buttonNode);
        MultiSelectManager.addToMultiSelectList(new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false));
        action(ShortcutID.CANCEL_SHORTCUT).actionPerformed(null);
        assertTrue(MultiSelectManager.multiSelectList.isEmpty());
        action(ShortcutID.CANCEL_SHORTCUT).actionPerformed(null);
        assertEquals("MultiSelectButton", AutoDriveEditor.buttonManager.getCurrentButtonID());
    }

    @Test
    public void enterIsTheApplyAction() {
        SharedToolbar.get();
        assertNotNull(action(ShortcutID.APPLY_CURVE_SHORTCUT));
    }
}
