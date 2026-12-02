package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.NodeDragMover;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

/** Spec 2026-12-01-tool-panel-redesign, section 2026-12-02: drop a dragged node on another to merge them. */
public class DragNodeMergeTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap, savedMiddle;
    private MouseListener mouse;
    // a -> b, c -> a, a -> d; c and d are elsewhere
    private MapNode a, b, c, d;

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
        b = new MapNode(2, 20, 5, 0, MapNode.NODE_FLAG_REGULAR, false);
        c = new MapNode(3, -20, 0, 30, MapNode.NODE_FLAG_REGULAR, false);
        d = new MapNode(4, -20, 0, -30, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.addAll(Arrays.asList(a, b, c, d));
        link(a, b);
        link(c, a);
        link(a, d);
        AutoDriveEditor.buttonManager.enableAllButtons();
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("MultiSelectButton").buttonNode);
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

    private static void link(MapNode from, MapNode to) {
        from.outgoing.add(to);
        to.incoming.add(from);
    }

    private static Point at(MapNode n) { return MapPanel.worldPosToScreenPos(n.x, n.z); }

    private void press(Point p) {
        Component comp = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(comp, MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(comp, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON3_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON3));
    }

    private void drag(Point p, int modifiers) {
        mouse.mouseDragged(new MouseEvent(AutoDriveEditor.getMapPanel(), MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON3_DOWN_MASK | modifiers, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
    }

    private void release(Point p, int modifiers) {
        mouse.mouseReleased(new MouseEvent(AutoDriveEditor.getMapPanel(), MouseEvent.MOUSE_RELEASED, 0, modifiers, p.x, p.y, 1, false, MouseEvent.BUTTON3));
    }

    /** Drags a by steps to the point, without releasing. */
    private void dragATo(Point to, int modifiers) {
        Point from = at(a);
        press(from);
        drag(new Point((from.x + to.x) / 2, from.y + 8), modifiers);
        drag(to, modifiers);
    }

    private static NodeDragMover mover() { return AutoDriveEditor.nodeDragMover; }

    @Test
    public void theFeedbackShowsWithinTheHitRadiusAndGoesAwayOutsideIt() {
        Point target = at(b);
        dragATo(new Point(target.x + 3, target.y - 2), 0);
        assertSame("near b, the drop would merge into b", b, mover().getMergeTarget());
        assertNull(mover().getMergeRefusalKey());
        drag(new Point(target.x + 60, target.y + 40), 0);
        assertNull("away from b, the drag goes on normally", mover().getMergeTarget());
        release(new Point(target.x + 60, target.y + 40), 0);
        assertEquals("a plain move", 4, RoadMap.networkNodesList.size());
    }

    @Test
    public void releasingOnTheTargetMergesAndReattachesTheLinks() {
        double bx = b.x, by = b.y, bz = b.z;
        Point target = at(b);
        dragATo(target, 0);
        release(target, 0);
        assertNull("the feedback ends with the drop", mover().getMergeTarget());
        assertFalse(RoadMap.networkNodesList.contains(a));
        assertEquals(Arrays.asList(b, c, d), RoadMap.networkNodesList);
        assertEquals("b keeps its place", bx, b.x, 0);
        assertEquals(by, b.y, 0);
        assertEquals(bz, b.z, 0);
        assertTrue("c -> a becomes c -> b", c.outgoing.contains(b) && b.incoming.contains(c));
        assertTrue("a -> d becomes b -> d", b.outgoing.contains(d) && d.incoming.contains(b));
        assertFalse("the link between them is gone", b.outgoing.contains(b) || b.incoming.contains(b));
        assertFalse(c.outgoing.contains(a) || d.incoming.contains(a));
        assertTrue(AutoDriveEditor.changeManager.canUndo());
        AutoDriveEditor.changeManager.undo();
        assertFalse("one undo step", AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void oneUndoRestoresBothNodesAndEveryLinkExactly() {
        double ax = a.x, ay = a.y, az = a.z;
        List<MapNode> network = new ArrayList<>(RoadMap.networkNodesList);
        Point target = at(b);
        dragATo(target, 0);
        release(target, 0);
        AutoDriveEditor.changeManager.undo();
        assertEquals(network, RoadMap.networkNodesList);
        assertEquals("a is back where the drag started", ax, a.x, 0);
        assertEquals(ay, a.y, 0);
        assertEquals(az, a.z, 0);
        assertEquals(1, a.id);
        assertEquals(2, b.id);
        assertEquals(Arrays.asList(b, d), a.outgoing);
        assertEquals(Arrays.asList(c), a.incoming);
        assertEquals(Arrays.asList(a), b.incoming);
        assertTrue(b.outgoing.isEmpty());
        assertEquals(Arrays.asList(a), c.outgoing);
        assertEquals(Arrays.asList(a), d.incoming);
        AutoDriveEditor.changeManager.redo();
        assertEquals(Arrays.asList(b, c, d), RoadMap.networkNodesList);
    }

    @Test
    public void twoDestinationsAreRefusedAndTheNodeGoesBack() {
        a.createMapMarker("Farm", "All");
        b.createMapMarker("Silo", "All");
        double ax = a.x, az = a.z;
        Point target = at(b);
        dragATo(target, 0);
        assertSame(b, mover().getMergeTarget());
        assertNotNull("the label says why it cannot merge", mover().getMergeRefusalKey());
        release(target, 0);
        assertEquals(4, RoadMap.networkNodesList.size());
        assertEquals("the move is cancelled", ax, a.x, 0);
        assertEquals(az, a.z, 0);
        assertFalse("nothing to undo", AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void altKeepsTheNodeFree() {
        Point target = at(b);
        dragATo(target, InputEvent.ALT_DOWN_MASK);
        assertNull(mover().getMergeTarget());
        release(target, InputEvent.ALT_DOWN_MASK);
        assertEquals("a plain move onto b", 4, RoadMap.networkNodesList.size());
        assertEquals(b.x, a.x, 0.5);
    }

    @Test
    public void aDestinationDroppedOnAPlainNodeIsKeptAtThePlainNodesPlace() {
        a.createMapMarker("Farm", "All");
        double bx = b.x, bz = b.z;
        Point target = at(b);
        dragATo(target, 0);
        assertNull(mover().getMergeRefusalKey());
        release(target, 0);
        assertEquals("the destination is not lost", Arrays.asList(a, c, d), RoadMap.networkNodesList);
        assertEquals(bx, a.x, 0);
        assertEquals(bz, a.z, 0);
        AutoDriveEditor.changeManager.undo();
        assertEquals(4, RoadMap.networkNodesList.size());
        assertEquals(-20, a.x, 0);
    }

    @Test
    public void aSelectionDragShowsNoMergeFeedback() {
        MultiSelectManager.addToMultiSelectList(a);
        MultiSelectManager.addToMultiSelectList(c);
        Point target = at(b);
        dragATo(target, 0);
        assertNull(mover().getMergeTarget());
        release(target, 0);
        assertEquals(4, RoadMap.networkNodesList.size());
    }
}
