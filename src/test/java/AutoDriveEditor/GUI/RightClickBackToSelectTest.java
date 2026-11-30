package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Managers.ButtonManager;
import AutoDriveEditor.Managers.GameControlsManager;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.event.MouseEvent;

import static org.junit.Assert.*;

/** Game-controls mode: a plain right click with nothing to cancel closes the tool and returns to Select. */
public class RightClickBackToSelectTest {

    @Before
    public void setUp() {
        SharedToolbar.get();
        if (AutoDriveEditor.gameControlsManager == null) AutoDriveEditor.gameControlsManager = new GameControlsManager();
        GameControlsManager.setGameControls(true);
        MultiSelectManager.clearMultiSelection();
    }

    @After
    public void tearDown() {
        MultiSelectManager.clearMultiSelection();
        SharedToolbar.reset();
        AutoDriveEditor.buttonManager.deSelectAll();
    }

    private static boolean rightClickReturnsToSelect(String toolId) {
        // makeCurrent() could build widgets that need a loaded map: set the tool directly
        ButtonManager.currentButton = SharedToolbar.byId(toolId).buttonNode;
        MouseEvent click = new MouseEvent(AutoDriveEditor.getMapPanel(), MouseEvent.MOUSE_CLICKED, 0, 0, 5, 5, 1, false, MouseEvent.BUTTON3);
        return AutoDriveEditor.gameControlsManager.rightClickReturnsToSelect(click);
    }

    @Test
    public void everyToolButSelectReturnsWhenNothingIsUnderWay() {
        StringBuilder stuck = new StringBuilder();
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) {
            boolean isSelect = b.getButtonID().equals("MultiSelectButton");
            if (rightClickReturnsToSelect(b.getButtonID()) == isSelect) stuck.append(b.getButtonID()).append(' ');
        }
        assertEquals("", stuck.toString());
    }

    @Test
    public void cutFlipAndCycleReturnEvenWithTheSelectionTheyLeft() {
        MultiSelectManager.addToMultiSelectList(new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false));
        for (String id : new String[]{"CutLinkButton", "FlipDirectionButton", "CycleConnectionTypeButton"}) {
            assertTrue(id, rightClickReturnsToSelect(id));
        }
    }

    @Test
    public void anAlignToolClearsItsSelectionFirst() {
        MultiSelectManager.addToMultiSelectList(new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false));
        assertFalse(rightClickReturnsToSelect("HorizontalAlignButton"));
    }
}
