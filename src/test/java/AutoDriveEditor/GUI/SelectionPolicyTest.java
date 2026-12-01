package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.RenderThreads.SelectionHighlight;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashSet;

import static AutoDriveEditor.Managers.MultiSelectManager.multiSelectList;
import static org.junit.Assert.*;

/**
 * Selection rules 1 and 2 (spec 2026-12-01, section "Selection rules"): an area drag shows the nodes it
 * covers as selected while it is dragged; an action does not select the nodes it changed and leaves
 * the user's own selection as it was.
 */
public class SelectionPolicyTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap, savedMiddle;
    private ToolSettings.NodeType savedNodeType;
    private LinkType savedLinkType;
    private MouseListener mouse;
    private MapNode a, b, far;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedMiddle = EditorXML.bMiddleMouseMove;
        savedNodeType = ToolSettings.getNodeType();
        savedLinkType = ToolSettings.getLinkType();
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bNodeSnapEnabled = false;
        EditorXML.bMiddleMouseMove = false;
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.zoomLevel = 4;
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        mouse = new MouseListener();
        a = new MapNode(1, -20, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        b = new MapNode(2, 20, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        far = new MapNode(3, 0, 0, 60, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.addAll(Arrays.asList(a, b, far));
        MapNode.addConnection(new Connection(a, b, Connection.ConnectionType.REGULAR));
        AutoDriveEditor.buttonManager.enableAllButtons();
    }

    @After
    public void tearDown() {
        LinkButton.cancelPending();
        MultiSelectManager.clearMultiSelection();
        ConnectionSelectBaseButton.connectionsList.clear();
        AutoDriveEditor.buttonManager.deSelectAll();
        SharedToolbar.reset();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        MapPanel.zoomLevel = 1;
        EditorXML.bGridSnapEnabled = savedGrid;
        EditorXML.bNodeSnapEnabled = savedNodeSnap;
        EditorXML.bMiddleMouseMove = savedMiddle;
        ToolSettings.setNodeType(savedNodeType);
        ToolSettings.setLinkType(savedLinkType);
    }

    private void use(String id) { AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId(id).buttonNode); }

    private static Point screen(double x, double z) { return MapPanel.worldPosToScreenPos(x, z); }

    // the area around a and b, away from far
    private static final double[] AREA = {-30, -10, 30, 10};

    /** Presses off the nodes and drags the left button to the far corner of the area, without releasing. */
    private Point dragAreaHeld() {
        Component c = AutoDriveEditor.getMapPanel();
        Point from = screen(AREA[0], AREA[1]), to = screen(AREA[2], AREA[3]);
        mouse.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, 0, from.x, from.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, from.x, from.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseDragged(new MouseEvent(c, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK, (from.x + to.x) / 2, (from.y + to.y) / 2, 0, false, MouseEvent.NOBUTTON));
        mouse.mouseDragged(new MouseEvent(c, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK, to.x, to.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mouseDragged(new MouseEvent(c, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK, to.x, to.y, 0, false, MouseEvent.NOBUTTON));
        return to;
    }

    private void release(Point p) {
        Component c = AutoDriveEditor.getMapPanel();
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    private void clickOn(MapNode n) {
        Component c = AutoDriveEditor.getMapPanel();
        Point p = screen(n.x, n.z);
        mouse.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    private static boolean shownSelected(MapNode n) {
        return SelectionHighlight.isShownSelected(n.isSelected(), n.getPreviewNodeSelectionChange());
    }

    private void assertPreviewOfTheArea(String tool) {
        use(tool);
        Point end = dragAreaHeld();
        assertTrue(tool + " shows a as selected during the drag", shownSelected(a));
        assertTrue(tool + " shows b as selected during the drag", shownSelected(b));
        assertFalse(tool + " does not show the node outside the area", shownSelected(far));
        release(end);
        for (MapNode n : Arrays.asList(a, b, far)) {
            assertFalse(tool + " drops the preview on release", n.getPreviewNodeSelectionChange());
        }
    }

    private void assertSelection(MapNode... nodes) {
        assertEquals(new HashSet<>(Arrays.asList(nodes)), new HashSet<>(multiSelectList));
        for (MapNode n : RoadMap.networkNodesList) {
            assertEquals("node " + n.id + " selected flag", multiSelectList.contains(n), n.isSelected());
        }
    }

    //
    // Rule 1: live preview of what the area covers
    //

    @Test public void selectToolPreviewsTheArea() { assertPreviewOfTheArea("MultiSelectButton"); }

    @Test public void nodeToolPreviewsTheArea() { assertPreviewOfTheArea("NodeButton"); }

    @Test public void deleteToolPreviewsTheArea() { assertPreviewOfTheArea("DeleteNodeButton"); }

    @Test public void linkToolPreviewsTheEndsOfTheCrossedLinks() { assertPreviewOfTheArea("LinkButton"); }

    @Test public void flipToolPreviewsTheEndsOfTheCrossedLinks() { assertPreviewOfTheArea("FlipDirectionButton"); }

    @Test public void cutToolPreviewsTheEndsOfTheCrossedLinks() { assertPreviewOfTheArea("CutLinkButton"); }

    @Test
    public void anActionToolPreviewKeepsAnAlreadySelectedNodeShownSelected() {
        MultiSelectManager.addToMultiSelectList(a);
        for (String tool : new String[]{"NodeButton", "FlipDirectionButton"}) {
            use(tool);
            Point end = dragAreaHeld();
            assertTrue(tool + " keeps a shown selected", shownSelected(a));
            assertTrue(tool + " shows b selected", shownSelected(b));
            release(end);
            MultiSelectManager.clearMultiSelection();
            MultiSelectManager.addToMultiSelectList(a);
        }
    }

    //
    // Rule 2: an action does not select what it changed
    //

    @Test
    public void nodeToolAreaRetypeLeavesTheSelectionAsItWas() {
        MultiSelectManager.addToMultiSelectList(far);
        ToolSettings.setNodeType(ToolSettings.NodeType.SECONDARY);
        use("NodeButton");
        release(dragAreaHeld());
        assertTrue("a retyped", MapNode.isSubprio(a.flag));
        assertTrue("b retyped", MapNode.isSubprio(b.flag));
        assertSelection(far);
    }

    @Test
    public void nodeToolAreaRetypeLeavesNoSelectionBehind() {
        ToolSettings.setNodeType(ToolSettings.NodeType.SECONDARY);
        use("NodeButton");
        release(dragAreaHeld());
        assertTrue(MapNode.isSubprio(a.flag));
        assertSelection();
    }

    @Test
    public void nodeToolClickRetypeLeavesTheSelectionAsItWas() {
        MultiSelectManager.addToMultiSelectList(far);
        ToolSettings.setNodeType(ToolSettings.NodeType.SECONDARY);
        use("NodeButton");
        clickOn(a);
        assertTrue(MapNode.isSubprio(a.flag));
        assertSelection(far);
    }

    @Test
    public void linkToolAreaRetypeLeavesTheSelectionAsItWas() {
        MultiSelectManager.addToMultiSelectList(far);
        ToolSettings.setLinkType(LinkType.TWO_WAY);
        use("LinkButton");
        release(dragAreaHeld());
        assertTrue("the link became two-way", b.outgoing.contains(a));
        assertSelection(far);
    }

    @Test
    public void flipAreaLeavesTheSelectionAsItWas() {
        MultiSelectManager.addToMultiSelectList(far);
        use("FlipDirectionButton");
        release(dragAreaHeld());
        assertTrue(b.outgoing.contains(a));
        assertSelection(far);
    }

    @Test
    public void cutAreaLeavesTheSelectionAsItWas() {
        MultiSelectManager.addToMultiSelectList(far);
        use("CutLinkButton");
        release(dragAreaHeld());
        assertFalse(a.outgoing.contains(b));
        assertSelection(far);
    }
}
