package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.LinerLineBaseButton;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.ButtonManager;
import AutoDriveEditor.Managers.GameControlsManager;
import AutoDriveEditor.Managers.MultiSelectManager;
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

/**
 * Through the real mouse listener: a plain right click first cancels what the tool has under way
 * and keeps the tool; only a right click with nothing under way returns to the Select tool
 * (game-controls mode). The tools cancel on the press or the release, so the decision must be
 * taken from the state before the click reached them.
 */
public class RightClickCancelsFirstTest {

    private RoadMap savedMap;
    private boolean savedMiddleMove, savedCreateEnd, savedContinuous, savedGrid;
    private MouseListener mouse;
    private MapNode a, b;

    @Before
    public void setUp() {
        SharedToolbar.get();
        if (AutoDriveEditor.gameControlsManager == null) AutoDriveEditor.gameControlsManager = new GameControlsManager();
        savedMap = MapPanel.roadMap;
        savedMiddleMove = EditorXML.bMiddleMouseMove;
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
        MultiSelectManager.clearMultiSelection();
        a = new MapNode(1, -100, 0, -100, MapNode.NODE_FLAG_REGULAR, false);
        b = new MapNode(2, 100, 0, 100, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(a);
        RoadMap.networkNodesList.add(b);
        mouse = new MouseListener();
    }

    @After
    public void tearDown() {
        AutoDriveEditor.buttonManager.deSelectAll();
        MultiSelectManager.clearMultiSelection();
        SharedToolbar.reset();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        EditorXML.bMiddleMouseMove = savedMiddleMove;
        EditorXML.bCreateLinearLineEndNode = savedCreateEnd;
        EditorXML.bContinuousConnections = savedContinuous;
        EditorXML.bGridSnapEnabled = savedGrid;
    }

    private void use(String toolId, boolean gameControls, boolean middleMouseMove) {
        EditorXML.bMiddleMouseMove = middleMouseMove;
        GameControlsManager.setGameControls(gameControls);
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId(toolId).buttonNode);
    }

    private void click(Point p, int button, int buttonMask) {
        Component c = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, buttonMask, p.x, p.y, 1, false, button));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, button));
        mouse.mouseClicked(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, p.x, p.y, 1, false, button));
    }

    private void leftClick(MapNode n) {
        click(MapPanel.worldPosToScreenPos(n.x, n.z), MouseEvent.BUTTON1, InputEvent.BUTTON1_DOWN_MASK);
    }

    private void rightClickOffNodes() {
        click(MapPanel.worldPosToScreenPos(0, 0), MouseEvent.BUTTON3, InputEvent.BUTTON3_DOWN_MASK);
    }

    private static String currentTool() {
        ButtonManager.ButtonInterface t = AutoDriveEditor.buttonManager.getCurrentButton();
        return t == null ? null : t.getButtonID();
    }

    private void lineCancelledThenSelect(boolean gameControls, boolean middleMouseMove) {
        use("NormalConnectionButton", gameControls, middleMouseMove);
        leftClick(a);
        assertTrue("the line has its start node", LinerLineBaseButton.isLineInProgress());

        rightClickOffNodes();
        assertFalse("the first right click cancels the line", LinerLineBaseButton.isLineInProgress());
        assertEquals("the first right click keeps the tool", "NormalConnectionButton", currentTool());

        leftClick(a);
        assertTrue("the tool can start another line", LinerLineBaseButton.isLineInProgress());
        rightClickOffNodes();
        rightClickOffNodes();
        assertEquals("the second right click returns to Select only in game-controls mode",
                gameControls ? "MultiSelectButton" : "NormalConnectionButton", currentTool());
    }

    @Test
    public void lineGameControlsRightButtonPans() { lineCancelledThenSelect(true, false); }

    @Test
    public void lineGameControlsMiddleButtonPans() { lineCancelledThenSelect(true, true); }

    @Test
    public void lineWithoutGameControlsNeverLeavesTheTool() {
        lineCancelledThenSelect(false, false);
        lineCancelledThenSelect(false, true);
    }

    @Test
    public void curveStartNodeIsCancelledBeforeReturningToSelect() {
        for (boolean middle : new boolean[]{false, true}) {
            use("BezierCurveButton", true, middle);
            leftClick(a);
            rightClickOffNodes();
            assertEquals("the first right click cancels the curve's start node", "BezierCurveButton", currentTool());
            rightClickOffNodes();
            assertEquals("MultiSelectButton", currentTool());
        }
    }

    @Test
    public void aToolWhoseSelectionIsItsInputClearsItFirst() {
        for (boolean middle : new boolean[]{false, true}) {
            use("HorizontalAlignButton", true, middle);
            MultiSelectManager.addToMultiSelectList(a);
            rightClickOffNodes();
            assertTrue("the first right click clears the selection", MultiSelectManager.multiSelectList.isEmpty());
            assertEquals("HorizontalAlignButton", currentTool());
            rightClickOffNodes();
            assertEquals("MultiSelectButton", currentTool());
        }
    }

    @Test
    public void cutFlipAndCycleReturnAtOnceAndKeepTheirSelection() {
        for (String id : new String[]{"CutLinkButton", "FlipDirectionButton", "CycleConnectionTypeButton"}) {
            for (boolean middle : new boolean[]{false, true}) {
                use(id, true, middle);
                MultiSelectManager.clearMultiSelection();
                MultiSelectManager.addToMultiSelectList(a);
                rightClickOffNodes();
                assertEquals(id, "MultiSelectButton", currentTool());
                assertTrue(id + " keeps the selection", MultiSelectManager.multiSelectList.contains(a));
            }
        }
    }

    @Test
    public void anIdleToolReturnsAtOnce() {
        for (boolean middle : new boolean[]{false, true}) {
            use("NormalConnectionButton", true, middle);
            rightClickOffNodes();
            assertEquals("MultiSelectButton", currentTool());
        }
    }
}
