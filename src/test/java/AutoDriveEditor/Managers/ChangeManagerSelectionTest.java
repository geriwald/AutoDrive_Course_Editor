package AutoDriveEditor.Managers;

import AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu;
import AutoDriveEditor.GUI.Menus.EditMenu.UndoMenu;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.util.*;
import java.util.function.Consumer;

import static org.junit.Assert.*;

public class ChangeManagerSelectionTest {

    private final List<List<MapNode>> selections = new ArrayList<>();
    private Consumer<List<MapNode>> previousSelector;
    private ChangeManager manager;

    @Before
    public void setUp() {
        UndoMenu.menu_Undo = new JMenuItem();
        RedoMenu.menu_Redo = new JMenuItem();
        RoadMap.networkNodesList = new LinkedList<>();
        previousSelector = ChangeManager.selectNodes;
        ChangeManager.selectNodes = selections::add;
        manager = new ChangeManager();
        manager.clear();
    }

    @After
    public void tearDown() {
        ChangeManager.selectNodes = previousSelector;
    }

    private static MapNode node(int id) {
        return new MapNode(id, id, 0, id, MapNode.NODE_FLAG_REGULAR, false);
    }

    /** A change that moves its nodes: they exist before and after. */
    private static ChangeManager.Changeable moveOf(MapNode... nodes) {
        return new ChangeManager.Changeable() {
            public void undo() {}
            public void redo() {}
            public Collection<MapNode> getChangedNodes() { return Arrays.asList(nodes); }
        };
    }

    /** A change that creates {@code created}, connected to {@code neighbour}. */
    private static ChangeManager.Changeable addOf(MapNode created, MapNode neighbour) {
        return new ChangeManager.Changeable() {
            public void undo() { RoadMap.networkNodesList.remove(created); }
            public void redo() { RoadMap.networkNodesList.add(created); }
            public Collection<MapNode> getChangedNodes() { return Collections.singletonList(created); }
            public Collection<MapNode> getNeighbourNodes() { return Collections.singletonList(neighbour); }
        };
    }

    @Test
    public void undoAndRedoOfALinkActionLeaveTheSelectionAlone() {
        MapNode a = node(1), b = node(2);
        RoadMap.networkNodesList.addAll(Arrays.asList(a, b));
        ChangeManager.Changeable linkChange = new ChangeManager.Changeable() {
            public void undo() {}
            public void redo() {}
            public Collection<MapNode> getChangedNodes() { return Arrays.asList(a, b); }
            public boolean selectsAffectedNodes() { return false; }
        };
        manager.addChangeable(linkChange);

        manager.undo();
        manager.redo();

        assertTrue(selections.isEmpty());
    }

    @Test
    public void flipCycleAndCutChangesDoNotSelectOnUndo() {
        AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ConnectionTypeCycler.LinkSnapshot links = new AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ConnectionTypeCycler.LinkSnapshot(Collections.emptyList());
        AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ConnectionCutter.LinkSnapshot cut = new AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ConnectionCutter.LinkSnapshot(Collections.emptyList());
        assertFalse(new AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.FlipDirectionButton.FlipConnectionChanger(new ArrayList<>()).selectsAffectedNodes());
        assertFalse(new AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.CycleConnectionTypeButton.CycleConnectionChanger(links, links).selectsAffectedNodes());
        assertFalse(new AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.CutLinkButton.CutLinkChanger(cut, cut).selectsAffectedNodes());
    }

    @Test
    public void undoAndRedoSelectTheMovedNodes() {
        MapNode a = node(1), b = node(2);
        RoadMap.networkNodesList.addAll(Arrays.asList(a, b));
        manager.addChangeable(moveOf(a, b));

        manager.undo();
        manager.redo();

        assertEquals(Arrays.asList(Arrays.asList(a, b), Arrays.asList(a, b)), selections);
    }

    @Test
    public void undoingAnAddSelectsTheNodesItWasConnectedTo() {
        MapNode neighbour = node(1), created = node(2);
        RoadMap.networkNodesList.addAll(Arrays.asList(neighbour, created));
        manager.addChangeable(addOf(created, neighbour));

        manager.undo();

        assertEquals(Collections.singletonList(Collections.singletonList(neighbour)), selections);
    }

    @Test
    public void redoingAnAddSelectsOnlyTheCreatedNodes() {
        MapNode neighbour = node(1), created = node(2);
        RoadMap.networkNodesList.addAll(Arrays.asList(neighbour, created));
        manager.addChangeable(addOf(created, neighbour));

        manager.undo();
        selections.clear();
        manager.redo();

        assertEquals(Collections.singletonList(Collections.singletonList(created)), selections);
    }

    @Test
    public void undoClearsTheSelectionWhenNothingTouchedSurvives() {
        MapNode created = node(2);
        RoadMap.networkNodesList.add(created);
        manager.addChangeable(addOf(created, node(99)));

        manager.undo();

        assertEquals(Collections.singletonList(Collections.<MapNode>emptyList()), selections);
    }

    @Test
    public void aChangeThatReportsNoNodesLeavesTheSelectionAlone() {
        manager.addChangeable(new ChangeManager.Changeable() {
            public void undo() {}
            public void redo() {}
        });

        manager.undo();
        manager.redo();

        assertTrue(selections.isEmpty());
    }
}
