package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.RoadNetwork.LinkKinds;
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
import java.util.*;
import java.util.List;

import static org.junit.Assert.*;

/**
 * A double-click on a node with Select selects its path; a double-click on a link with Link gives
 * the whole path the Tool panel's type, as one undo step.
 */
public class PathDoubleClickTest {

    static final double SCALE = 0.2;

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap;
    private LinkType savedType;
    private double savedSpacing;
    private MouseListener mouse;
    // J1 - a - b - c - J2, each junction with two more roads; J2 - d - e is one of them
    private MapNode j1, a, b, c, j2, d, e, f, g;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedType = ToolSettings.getLinkType();
        savedSpacing = ToolSettings.getSpacing();
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bNodeSnapEnabled = false;
        ToolSettings.setSpacing(NodeSpacing.MAX);
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.zoomLevel = 4 / SCALE;
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        mouse = new MouseListener();
        j1 = node(1, -40, 0);
        a = node(2, -20, 0);
        b = node(3, 0, 0);
        c = node(4, 20, 0);
        j2 = node(5, 40, 0);
        d = node(6, 40, 20);
        e = node(7, 40, 40);
        f = node(8, -40, 20);
        g = node(9, -40, -20);
        oneWay(j1, a, b, c, j2, d, e);
        oneWay(f, j1, g);
        oneWay(j2, node(10, 60, 0));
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
        ToolSettings.setLinkType(savedType);
        ToolSettings.setSpacing(savedSpacing);
        ConnectionSelectBaseButton.connectionsList.clear();
    }

    private static MapNode node(int id, double x, double z) {
        MapNode n = new MapNode(id, x * SCALE, 0, z * SCALE, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    private static void oneWay(MapNode... chain) {
        for (int i = 0; i + 1 < chain.length; i++) LinkKinds.set(chain[i], chain[i + 1], LinkType.ONE_WAY);
    }

    private static void use(String id) {
        BaseButton tool = SharedToolbar.byId(id);
        tool.getButton().setEnabled(true);
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
    }

    private void press(Point p, int count, int extraMask) {
        Component comp = AutoDriveEditor.getMapPanel();
        int mask = InputEvent.BUTTON1_DOWN_MASK | extraMask;
        mouse.mouseMoved(new MouseEvent(comp, MouseEvent.MOUSE_MOVED, 0, extraMask, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(comp, MouseEvent.MOUSE_PRESSED, 0, mask, p.x, p.y, count, false, MouseEvent.BUTTON1));
        mouse.mouseReleased(new MouseEvent(comp, MouseEvent.MOUSE_RELEASED, 0, extraMask, p.x, p.y, count, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(comp, MouseEvent.MOUSE_CLICKED, 0, extraMask, p.x, p.y, count, false, MouseEvent.BUTTON1));
    }

    private static Point at(double x, double z) { return MapPanel.worldPosToScreenPos(x * SCALE, z * SCALE); }

    private static Point at(MapNode n) { return at(n.x / SCALE, n.z / SCALE); }

    private void click(Point p) { press(p, 1, 0); }

    private void doubleClick(Point p, int extraMask) {
        press(p, 1, extraMask);
        press(p, 2, extraMask);
    }

    private static Set<MapNode> selection() { return new HashSet<>(MultiSelectManager.multiSelectList); }

    private static Set<MapNode> set(MapNode... n) { return new HashSet<>(Arrays.asList(n)); }

    //
    // Select
    //

    @Test
    public void doubleClickOnANodeSelectsItsPathWithoutTheJunctions() {
        use("MultiSelectButton");
        doubleClick(at(b), 0);
        assertEquals(set(a, b, c), selection());
    }

    @Test
    public void doubleClickReplacesTheSelectionAndShiftAddsToIt() {
        use("MultiSelectButton");
        click(at(f));
        doubleClick(at(b), 0);
        assertEquals("a plain double-click replaces the selection", set(a, b, c), selection());
        doubleClick(at(e), InputEvent.SHIFT_DOWN_MASK);
        assertEquals("Shift + double-click adds the path, its dead end included", set(a, b, c, d, e), selection());
    }

    @Test
    public void aSingleClickStillTogglesOneNode() {
        use("MultiSelectButton");
        click(at(b));
        assertEquals(set(b), selection());
        click(at(c));
        assertEquals(set(b, c), selection());
        click(at(b));
        assertEquals(set(c), selection());
    }

    //
    // Link
    //

    @Test
    public void doubleClickOnALinkRetypesItsPathAndTheLinksToItsJunctionsAsOneUndoStep() {
        use("LinkButton");
        ToolSettings.setLinkType(LinkType.TWO_WAY);
        doubleClick(at(10, 0), 0);
        for (MapNode[] link : new MapNode[][]{{j1, a}, {a, b}, {b, c}, {c, j2}}) {
            assertEquals(link[0].id + "-" + link[1].id, LinkType.TWO_WAY, LinkKinds.kindOf(link[0], link[1]));
        }
        assertEquals("the other roads keep their type", LinkType.ONE_WAY, LinkKinds.kindOf(j2, d));
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(f, j1));
        AutoDriveEditor.changeManager.undo();
        for (MapNode[] link : new MapNode[][]{{j1, a}, {a, b}, {b, c}, {c, j2}}) {
            assertEquals(link[0].id + "-" + link[1].id, LinkType.ONE_WAY, LinkKinds.kindOf(link[0], link[1]));
        }
        assertFalse("one undo step", AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void doubleClickMakingAPathOneWayKeepsItsDirectionsConsistent() {
        for (MapNode[] link : new MapNode[][]{{j1, a}, {a, b}, {b, c}, {c, j2}}) LinkKinds.set(link[0], link[1], LinkType.TWO_WAY);
        use("LinkButton");
        ToolSettings.setLinkType(LinkType.ONE_WAY);
        // nearer c: the clicked link points to c, and so does the whole path
        doubleClick(at(15, 0), 0);
        for (MapNode[] link : new MapNode[][]{{j1, a}, {a, b}, {b, c}, {c, j2}}) {
            assertEquals(link[0].id + "-" + link[1].id, LinkType.ONE_WAY, LinkKinds.kindOf(link[0], link[1]));
        }
    }

    @Test
    public void aSingleClickOnALinkStillRetypesThatLinkOnly() {
        use("LinkButton");
        ToolSettings.setLinkType(LinkType.TWO_WAY);
        click(at(10, 0));
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(b, c));
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, b));
        assertFalse(LinkButton.isDrawing());
    }

    //
    // Controls
    //

    private static GestureRow row(List<GestureRow> rows, GestureRow.Mouse m, String... keys) {
        for (GestureRow r : rows) if (r.mouse == m && r.keys.equals(Arrays.asList(keys))) return r;
        return null;
    }

    @Test
    public void theControlsListTheDoubleClicks() {
        ToolControls select = SharedToolbar.byId("MultiSelectButton").controls();
        for (String state : new String[]{MultiSelectButton.STATE_EMPTY, MultiSelectButton.STATE_SELECTED}) {
            assertNotNull(state, row(select.availableIn(state), GestureRow.Mouse.LEFT_DOUBLE_CLICK));
            assertNotNull(state, row(select.availableIn(state), GestureRow.Mouse.LEFT_DOUBLE_CLICK, "Shift"));
        }
        ToolControls link = SharedToolbar.byId("LinkButton").controls();
        assertNotNull(row(link.availableIn(LinkButton.STATE_IDLE), GestureRow.Mouse.LEFT_DOUBLE_CLICK));
        assertNotNull(row(link.availableIn(LinkButton.STATE_PENDING), GestureRow.Mouse.LEFT_DOUBLE_CLICK));
        assertNull("not while a path is drawn", row(link.availableIn(LinkButton.STATE_DRAWING), GestureRow.Mouse.LEFT_DOUBLE_CLICK));
    }
}
