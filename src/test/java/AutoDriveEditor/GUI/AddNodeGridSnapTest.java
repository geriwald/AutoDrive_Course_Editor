package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

import static org.junit.Assert.*;

/** Grid snapping off: a new node lands at the pointer, whatever a stale Shift flag says. */
public class AddNodeGridSnapTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap, savedShift;
    private float savedSpacingX, savedSpacingY;
    private BaseButton tool;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedShift = MapPanel.bIsShiftPressed;
        savedSpacingX = MapPanel.gridSpacingX;
        savedSpacingY = MapPanel.gridSpacingY;
        EditorXML.bNodeSnapEnabled = false;
        MapPanel.gridSpacingX = 2;
        MapPanel.gridSpacingY = 2;
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.zoomLevel = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        tool = SharedToolbar.byId("AddPrimaryNodeButton");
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
        MapPanel.bIsShiftPressed = savedShift;
        MapPanel.gridSpacingX = savedSpacingX;
        MapPanel.gridSpacingY = savedSpacingY;
    }

    private MapNode clickAt(Point p, int modifiers) {
        Component c = AutoDriveEditor.getMapPanel();
        tool.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, modifiers, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        tool.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, modifiers, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        return RoadMap.networkNodesList.getLast();
    }

    @Test
    public void gridSnapOffPlacesTheNodeAtThePointerEvenWithAStaleShiftFlag() {
        EditorXML.bGridSnapEnabled = false;
        // a Shift key release that the key bindings missed (released with Ctrl held, or focus lost)
        MapPanel.bIsShiftPressed = true;
        Point p = new Point(103, 107);
        Point2D world = MapPanel.screenPosToWorldPos(p.x, p.y);

        MapNode node = clickAt(p, 0);

        assertEquals(world.getX(), node.x, 1e-6);
        assertEquals(world.getY(), node.z, 1e-6);
    }

    @Test
    public void gridSnapOnSnapsAndShiftHeldOnTheClickPlacesFreely() {
        EditorXML.bGridSnapEnabled = true;
        MapPanel.bIsShiftPressed = false;
        Point p = new Point(103, 107);
        Point2D world = MapPanel.screenPosToWorldPos(p.x, p.y);

        MapNode snapped = clickAt(p, 0);
        assertEquals(0, Math.IEEEremainder(snapped.x, 2), 1e-6);

        MapNode free = clickAt(p, InputEvent.SHIFT_DOWN_MASK);
        assertEquals(world.getX(), free.x, 1e-6);
    }
}
