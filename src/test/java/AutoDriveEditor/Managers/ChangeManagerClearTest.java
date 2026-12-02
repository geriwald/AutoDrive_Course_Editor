package AutoDriveEditor.Managers;

import AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu;
import AutoDriveEditor.GUI.Menus.EditMenu.UndoMenu;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.util.LinkedList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.Assert.*;

/** Clearing the history (a config load or close) leaves nothing to undo and nothing to redo. */
public class ChangeManagerClearTest {

    private Consumer<List<AutoDriveEditor.RoadNetwork.MapNode>> previousSelector;

    @Before
    public void setUp() {
        UndoMenu.menu_Undo = new JMenuItem();
        RedoMenu.menu_Redo = new JMenuItem();
        RoadMap.networkNodesList = new LinkedList<>();
        previousSelector = ChangeManager.selectNodes;
        ChangeManager.selectNodes = nodes -> {};
    }

    @After
    public void tearDown() {
        ChangeManager.selectNodes = previousSelector;
    }

    @Test
    public void anUndoneChangeCannotBeRedoneAfterAClear() {
        ChangeManager manager = new ChangeManager();
        manager.clear();
        manager.addChangeable(new ChangeManager.Changeable() {
            public void undo() {}
            public void redo() {}
        });
        manager.undo();
        assertTrue(manager.canRedo());
        manager.clear();
        assertFalse("the previous config's changes are gone", manager.canRedo());
        assertFalse(manager.canUndo());
    }
}
