package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.AlignBaseButton;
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

/** After a one-shot node action, the nodes it acted on are the selection; link actions (Flip, Cycle type, Cut) leave the selection as it was. */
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

    @Test
    public void heightFixSelectsTheFixedNodes() {
        a.y = -1;
        c.y = 0;
        NodeHeightFix.applyHeightFix((x, z) -> 40.0);
        assertSelected(a, c);
    }

    @Test
    public void areaRetypeSelectsTheRetypedNodes() {
        select(far);
        AutoDriveEditor.XMLConfig.ToolSettings.NodeType saved = AutoDriveEditor.XMLConfig.ToolSettings.getNodeType();
        AutoDriveEditor.XMLConfig.ToolSettings.setNodeType(AutoDriveEditor.XMLConfig.ToolSettings.NodeType.SECONDARY);
        try {
            ((AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.NodeButton) SharedToolbar.byId("NodeButton"))
                    .onMultiSelectOneTime(new ArrayList<>(Arrays.asList(a, b)));
        } finally {
            AutoDriveEditor.XMLConfig.ToolSettings.setNodeType(saved);
        }
        assertSelected(a, b);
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
    public void cycleTypeLeavesTheSelectionUnchanged() {
        MapNode.addConnection(new Connection(a, b, Connection.ConnectionType.REGULAR));
        ConnectionSelectBaseButton.connectionsList.add(new Connection(a, b, Connection.ConnectionType.REGULAR));
        select(far);
        SharedToolbar.byId("CycleConnectionTypeButton").mouseReleased(release());
        assertSelected(far);
        assertTrue(RoadMap.isDual(a, b));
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
