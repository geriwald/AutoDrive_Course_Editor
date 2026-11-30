package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.AlignBaseButton;
import AutoDriveEditor.GUI.Menus.EditMenu.*;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.util.*;

import static AutoDriveEditor.Managers.MultiSelectManager.multiSelectList;
import static org.junit.Assert.*;

/** After a one-shot action, the nodes it acted on are the selection, ready for the next action. */
public class ActionsKeepSelectionTest {

    private MapNode a, b, c, far;

    @Before
    public void setUp() {
        SharedToolbar.reset();
        CutMenu.menu_Cut = new JMenuItem();
        CopyMenu.menu_Copy = new JMenuItem();
        PasteMenu.menu_Paste = new JMenuItem();
        PasteOriginalLocationMenu.menu_PasteOriginalLocation = new JMenuItem();
        UndoMenu.menu_Undo = new JMenuItem();
        RedoMenu.menu_Redo = new JMenuItem();
        AutoDriveEditor.AutoDriveEditor.changeManager.clear();
        // already stale, so setStale() does not need the editor window to retitle
        MapPanel.stale = true;
        MultiSelectManager.clearMultiSelection();
        a = new MapNode(1, 0, 50, 0, MapNode.NODE_FLAG_REGULAR, false);
        b = new MapNode(2, 3, 50, 4, MapNode.NODE_FLAG_REGULAR, false);
        c = new MapNode(3, 10, 50, 1, MapNode.NODE_FLAG_REGULAR, false);
        far = new MapNode(4, 100, 50, 100, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(a, b, c, far));
    }

    @After
    public void tearDown() {
        MultiSelectManager.clearMultiSelection();
    }

    private void select(MapNode... nodes) {
        for (MapNode node : nodes) MultiSelectManager.addToMultiSelectList(node);
    }

    private void assertSelected(MapNode... nodes) {
        assertEquals(new HashSet<>(Arrays.asList(nodes)), new HashSet<>(multiSelectList));
        assertEquals(nodes.length, multiSelectList.size());
        for (MapNode node : nodes) assertTrue(node.isSelected());
    }

    private void alignWith(String buttonId) {
        select(a, b, c);
        ((AlignBaseButton) SharedToolbar.byId(buttonId)).alignTo(b);
        assertSelected(a, b, c);
    }

    @Test public void horizontalAlignKeepsTheSelection() { alignWith("HorizontalAlignButton"); }

    @Test public void verticalAlignKeepsTheSelection() { alignWith("VerticalAlignButton"); }

    @Test public void depthAlignKeepsTheSelection() { alignWith("DepthAlignButton"); }

    @Test public void lineAlignKeepsTheSelection() { alignWith("LineAlignButton"); }

    @Test public void distributeKeepsTheSelection() { alignWith("DistributeEvenlyButton"); }
}
