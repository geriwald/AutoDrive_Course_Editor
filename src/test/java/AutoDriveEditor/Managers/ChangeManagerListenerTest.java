package AutoDriveEditor.Managers;

import AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu;
import AutoDriveEditor.GUI.Menus.EditMenu.UndoMenu;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.util.*;
import java.util.function.Consumer;

import static org.junit.Assert.*;

public class ChangeManagerListenerTest {

    private final List<ChangeManager.Changeable> heard = new ArrayList<>();
    private final Consumer<ChangeManager.Changeable> listener = heard::add;
    private Consumer<java.util.List<AutoDriveEditor.RoadNetwork.MapNode>> previousSelector;

    @Before
    public void setUp() {
        UndoMenu.menu_Undo = new JMenuItem();
        RedoMenu.menu_Redo = new JMenuItem();
        RoadMap.networkNodesList = new LinkedList<>();
        previousSelector = ChangeManager.selectNodes;
        ChangeManager.selectNodes = nodes -> {};
        ChangeManager.addChangeListener(listener);
    }

    @After
    public void tearDown() {
        ChangeManager.removeChangeListener(listener);
        ChangeManager.selectNodes = previousSelector;
    }

    @Test
    public void listenersHearEveryAddUndoAndRedoWithItsChange() {
        ChangeManager manager = new ChangeManager();
        manager.clear();
        ChangeManager.Changeable change = new ChangeManager.Changeable() {
            public void undo() {}
            public void redo() {}
        };
        manager.addChangeable(change);
        manager.undo();
        manager.redo();
        assertEquals(Arrays.asList(null, change, change, change), heard);
    }
}
