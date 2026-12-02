package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Config.Tabs.EditorTab;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** One control model (spec 6, AC9, AC10, AC15): right drag moves nodes in every tool, Esc cancels then returns to Select. */
public class SingleControlModelTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap, savedMiddle;
    private MouseListener mouse;
    private MapNode a, b;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedMiddle = EditorXML.bMiddleMouseMove;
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
        // off the line a is dragged along: dropped on b, a would merge into it (DragNodeMergeTest)
        b = new MapNode(2, 20, 0, 200, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(a);
        RoadMap.networkNodesList.add(b);
        AutoDriveEditor.buttonManager.enableAllButtons();
    }

    @After
    public void tearDown() {
        LinkButton.cancelPending();
        MultiSelectManager.clearMultiSelection();
        AutoDriveEditor.buttonManager.deSelectAll();
        SharedToolbar.reset();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        MapPanel.zoomLevel = 1;
        EditorXML.bGridSnapEnabled = savedGrid;
        EditorXML.bNodeSnapEnabled = savedNodeSnap;
        EditorXML.bMiddleMouseMove = savedMiddle;
    }

    private void use(String id) { AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId(id).buttonNode); }

    private void rightDrag(Point from, Point to) {
        Component c = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, 0, from.x, from.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON3_DOWN_MASK, from.x, from.y, 1, false, MouseEvent.BUTTON3));
        mouse.mouseDragged(new MouseEvent(c, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON3_DOWN_MASK, (from.x + to.x) / 2, (from.y + to.y) / 2, 0, false, MouseEvent.NOBUTTON));
        mouse.mouseDragged(new MouseEvent(c, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON3_DOWN_MASK, to.x, to.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, 0, to.x, to.y, 1, false, MouseEvent.BUTTON3));
    }

    @Test
    public void aRightDragOnANodeMovesItInEveryTool() {
        for (String id : new String[]{"MultiSelectButton", "NodeButton", "LinkButton", "CutLinkButton", "DeleteNodeButton"}) {
            use(id);
            double x = a.x;
            Point p = MapPanel.worldPosToScreenPos(a.x, a.z);
            rightDrag(p, new Point(p.x + 40, p.y));
            assertTrue(id + " moves the node", a.x > x + 5);
            assertEquals(id + " leaves the network as it was", 2, RoadMap.networkNodesList.size());
            assertSame(id + " keeps the tool", SharedToolbar.byId(id), AutoDriveEditor.buttonManager.getCurrentButton());
            assertFalse(LinkButton.isDrawing());
        }
    }

    @Test
    public void escCancelsWhatIsUnderWayThenReturnsToSelect() {
        use("RotateButton");
        MultiSelectManager.addToMultiSelectList(a);
        assertTrue(NodeDragMover.escape());
        assertTrue("the selection is cleared first", MultiSelectManager.multiSelectList.isEmpty());
        assertEquals("RotateButton", AutoDriveEditor.buttonManager.getCurrentButtonID());
        assertTrue(NodeDragMover.escape());
        assertEquals("MultiSelectButton", AutoDriveEditor.buttonManager.getCurrentButtonID());
        MultiSelectManager.addToMultiSelectList(a);
        assertTrue(NodeDragMover.escape());
        assertTrue("in Select, Esc clears the selection", MultiSelectManager.multiSelectList.isEmpty());
    }

    @Test
    public void escInTheLinkToolFollowsItsLadderThenReturnsToSelect() {
        use("LinkButton");
        Point p = MapPanel.worldPosToScreenPos(a.x, a.z);
        Component c = AutoDriveEditor.getMapPanel();
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        assertTrue(LinkButton.isDrawing());
        assertTrue(NodeDragMover.escape());
        assertFalse(LinkButton.isDrawing());
        assertEquals("LinkButton", AutoDriveEditor.buttonManager.getCurrentButtonID());
        assertTrue(NodeDragMover.escape());
        assertEquals("MultiSelectButton", AutoDriveEditor.buttonManager.getCurrentButtonID());
    }

    @Test
    public void aCtrlClickInTheSelectToolIsAPlainSelectionClick() {
        use("MultiSelectButton");
        Point p = MapPanel.worldPosToScreenPos(a.x, a.z);
        Component c = AutoDriveEditor.getMapPanel();
        int ctrl = InputEvent.CTRL_DOWN_MASK;
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, ctrl | InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, ctrl, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, ctrl, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        assertTrue(MultiSelectManager.multiSelectList.contains(a));
        assertEquals("no chain node is created", 2, RoadMap.networkNodesList.size());
    }

    @Test
    public void settingsHaveNoGameControlsAndTheConfigNoLongerWritesIt() throws Exception {
        EditorTab tab = new EditorTab();
        List<JCheckBox> boxes = new ArrayList<>();
        collect(tab, boxes);
        for (JCheckBox box : boxes) assertFalse(box.getText(), String.valueOf(box.getText()).contains("Game Controls"));
        assertEquals(0, EditorXML.buildConfigDocument().getDocumentElement().getElementsByTagName("GameControls").getLength());
    }

    private static void collect(Container c, List<JCheckBox> into) {
        for (Component ch : c.getComponents()) {
            if (ch instanceof JCheckBox) into.add((JCheckBox) ch);
            if (ch instanceof Container) collect((Container) ch, into);
        }
    }
}
