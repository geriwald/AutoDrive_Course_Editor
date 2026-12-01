package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.NodeButton;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.GameControlsManager;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.ShortcutManager.ShortcutID;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static AutoDriveEditor.XMLConfig.ToolSettings.NodeType.MAIN;
import static AutoDriveEditor.XMLConfig.ToolSettings.NodeType.SECONDARY;
import static org.junit.Assert.*;

/** The Node tool: creates nodes of the panel's type and gives existing nodes that type (spec 3.2, AC3). */
public class NodeToolTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap;
    private ToolSettings.NodeType savedType;
    private NodeButton tool;
    private MouseListener mouse;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedType = ToolSettings.getNodeType();
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bNodeSnapEnabled = false;
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.zoomLevel = 4;
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        if (AutoDriveEditor.gameControlsManager == null) AutoDriveEditor.gameControlsManager = new GameControlsManager();
        mouse = new MouseListener();
        tool = (NodeButton) SharedToolbar.byId("NodeButton");
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
    }

    @After
    public void tearDown() {
        AutoDriveEditor.buttonManager.deSelectAll();
        SharedToolbar.reset();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        MapPanel.zoomLevel = 1;
        EditorXML.bGridSnapEnabled = savedGrid;
        EditorXML.bNodeSnapEnabled = savedNodeSnap;
        ToolSettings.setNodeType(savedType);
        MultiSelectManager.clearMultiSelection();
    }

    // through the editor's mouse listener, as the map gets them: the area selection sees the press first
    private void clickAt(Point p) {
        Component c = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    private static Point screen(MapNode n) { return MapPanel.worldPosToScreenPos(n.x, n.z); }

    private static MapNode node(int id, double x, int flag) {
        MapNode n = new MapNode(id, x, 0, 0, flag, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    @Test
    public void aClickOnTheMapMakesANodeOfThePanelsType() {
        ToolSettings.setNodeType(MAIN);
        clickAt(new Point(100, 100));
        assertFalse(MapNode.isSubprio(RoadMap.networkNodesList.getLast().flag));
        ToolSettings.setNodeType(SECONDARY);
        clickAt(new Point(200, 100));
        assertEquals(2, RoadMap.networkNodesList.size());
        assertTrue(MapNode.isSubprio(RoadMap.networkNodesList.getLast().flag));
    }

    @Test
    public void aClickOnANodeGivesItThePanelsTypeAsOneUndoStep() {
        MapNode n = node(1, -50, MapNode.NODE_FLAG_REGULAR);
        // AutoDrive's traffic bits stay as they are
        n.flag |= 4;
        ToolSettings.setNodeType(SECONDARY);
        clickAt(screen(n));
        assertEquals(1, RoadMap.networkNodesList.size());
        assertTrue(MapNode.isSubprio(n.flag));
        assertEquals(4, n.flag & 4);
        AutoDriveEditor.changeManager.undo();
        assertFalse(MapNode.isSubprio(n.flag));
        assertEquals(4, n.flag & 4);
    }

    @Test
    public void aNodeThatAlreadyHasTheTypeIsLeftAloneAndTheInfoLineSaysSo() {
        MapNode n = node(1, -50, MapNode.NODE_FLAG_SUBPRIO);
        ToolSettings.setNodeType(SECONDARY);
        clickAt(screen(n));
        assertTrue(MapNode.isSubprio(n.flag));
        assertFalse("no undo step", AutoDriveEditor.changeManager.canUndo());
        assertTrue(TextPanel.getMessage(), TextPanel.getMessage().contains("already"));
    }

    @Test
    public void aClickOnALinkInsertsANodeOfThePanelsType() {
        MapNode a = node(1, -60, MapNode.NODE_FLAG_REGULAR), b = node(2, 60, MapNode.NODE_FLAG_REGULAR);
        MapNode.addConnection(new Connection(a, b, Connection.ConnectionType.REGULAR));
        ToolSettings.setNodeType(SECONDARY);
        clickAt(MapPanel.worldPosToScreenPos(0, 0));
        assertEquals(3, RoadMap.networkNodesList.size());
        MapNode inserted = RoadMap.networkNodesList.getLast();
        assertTrue(MapNode.isSubprio(inserted.flag));
        assertTrue(a.outgoing.contains(inserted));
        assertTrue(inserted.outgoing.contains(b));
    }

    @Test
    public void anAreaGivesEveryNodeInItThePanelsTypeAsOneUndoStep() {
        MapNode a = node(1, -50, MapNode.NODE_FLAG_REGULAR), b = node(2, 0, MapNode.NODE_FLAG_SUBPRIO), c = node(3, 50, MapNode.NODE_FLAG_REGULAR);
        ToolSettings.setNodeType(SECONDARY);
        tool.onMultiSelectOneTime(new ArrayList<>(Arrays.asList(a, b, c)));
        for (MapNode n : Arrays.asList(a, b, c)) assertTrue(MapNode.isSubprio(n.flag));
        AutoDriveEditor.changeManager.undo();
        assertFalse(MapNode.isSubprio(a.flag));
        assertTrue("b had the type already", MapNode.isSubprio(b.flag));
        assertFalse(MapNode.isSubprio(c.flag));
        assertFalse("one step", AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void nWhileTheToolIsOnSwitchesTheType() {
        ToolSettings.setNodeType(MAIN);
        Action n = AutoDriveEditor.getMapPanel().getActionMap().get(ShortcutID.NEW_NODE_SHORTCUT);
        n.actionPerformed(null);
        assertSame(tool, AutoDriveEditor.buttonManager.getCurrentButton());
        assertEquals(SECONDARY, ToolSettings.getNodeType());
        n.actionPerformed(null);
        assertEquals(MAIN, ToolSettings.getNodeType());
    }

    @Test
    public void theToolPanelPageChoosesTheSharedNodeType() {
        JComponent page = tool.createToolOptions();
        List<JRadioButton> radios = new ArrayList<>();
        collect(page, radios);
        assertEquals(2, radios.size());
        ToolSettings.setNodeType(MAIN);
        assertTrue(radios.get(0).isSelected());
        radios.get(1).doClick();
        assertEquals(SECONDARY, ToolSettings.getNodeType());
        ToolSettings.setNodeType(MAIN);
        assertTrue("follows a change made elsewhere (N)", radios.get(0).isSelected());
    }

    private static void collect(Container c, List<JRadioButton> into) {
        for (Component ch : c.getComponents()) {
            if (ch instanceof JRadioButton) into.add((JRadioButton) ch);
            if (ch instanceof Container) collect((Container) ch, into);
        }
    }
}
