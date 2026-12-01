package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SelectionTools;
import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.FlipDirectionButton;
import AutoDriveEditor.GUI.Menus.EditMenu.*;
import AutoDriveEditor.GUI.Checks.NodeHeightFix;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.event.MouseEvent;
import java.util.*;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Managers.MultiSelectManager.multiSelectList;
import static org.junit.Assert.*;

/** Selection rule 2: an action leaves the selection as it was and never selects the nodes it changed. */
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
        ConnectionSelectBaseButton.connectionsList.clear();
    }

    private void select(MapNode... nodes) {
        for (MapNode node : nodes) MultiSelectManager.addToMultiSelectList(node);
    }

    private void assertSelected(MapNode... nodes) {
        assertEquals(new HashSet<>(Arrays.asList(nodes)), new HashSet<>(multiSelectList));
        assertEquals(nodes.length, multiSelectList.size());
        for (MapNode node : nodes) assertTrue(node.isSelected());
    }

    // the Select page's Tools: the axis tools take the reference node, the others act at once
    private void alignWith(SelectionTools.Tool tool) {
        select(a, b, c);
        SelectionTools.run(tool);
        if (tool.isLegacy()) SelectionTools.pickReference(far);
        assertSelected(a, b, c);
    }

    @Test public void horizontalAlignKeepsTheSelection() { alignWith(SelectionTools.Tool.ALIGN_H); }

    @Test public void verticalAlignKeepsTheSelection() { alignWith(SelectionTools.Tool.ALIGN_V); }

    @Test public void depthAlignKeepsTheSelection() { alignWith(SelectionTools.Tool.ALIGN_Z); }

    @Test public void lineAlignKeepsTheSelection() { alignWith(SelectionTools.Tool.ALIGN_LINE); }

    @Test public void distributeKeepsTheSelection() { alignWith(SelectionTools.Tool.SPREAD); }

    @Test
    public void heightFixLeavesTheSelectionAsItWas() {
        a.y = -1;
        c.y = 0;
        select(far);
        NodeHeightFix.applyHeightFix((x, z) -> 40.0);
        assertEquals(40.0, a.y, 0);
        assertSelected(far);
    }

    @Test
    public void areaRetypeLeavesTheSelectionAsItWas() {
        select(far);
        AutoDriveEditor.XMLConfig.ToolSettings.NodeType saved = AutoDriveEditor.XMLConfig.ToolSettings.getNodeType();
        AutoDriveEditor.XMLConfig.ToolSettings.setNodeType(AutoDriveEditor.XMLConfig.ToolSettings.NodeType.SECONDARY);
        try {
            ((AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.NodeButton) SharedToolbar.byId("NodeButton"))
                    .onMultiSelectOneTime(new ArrayList<>(Arrays.asList(a, b)));
        } finally {
            AutoDriveEditor.XMLConfig.ToolSettings.setNodeType(saved);
        }
        assertTrue(MapNode.isSubprio(a.flag));
        assertSelected(far);
    }

    private static MouseEvent release() {
        return new MouseEvent(getMapPanel(), MouseEvent.MOUSE_RELEASED, 0, 0, 0, 0, 1, false, MouseEvent.BUTTON1);
    }

    @Test
    public void flipLeavesTheSelectionUnchanged() {
        MapNode.addConnection(new Connection(a, b, Connection.ConnectionType.REGULAR));
        ConnectionSelectBaseButton.connectionsList.add(new Connection(a, b, Connection.ConnectionType.REGULAR));
        select(far);
        ((FlipDirectionButton) SharedToolbar.byId("FlipDirectionButton")).mouseReleased(release());
        assertSelected(far);
        assertTrue(b.outgoing.contains(a));
    }

    @Test
    public void cutLeavesTheSelectionUnchanged() {
        MapNode.addConnection(new Connection(a, b, Connection.ConnectionType.REGULAR));
        ConnectionSelectBaseButton.connectionsList.add(new Connection(a, b, Connection.ConnectionType.REGULAR));
        select(far);
        SharedToolbar.byId("CutLinkButton").mouseReleased(release());
        assertSelected(far);
        assertFalse(a.outgoing.contains(b));
    }
}
