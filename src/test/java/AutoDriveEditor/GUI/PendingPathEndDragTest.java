package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.Listeners.ControlPointDragger;
import AutoDriveEditor.Listeners.ControlPointGestures.PressTarget;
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
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.Assert.*;

/**
 * The end points of pending paths move with a left drag (spec 3.5, edge cases): a new end moves,
 * with every pending path that shares it; an existing node's end detaches and the node stays.
 */
public class PendingPathEndDragTest {

    static final double SCALE = PendingPathsTest.SCALE;

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap;
    private LinkType savedType;
    private ToolSettings.Shape savedShape;
    private int savedControlPoints;
    private double savedSpacing;
    private MouseListener mouse;
    private MapNode a, b, c;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedType = ToolSettings.getLinkType();
        savedShape = ToolSettings.getShape();
        savedControlPoints = EditorXML.curveControlPointDefault;
        savedSpacing = ToolSettings.getSpacing();
        ToolSettings.setShape(ToolSettings.Shape.STRAIGHT);
        ToolSettings.setLinkType(LinkType.ONE_WAY);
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
        a = node(1, -20, 0);
        b = node(2, 20, 0);
        c = node(3, 0, 40);
        LinkButton tool = (LinkButton) SharedToolbar.byId("LinkButton");
        tool.getButton().setEnabled(true);
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
    }

    @After
    public void tearDown() {
        LinkButton.cancelPending();
        AutoDriveEditor.buttonManager.deSelectAll();
        SharedToolbar.reset();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        MapPanel.zoomLevel = 1;
        EditorXML.bGridSnapEnabled = savedGrid;
        EditorXML.bNodeSnapEnabled = savedNodeSnap;
        ToolSettings.setLinkType(savedType);
        ToolSettings.setShape(savedShape);
        EditorXML.curveControlPointDefault = savedControlPoints;
        ToolSettings.setSpacing(savedSpacing);
        ConnectionSelectBaseButton.connectionsList.clear();
    }

    private static MapNode node(int id, double x, double z) {
        MapNode n = new MapNode(id, x * SCALE, 0, z * SCALE, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    private static Point at(double x, double z) { return MapPanel.worldPosToScreenPos(x * SCALE, z * SCALE); }

    private static Point at(MapNode n) { return MapPanel.worldPosToScreenPos(n.x, n.z); }

    private Component map() { return AutoDriveEditor.getMapPanel(); }

    private void move(Point p) {
        mouse.mouseMoved(new MouseEvent(map(), MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
    }

    private void press(Point p) {
        move(p);
        mouse.mousePressed(new MouseEvent(map(), MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    private void dragTo(Point p) {
        mouse.mouseDragged(new MouseEvent(map(), MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
    }

    private void release(Point p) {
        mouse.mouseReleased(new MouseEvent(map(), MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(map(), MouseEvent.MOUSE_CLICKED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    private void drag(Point from, Point to) {
        press(from);
        dragTo(new Point((from.x + to.x) / 2, (from.y + to.y) / 2));
        dragTo(to);
        release(to);
    }

    private void click(Point p) {
        press(p);
        release(p);
    }

    private static PendingPath path(int i) { return LinkButton.pendingPaths().get(i); }

    private static void assertAt(LinkEnd end, double x, double z) {
        assertTrue("a new end", end.isNew());
        assertEquals(x * SCALE, end.getX(), 0.05);
        assertEquals(z * SCALE, end.getZ(), 0.05);
    }

    // a -> new node at (-20, 30), the path being drawn from it dropped
    private LinkEnd pendingToNewNode() {
        click(at(a));
        click(at(-20, 30));
        assertTrue(LinkButton.escape());
        assertEquals(1, LinkButton.pendingCount());
        return path(0).getEnd();
    }

    //
    // a new end (PendingNode)
    //

    @Test
    public void aNewEndMovesFreelyAndIsCreatedWhereItWasDropped() {
        pendingToNewNode();
        drag(at(-20, 30), at(10, 45));
        assertEquals(1, LinkButton.pendingCount());
        assertAt(path(0).getEnd(), 10, 45);
        assertFalse("a drag starts no path", LinkButton.isDrawing());
        LinkButton.applyPending();
        MapNode created = a.outgoing.get(0);
        while (!created.outgoing.isEmpty()) created = created.outgoing.get(0);
        assertEquals(10 * SCALE, created.x, 0.05);
        assertEquals(45 * SCALE, created.z, 0.05);
    }

    @Test
    public void everyPendingPathSharingANewEndFollowsIt() {
        click(at(a));
        click(at(-20, 30));
        click(at(b));
        assertTrue(LinkButton.escape());
        assertEquals(2, LinkButton.pendingCount());
        drag(at(-20, 30), at(0, -40));
        assertAt(path(0).getEnd(), 0, -40);
        assertSame("still one shared node", path(0).getEnd(), path(1).getStart());
        int before = RoadMap.networkNodesList.size();
        LinkButton.applyPending();
        int intermediates = 0;
        // one new node for the shared end, whatever the number of intermediates
        MapNode n = a;
        while (!n.outgoing.isEmpty() && n.outgoing.get(0) != b) { n = n.outgoing.get(0); intermediates++; }
        assertEquals(before + intermediates + countIntermediates(n, b), RoadMap.networkNodesList.size());
    }

    // the nodes after `from` up to `to`, not counting `to`
    private static int countIntermediates(MapNode from, MapNode to) {
        int count = 0;
        MapNode n = from.outgoing.get(0);
        while (n != to) { count++; n = n.outgoing.get(0); }
        return count;
    }

    @Test
    public void aNewEndDroppedOnANodeAttachesToIt() {
        pendingToNewNode();
        drag(at(-20, 30), at(c));
        assertTrue(path(0).getEnd().is(c));
        LinkButton.applyPending();
        MapNode n = a;
        while (!n.outgoing.isEmpty()) n = n.outgoing.get(0);
        assertSame("the path ends on c, no extra node", c, n);
    }

    @Test
    public void aNewEndDroppedOnALinkIsInsertedOnItOnApply() {
        MapNode d = node(4, 40, 40);
        LinkKinds.set(c, d, LinkType.ONE_WAY);
        pendingToNewNode();
        drag(at(-20, 30), at(20, 40));
        LinkEnd end = path(0).getEnd();
        assertTrue(end.isNew());
        assertNotNull("on the link c-d", end.getLink());
        LinkButton.applyPending();
        assertFalse("c-d was split", c.outgoing.contains(d));
    }

    @Test
    public void aDraggedNewEndIsPlacedWithTheClickRules() {
        pendingToNewNode();
        EditorXML.bGridSnapEnabled = true;
        Point to = at(11.3, 47.9);
        press(at(-20, 30));
        dragTo(new Point(to.x - 5, to.y));
        mouse.mouseDragged(new MouseEvent(map(), MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK | InputEvent.ALT_DOWN_MASK, to.x, to.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mouseReleased(new MouseEvent(map(), MouseEvent.MOUSE_RELEASED, 0, InputEvent.ALT_DOWN_MASK, to.x, to.y, 1, false, MouseEvent.BUTTON1));
        // grid snapping applies, Alt places freely of the node snapping: the rules of a click
        Point2D placed = new Point2D.Double(path(0).getEnd().getX(), path(0).getEnd().getZ());
        Point2D expected = AddNodeBaseButton.placeNewNode(to.x, to.y, true, false).world;
        assertEquals(expected.getX(), placed.getX(), 1e-9);
        assertEquals(expected.getY(), placed.getY(), 1e-9);
    }

    //
    // an existing node's end
    //

    @Test
    public void draggingAnExistingEndDetachesItAndTheNodeStays() {
        click(at(a));
        click(at(b));
        assertTrue(LinkButton.escape());
        double bx = b.x, bz = b.z;
        drag(at(b), at(20, 40));
        assertAt(path(0).getEnd(), 20, 40);
        assertEquals(bx, b.x, 0);
        assertEquals(bz, b.z, 0);
        LinkButton.applyPending();
        assertTrue("b gets no link", b.incoming.isEmpty() && b.outgoing.isEmpty());
    }

    @Test
    public void anExistingEndDroppedOnAnotherNodeAttachesToIt() {
        click(at(a));
        click(at(b));
        assertTrue(LinkButton.escape());
        drag(at(b), at(c));
        assertTrue(path(0).getEnd().is(c));
        assertEquals(1, LinkButton.pendingCount());
    }

    @Test
    public void droppingAnEndBackOnItsNodeChangesNothing() {
        click(at(a));
        click(at(b));
        assertTrue(LinkButton.escape());
        press(at(b));
        dragTo(at(20, 30));
        assertTrue("detached while dragged", path(0).getEnd().isNew());
        dragTo(at(b));
        release(at(b));
        assertTrue(path(0).getEnd().is(b));
        assertEquals(20 * SCALE, b.x, 0);
    }

    @Test
    public void anEndDroppedOnTheOtherEndOfItsPathDropsThePath() {
        pendingToNewNode();
        drag(at(-20, 30), at(a));
        assertEquals(0, LinkButton.pendingCount());
    }

    @Test
    public void twoPathsThatEndUpBetweenTheSameNodesKeepTheLaterOne() {
        click(at(a));
        click(at(b));
        click(at(c));
        assertTrue(LinkButton.escape());
        // b -> c becomes b -> a: the same pair as a -> b
        drag(at(c), at(a));
        assertEquals(1, LinkButton.pendingCount());
        assertTrue(path(0).getStart().is(b));
        assertTrue(path(0).getEnd().is(a));
    }

    //
    // the path being drawn
    //

    @Test
    public void thePathBeingDrawnFollowsTheEndItStartsFrom() {
        click(at(a));
        click(at(-20, 30));
        assertTrue(LinkButton.isDrawing());
        drag(at(-20, 30), at(0, -40));
        assertTrue("still drawing", LinkButton.isDrawing());
        click(at(c));
        assertEquals(2, LinkButton.pendingCount());
        assertSame(path(0).getEnd(), path(1).getStart());
        assertAt(path(1).getStart(), 0, -40);
    }

    @Test
    public void aClickOnAnEndPointStillStartsAPath() {
        click(at(a));
        click(at(b));
        assertTrue(LinkButton.escape());
        click(at(b));
        assertTrue(LinkButton.isDrawing());
        click(at(c));
        assertEquals(2, LinkButton.pendingCount());
        assertTrue(path(1).getStart().is(b));
    }

    //
    // live preview
    //

    @Test
    public void thePreviewFollowsThePointerDuringTheDrag() {
        pendingToNewNode();
        int[] changes = {0};
        Runnable listener = () -> changes[0]++;
        LinkButton.addPendingListener(listener);
        try {
            press(at(-20, 30));
            dragTo(at(-10, 40));
            dragTo(at(30, 60));
            assertAt(path(0).getEnd(), 30, 60);
            assertTrue("the panel hears every move", changes[0] >= 2);
            List<Point2D> points = path(0).intermediates(1);
            Point2D last = points.get(points.size() - 1);
            assertTrue("the intermediates follow", last.getX() > 20 * SCALE);
            release(at(30, 60));
        } finally {
            LinkButton.removePendingListener(listener);
        }
    }

    @Test
    public void aCurveWithUntouchedHandlesGetsItsDefaultHandlesBack() {
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        pendingToNewNode();
        press(at(-20, 30));
        dragTo(at(10, 40));
        dragTo(at(40, 40));
        assertAt(path(0).getEnd(), 40, 40);
        PendingPath expected = new PendingPath(LinkEnd.at(a), LinkEnd.newAt(path(0).getEnd().getX(), path(0).getEnd().getZ()));
        expected.makeCurve(EditorXML.curveControlPointDefault);
        MapNode got = path(0).getCurve().getActiveControlPoints().get(0);
        MapNode want = expected.getCurve().getActiveControlPoints().get(0);
        assertEquals(want.x, got.x, 1e-6);
        assertEquals(want.z, got.z, 1e-6);
        release(at(40, 40));
    }

    @Test
    public void aCurveDraggedOntoARoadGetsTheTangentControlPointLive() {
        // a on a road going east, c on a road going north: the roads cross at (20, 0)
        MapNode west = node(10, -40, 0), south = node(11, 20, 80), cc = node(12, 20, 40);
        LinkKinds.set(west, a, LinkType.ONE_WAY);
        LinkKinds.set(south, cc, LinkType.ONE_WAY);
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        pendingToNewNode();
        press(at(-20, 30));
        dragTo(at(0, 35));
        dragTo(at(cc));
        assertTrue(path(0).getEnd().is(cc));
        assertNotNull("the tangent rule while dragging", path(0).getCurve().getTangentControlPoint());
        release(at(cc));
        assertNotNull(path(0).getCurve().getTangentControlPoint());
    }

    @Test
    public void aCurveKeepsTheHandlesTheUserMoved() {
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        pendingToNewNode();
        MapNode handle = path(0).getCurve().getActiveControlPoints().get(0);
        Point grab = MapPanel.worldPosToScreenPos(handle.x, handle.z);
        drag(grab, new Point(grab.x + 25, grab.y + 10));
        double hx = path(0).getCurve().getActiveControlPoints().get(0).x;
        double hz = path(0).getCurve().getActiveControlPoints().get(0).z;
        drag(at(-20, 30), at(30, 50));
        assertAt(path(0).getEnd(), 30, 50);
        assertEquals(hx, path(0).getCurve().getActiveControlPoints().get(0).x, 1e-6);
        assertEquals(hz, path(0).getCurve().getActiveControlPoints().get(0).z, 1e-6);
    }

    //
    // hit priority and hover
    //

    @Test
    public void aCurveHandleOnAnEndPointWins() {
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        click(at(a));
        click(at(b));
        assertTrue(LinkButton.escape());
        MapNode handle = path(0).getCurve().getActiveControlPoints().get(0);
        path(0).getCurve().moveControlNodeBy(handle, b.x - handle.x, b.z - handle.z, false);
        assertEquals(PressTarget.CONTROL_POINT, ControlPointDragger.targetAt(at(b).x, at(b).y));
        drag(at(b), at(20, 40));
        assertTrue("the end stays on b", path(0).getEnd().is(b));
        assertTrue("the handle moved", handle.z > b.z + 1);
    }

    @Test
    public void anEndPointIsHitBeforeANodeAndShowsTheHandleHover() {
        click(at(a));
        click(at(b));
        assertTrue(LinkButton.escape());
        assertEquals(PressTarget.PATH_END, ControlPointDragger.targetAt(at(b).x, at(b).y));
        assertEquals(PressTarget.NODE, ControlPointDragger.targetAt(at(c).x, at(c).y));
        move(at(b));
        assertTrue(LinkButton.isActiveEnd(path(0).getEnd()));
        assertFalse(LinkButton.isActiveEnd(path(0).getStart()));
        assertEquals(Cursor.MOVE_CURSOR, map().getCursor().getType());
        move(at(c));
        assertFalse(LinkButton.isActiveEnd(path(0).getEnd()));
        assertEquals(Cursor.DEFAULT_CURSOR, map().getCursor().getType());
    }

    @Test
    public void aRightDragOnAnExistingEndStillMovesTheNode() {
        click(at(a));
        click(at(b));
        assertTrue(LinkButton.escape());
        Point from = at(b), to = new Point(from.x + 30, from.y);
        move(from);
        mouse.mousePressed(new MouseEvent(map(), MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON3_DOWN_MASK, from.x, from.y, 1, false, MouseEvent.BUTTON3));
        mouse.mouseDragged(new MouseEvent(map(), MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON3_DOWN_MASK, from.x + 15, from.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mouseDragged(new MouseEvent(map(), MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON3_DOWN_MASK, to.x, to.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mouseReleased(new MouseEvent(map(), MouseEvent.MOUSE_RELEASED, 0, 0, to.x, to.y, 1, false, MouseEvent.BUTTON3));
        assertTrue("the end still on b", path(0).getEnd().is(b));
    }

    //
    // controls
    //

    @Test
    public void theControlsListTheEndDragWhilePathsArePending() {
        LinkButton tool = (LinkButton) SharedToolbar.byId("LinkButton");
        ToolControls controls = tool.controls();
        GestureRow row = controls.row("controls_link_drag_end");
        assertNotNull(row);
        assertEquals(GestureRow.Mouse.LEFT_DRAG, row.mouse);
        assertTrue(controls.availableIn(LinkButton.STATE_PENDING).contains(row));
        assertTrue("drawing on from a pending path", controls.availableIn(LinkButton.STATE_DRAWING_PENDING).contains(row));
        assertFalse(controls.availableIn(LinkButton.STATE_IDLE).contains(row));
        assertFalse(controls.availableIn(LinkButton.STATE_DRAWING).contains(row));
    }
}
