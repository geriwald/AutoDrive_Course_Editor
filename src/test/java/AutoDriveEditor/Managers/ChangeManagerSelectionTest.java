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
    // what the user has selected, as the manager sees it
    private final List<MapNode> current = new ArrayList<>();
    private Consumer<List<MapNode>> previousSelector;
    private java.util.function.Supplier<List<MapNode>> previousCurrent;
    private ChangeManager manager;

    @Before
    public void setUp() {
        UndoMenu.menu_Undo = new JMenuItem();
        RedoMenu.menu_Redo = new JMenuItem();
        RoadMap.networkNodesList = new LinkedList<>();
        previousSelector = ChangeManager.selectNodes;
        ChangeManager.selectNodes = nodes -> { selections.add(nodes); current.clear(); current.addAll(nodes); };
        previousCurrent = ChangeManager.currentSelection;
        ChangeManager.currentSelection = () -> current;
        manager = new ChangeManager();
        manager.clear();
    }

    @After
    public void tearDown() {
        ChangeManager.selectNodes = previousSelector;
        ChangeManager.currentSelection = previousCurrent;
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
    public void undoOfALinkChangeSelectsBothEndNodes() {
        MapNode a = node(1), b = node(2);
        RoadMap.networkNodesList.addAll(Arrays.asList(a, b));
        manager.addChangeable(moveOf(a, b));

        manager.undo();

        assertEquals(Collections.singletonList(Arrays.asList(a, b)), selections);
    }

    @Test
    public void redoLeavesTheSelectionAsItWas() {
        MapNode a = node(1), b = node(2), other = node(3);
        RoadMap.networkNodesList.addAll(Arrays.asList(a, b, other));
        manager.addChangeable(moveOf(a, b));
        manager.undo();
        current.clear();
        current.add(other);
        selections.clear();

        manager.redo();

        assertTrue(selections.isEmpty());
        assertEquals(Collections.singletonList(other), current);
    }

    @Test
    public void redoDropsTheNodesItRemovesFromTheSelection() {
        MapNode neighbour = node(1), created = node(2);
        RoadMap.networkNodesList.add(neighbour);
        // a deletion of created: undo puts it back, redo removes it again
        manager.addChangeable(new ChangeManager.Changeable() {
            public void undo() { RoadMap.networkNodesList.add(created); }
            public void redo() { RoadMap.networkNodesList.remove(created); }
            public Collection<MapNode> getChangedNodes() { return Collections.singletonList(created); }
            public Collection<MapNode> getNeighbourNodes() { return Collections.singletonList(neighbour); }
        });
        manager.undo();
        assertEquals(Collections.singletonList(created), current);
        current.add(neighbour);

        manager.redo();

        assertEquals(Collections.singletonList(neighbour), current);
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
