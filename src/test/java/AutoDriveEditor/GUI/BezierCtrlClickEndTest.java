package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.Curves.BezierCurve;
import AutoDriveEditor.GUI.Buttons.Toolbar.Curves.BezierCurveButton;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.GameControlsManager;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;

import static org.junit.Assert.*;

/**
 * Bezier tool with its start node picked: Ctrl + click off the nodes creates the end node at the
 * pointer and opens the curve preview; Cancel removes that node again, Apply commits curve and
 * node as one undo step.
 */
public class BezierCtrlClickEndTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedGridSubs, savedNodeSnap;
    private float savedGridX, savedGridY;
    private double savedSpacing;
    private MouseListener mouse;
    private MapNode start, other;
    private BezierCurveButton tool;

    @Before
    public void setUp() {
        SharedToolbar.get();
        if (AutoDriveEditor.gameControlsManager == null) AutoDriveEditor.gameControlsManager = new GameControlsManager();
        savedMap = MapPanel.roadMap;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedGridSubs = EditorXML.bGridSnapSubs;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedGridX = MapPanel.gridSpacingX;
        savedGridY = MapPanel.gridSpacingY;
        savedSpacing = EditorXML.linearLineNodeDistance;
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bGridSnapSubs = false;
        EditorXML.bNodeSnapEnabled = false;
        EditorXML.linearLineNodeDistance = 12;
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        start = new MapNode(1, -100, 5, -100, MapNode.NODE_FLAG_REGULAR, false);
        other = new MapNode(2, 100, 5, 100, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(start);
        RoadMap.networkNodesList.add(other);
        MapNode.addConnection(new Connection(start, other, Connection.ConnectionType.REGULAR));
        mouse = new MouseListener();
        tool = (BezierCurveButton) SharedToolbar.byId("BezierCurveButton");
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
    }

    @After
    public void tearDown() {
        AutoDriveEditor.curveManager.cancelAllCurves();
        AutoDriveEditor.buttonManager.deSelectAll();
        SharedToolbar.reset();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        EditorXML.bGridSnapEnabled = savedGrid;
        EditorXML.bGridSnapSubs = savedGridSubs;
        EditorXML.bNodeSnapEnabled = savedNodeSnap;
        MapPanel.gridSpacingX = savedGridX;
        MapPanel.gridSpacingY = savedGridY;
        EditorXML.linearLineNodeDistance = savedSpacing;
    }

    private void click(Point p, int modifiers) {
        Component c = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, modifiers, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, modifiers | InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, modifiers, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, modifiers, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    private void clickWorld(double x, double z, int modifiers) {
        click(MapPanel.worldPosToScreenPos(x, z), modifiers);
    }

    /** Every node with its position, flag and links, in list order. */
    private static String network() {
        StringBuilder sb = new StringBuilder();
        for (MapNode n : RoadMap.networkNodesList) {
            sb.append(n.id).append(' ').append(n.x).append(',').append(n.y).append(',').append(n.z).append(" f").append(n.flag).append(" out[");
            for (MapNode o : n.outgoing) sb.append(o.id).append(' ');
            sb.append("] in[");
            for (MapNode i : n.incoming) sb.append(i.id).append(' ');
            sb.append("]\n");
        }
        return sb.toString();
    }

    private MapNode ctrlClickNewEnd() {
        clickWorld(start.x, start.z, 0);
        assertTrue("the start node is picked", tool.isStartNodePicked());
        clickWorld(-40, -90, InputEvent.CTRL_DOWN_MASK);
        return RoadMap.networkNodesList.getLast();
    }

    @Test
    public void plainClickOffTheNodesStillWaitsForTheEndNode() {
        clickWorld(start.x, start.z, 0);
        clickWorld(-40, -90, 0);
        assertEquals(2, RoadMap.networkNodesList.size());
        assertTrue(tool.isStartNodePicked());
        assertFalse(AutoDriveEditor.curveManager.isCurvePreviewCreated());
    }

    @Test
    public void ctrlClickCreatesTheEndNodeAndOpensThePreview() {
        MapNode end = ctrlClickNewEnd();

        assertEquals("one new node, the end node", 3, RoadMap.networkNodesList.size());
        assertEquals(-40, end.x, 0.01);
        assertEquals(-90, end.z, 0.01);
        assertFalse("the start node is consumed", tool.isStartNodePicked());
        assertTrue("the curve preview is open", AutoDriveEditor.curveManager.isCurvePreviewCreated());
        BezierCurve curve = (BezierCurve) AutoDriveEditor.curveManager.getCurrentCurve();
        assertSame(start, curve.getStartNode());
        assertSame(end, curve.getEndNode());
        assertTrue("the curve panel is shown", AutoDriveEditor.curveManager.getCurvePanel().isCurvePanelVisible());
        assertFalse("nothing is in the undo history yet", AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void ctrlClickEndSnapsToTheGrid() {
        EditorXML.bGridSnapEnabled = true;
        MapPanel.gridSpacingX = 10;
        MapPanel.gridSpacingY = 10;
        clickWorld(start.x, start.z, 0);
        clickWorld(-43, -88, InputEvent.CTRL_DOWN_MASK);
        MapNode end = RoadMap.networkNodesList.getLast();
        assertEquals(-40, end.x, 0.01);
        assertEquals(-90, end.z, 0.01);
    }

    @Test
    public void aCtrlClickThatSnapsOntoANodeEndsOnItWithoutStackingANewOne() {
        EditorXML.bNodeSnapEnabled = true;
        MapNode near = new MapNode(3, -40, 5, -90, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(near);
        clickWorld(start.x, start.z, 0);
        Point p = MapPanel.worldPosToScreenPos(near.x, near.z);
        // off the node's hit box, inside the snap radius
        click(new Point(p.x + 6, p.y), InputEvent.CTRL_DOWN_MASK);

        assertEquals("no new node", 3, RoadMap.networkNodesList.size());
        BezierCurve curve = (BezierCurve) AutoDriveEditor.curveManager.getCurrentCurve();
        assertSame(near, curve.getEndNode());
        AutoDriveEditor.curveManager.cancelActiveCurve();
        assertTrue("cancel keeps the existing node", RoadMap.networkNodesList.contains(near));
    }

    @Test
    public void cancelRemovesTheNewEndNode() {
        String before = network();
        ctrlClickNewEnd();

        AutoDriveEditor.curveManager.cancelActiveCurve();

        assertEquals("no orphan node", before, network());
        assertFalse(AutoDriveEditor.curveManager.isCurvePreviewCreated());
        assertFalse(AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void cancelAllCurvesAlsoRemovesTheNewEndNode() {
        String before = network();
        ctrlClickNewEnd();
        AutoDriveEditor.curveManager.cancelAllCurves();
        assertEquals(before, network());
    }

    @Test
    public void applyIsOneUndoStepThatRestoresTheNetworkExactly() {
        String before = network();
        MapNode end = ctrlClickNewEnd();

        AutoDriveEditor.curveManager.commitActiveCurve();

        assertTrue("the curve nodes are added", RoadMap.networkNodesList.size() > 3);
        assertTrue("the new end node stays", RoadMap.networkNodesList.contains(end));
        assertFalse("the end node is linked into the curve", end.incoming.isEmpty());
        String after = network();

        AutoDriveEditor.changeManager.undo();
        assertEquals("one undo step restores the network exactly", before, network());
        assertFalse(AutoDriveEditor.changeManager.canUndo());

        AutoDriveEditor.changeManager.redo();
        assertEquals("redo brings curve and end node back", after, network());
    }

    @Test
    public void ctrlWheelStillChangesTheSpacingOfThePreview() {
        ctrlClickNewEnd();
        BezierCurve curve = (BezierCurve) AutoDriveEditor.curveManager.getCurrentCurve();
        int nodesBefore = curve.getCurvePreviewNodesList().size();
        Point p = MapPanel.worldPosToScreenPos(0, 0);
        Component c = AutoDriveEditor.getMapPanel();
        for (int i = 0; i < 4; i++) {
            mouse.mouseWheelMoved(new MouseWheelEvent(c, MouseEvent.MOUSE_WHEEL, 0, InputEvent.CTRL_DOWN_MASK, p.x, p.y, 0, false,
                    MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 1));
        }
        assertNotEquals("the spacing changed", 12, EditorXML.linearLineNodeDistance, 1e-9);
        assertNotEquals("the curve re-spread its nodes", nodesBefore, curve.getCurvePreviewNodesList().size());
    }
}
