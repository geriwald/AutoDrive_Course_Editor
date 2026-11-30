package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.LinerLineBaseButton;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

import static org.junit.Assert.*;

/** A link tool with a line in progress: Ctrl + click off the nodes ends it with a new node, as one undo step. */
public class CtrlClickEndsLineTest {

    private RoadMap savedMap;
    private boolean savedCreateEnd, savedContinuous, savedGrid;
    private MapNode start;
    private BaseButton tool;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedCreateEnd = EditorXML.bCreateLinearLineEndNode;
        savedContinuous = EditorXML.bContinuousConnections;
        savedGrid = EditorXML.bGridSnapEnabled;
        EditorXML.bCreateLinearLineEndNode = false;
        EditorXML.bContinuousConnections = false;
        EditorXML.bGridSnapEnabled = false;
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        start = new MapNode(1, -100, 0, -100, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(start);
        tool = SharedToolbar.byId("NormalConnectionButton");
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
    }

    @After
    public void tearDown() {
        AutoDriveEditor.buttonManager.deSelectAll();
        SharedToolbar.reset();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        EditorXML.bCreateLinearLineEndNode = savedCreateEnd;
        EditorXML.bContinuousConnections = savedContinuous;
        EditorXML.bGridSnapEnabled = savedGrid;
    }

    private void press(Point p, int modifiers) {
        Component c = AutoDriveEditor.getMapPanel();
        MouseEvent move = new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, modifiers, p.x, p.y, 0, false, MouseEvent.NOBUTTON);
        AutoDriveEditor.buttonManager.mouseMoved(move);
        tool.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, modifiers | InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    @Test
    public void ctrlClickEndsTheLineWithANewNodeEvenWithTheEndNodeSettingOff() {
        press(MapPanel.worldPosToScreenPos(start.x, start.z), 0);
        Point end = MapPanel.worldPosToScreenPos(-60, -100);
        press(end, 0);
        assertEquals("a plain click off the nodes keeps waiting (setting off)", 1, RoadMap.networkNodesList.size());

        press(end, InputEvent.CTRL_DOWN_MASK);

        assertTrue("the end node and the intermediate nodes are added", RoadMap.networkNodesList.size() > 2);
        assertFalse("the line is done", LinerLineBaseButton.isLineInProgress());
        AutoDriveEditor.changeManager.undo();
        assertEquals("one undo step removes it all", 1, RoadMap.networkNodesList.size());
    }

    @Test
    public void withContinuousConnectionsTheNewEndNodeStartsTheNextLine() {
        EditorXML.bContinuousConnections = true;
        press(MapPanel.worldPosToScreenPos(start.x, start.z), 0);
        press(MapPanel.worldPosToScreenPos(-60, -100), InputEvent.CTRL_DOWN_MASK);

        assertTrue(LinerLineBaseButton.isLineInProgress());
        MapNode last = RoadMap.networkNodesList.getLast();
        assertEquals(-60, last.x, 0.01);
        assertEquals(-100, last.z, 0.01);
    }
}
