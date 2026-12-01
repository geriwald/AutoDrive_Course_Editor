package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.ToolPanel.NodeTypeChooser;
import AutoDriveEditor.GUI.ToolPanel.OptionCard;
import AutoDriveEditor.GUI.ToolPanel.OptionRow;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.NodeButton;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.ShortcutManager.ShortcutID;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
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
    private float savedSpacingX, savedSpacingY;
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
        savedSpacingX = MapPanel.gridSpacingX;
        savedSpacingY = MapPanel.gridSpacingY;
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bNodeSnapEnabled = false;
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.zoomLevel = 4;
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        mouse = new MouseListener();
        tool = (NodeButton) SharedToolbar.byId("NodeButton");
        // the buttons are enabled once a config is loaded
        tool.getButton().setEnabled(true);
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
        MapPanel.gridSpacingX = savedSpacingX;
        MapPanel.gridSpacingY = savedSpacingY;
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

    private void ctrlClickAt(Point p) {
        Component c = AutoDriveEditor.getMapPanel();
        int ctrl = InputEvent.CTRL_DOWN_MASK;
        mouse.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, ctrl, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, ctrl | InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, ctrl, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, ctrl, p.x, p.y, 1, false, MouseEvent.BUTTON1));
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
    public void withGridSnappingOnAClickOnAnOffGridNodeStillRetypesIt() {
        EditorXML.bGridSnapEnabled = true;
        EditorXML.bNodeSnapEnabled = true;
        MapPanel.gridSpacingX = 10;
        MapPanel.gridSpacingY = 10;
        MapNode n = node(1, -51.3, MapNode.NODE_FLAG_REGULAR);
        n.z = 3.7;
        ToolSettings.setNodeType(SECONDARY);
        clickAt(screen(n));
        assertEquals("no node created on the grid", 1, RoadMap.networkNodesList.size());
        assertTrue(MapNode.isSubprio(n.flag));
    }

    @Test
    public void withGridSnappingOnAClickOnALinkInsertsOnTheLinkNotOnTheGrid() {
        EditorXML.bGridSnapEnabled = true;
        MapPanel.gridSpacingX = 10;
        MapPanel.gridSpacingY = 10;
        MapNode a = node(1, -60, MapNode.NODE_FLAG_REGULAR), b = node(2, 60, MapNode.NODE_FLAG_REGULAR);
        a.z = 3.3;
        b.z = 3.3;
        MapNode.addConnection(new Connection(a, b, Connection.ConnectionType.REGULAR));
        clickAt(MapPanel.worldPosToScreenPos(1.7, 3.3));
        MapNode inserted = RoadMap.networkNodesList.getLast();
        assertEquals(3, RoadMap.networkNodesList.size());
        assertEquals(3.3, inserted.z, 0.2);
        assertTrue(a.outgoing.contains(inserted));
    }

    @Test
    public void aClickJustBesideANodeStillRetypesItInsteadOfMakingANodeNextToIt() {
        EditorXML.bGridSnapEnabled = true;
        MapPanel.gridSpacingX = 10;
        MapPanel.gridSpacingY = 10;
        MapNode n = node(1, -51.3, MapNode.NODE_FLAG_REGULAR);
        ToolSettings.setNodeType(SECONDARY);
        Point p = screen(n);
        // outside the node's square, within a few pixels of it
        clickAt(new Point(p.x + (int) MapPanel.nodeSizeScaledHalf + 3, p.y));
        assertEquals(1, RoadMap.networkNodesList.size());
        assertTrue(MapNode.isSubprio(n.flag));
    }

    @Test
    public void overANodeThePreviewShowsNoNewNode() {
        MapNode n = node(1, -51.3, MapNode.NODE_FLAG_REGULAR);
        Point p = screen(n);
        tool.mouseMoved(new MouseEvent(AutoDriveEditor.getMapPanel(), MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        assertSame(n, tool.getTargetNode());
        assertFalse(tool.isPreviewingNewNode());
        tool.mouseMoved(new MouseEvent(AutoDriveEditor.getMapPanel(), MouseEvent.MOUSE_MOVED, 0, 0, p.x + 200, p.y, 0, false, MouseEvent.NOBUTTON));
        assertNull(tool.getTargetNode());
        assertTrue(tool.isPreviewingNewNode());
    }

    @Test
    public void aClickWhoseSnappedSpotFallsOnANodeRetypesThatNode() {
        EditorXML.bGridSnapEnabled = true;
        MapPanel.gridSpacingX = 10;
        MapPanel.gridSpacingY = 10;
        // a node on a grid point: a click a bit away snaps right onto it
        MapNode n = node(1, -50, MapNode.NODE_FLAG_REGULAR);
        ToolSettings.setNodeType(SECONDARY);
        clickAt(MapPanel.worldPosToScreenPos(-48.6, 1.2));
        assertEquals(1, RoadMap.networkNodesList.size());
        assertTrue(MapNode.isSubprio(n.flag));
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
        ToolPanel page = new ToolPanel();
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
        page.refresh(true);
        assertNull("no options of its own: Node type is the panel's first row", tool.createToolOptions());
        List<OptionCard> radios = new ArrayList<>(((OptionRow) find(page, NodeTypeChooser.class)).getCards());
        assertEquals(2, radios.size());
        ToolSettings.setNodeType(MAIN);
        assertTrue(radios.get(0).isSelected());
        radios.get(1).doClick();
        assertEquals(SECONDARY, ToolSettings.getNodeType());
        ToolSettings.setNodeType(MAIN);
        assertTrue("follows a change made elsewhere (N)", radios.get(0).isSelected());
    }

    private static Component find(Container c, Class<?> type) {
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) return ch;
            if (ch instanceof Container) {
                Component f = find((Container) ch, type);
                if (f != null) return f;
            }
        }
        return null;
    }

    // --- Ctrl + click on a node: remove it from its path (A-N-B becomes A-B) ---

    private MapNode[] path(LinkType first, LinkType second) {
        MapNode a = node(1, -60, MapNode.NODE_FLAG_REGULAR), n = node(2, 0, MapNode.NODE_FLAG_REGULAR), b = node(3, 60, MapNode.NODE_FLAG_SUBPRIO);
        LinkKinds.set(a, n, first);
        LinkKinds.set(n, b, second);
        return new MapNode[]{a, n, b};
    }

    @Test
    public void ctrlClickOnANodeRemovesItFromItsPathAsOneUndoStep() {
        MapNode[] p = path(LinkType.ONE_WAY, LinkType.ONE_WAY);
        ToolSettings.setNodeType(SECONDARY);
        ctrlClickAt(screen(p[1]));
        assertEquals(2, RoadMap.networkNodesList.size());
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(p[0], p[2]));
        assertFalse("node types unchanged", MapNode.isSubprio(p[0].flag));
        assertTrue(MapNode.isSubprio(p[2].flag));
        AutoDriveEditor.changeManager.undo();
        assertEquals(3, RoadMap.networkNodesList.size());
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(p[0], p[1]));
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(p[1], p[2]));
        assertNull(LinkKinds.kindOf(p[0], p[2]));
        assertFalse("one step", AutoDriveEditor.changeManager.canUndo());
        AutoDriveEditor.changeManager.redo();
        assertEquals(2, RoadMap.networkNodesList.size());
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(p[0], p[2]));
    }

    @Test
    public void ctrlClickOnANodeWhoseLinksDifferIsRefusedWithAMessage() {
        MapNode[] p = path(LinkType.ONE_WAY, LinkType.TWO_WAY);
        ctrlClickAt(screen(p[1]));
        assertEquals(3, RoadMap.networkNodesList.size());
        assertFalse(AutoDriveEditor.changeManager.canUndo());
        assertEquals("Can't remove this node: its two links are not the same type", TextPanel.getMessage().trim());
    }

    @Test
    public void ctrlClickOnAJunctionOrADestinationIsRefusedWithAMessage() {
        MapNode[] p = path(LinkType.ONE_WAY, LinkType.ONE_WAY);
        MapNode d = node(4, 0, MapNode.NODE_FLAG_REGULAR);
        d.z = 60;
        LinkKinds.set(p[1], d, LinkType.ONE_WAY);
        ctrlClickAt(screen(p[1]));
        assertEquals(4, RoadMap.networkNodesList.size());
        assertTrue(TextPanel.getMessage(), TextPanel.getMessage().contains("it is a junction (3 links)"));
        // back to a simple path, now carrying a destination
        p[1].outgoing.remove(d);
        d.incoming.remove(p[1]);
        p[1].createMapMarker("Farm", "All");
        ctrlClickAt(screen(p[1]));
        assertEquals(4, RoadMap.networkNodesList.size());
        assertTrue(TextPanel.getMessage(), TextPanel.getMessage().contains("it has a destination"));
    }

    @Test
    public void ctrlClickOffTheNodesMakesNothing() {
        ctrlClickAt(new Point(100, 100));
        assertTrue(RoadMap.networkNodesList.isEmpty());
    }

    @Test
    public void aPlainClickOnAPathNodeStillOnlyRetypesIt() {
        MapNode[] p = path(LinkType.ONE_WAY, LinkType.ONE_WAY);
        ToolSettings.setNodeType(SECONDARY);
        clickAt(screen(p[1]));
        assertEquals(3, RoadMap.networkNodesList.size());
        assertTrue(MapNode.isSubprio(p[1].flag));
    }
}
