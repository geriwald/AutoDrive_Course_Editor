package AutoDriveEditor.GUI;

import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.Classes.Util_Classes.TargetSpeed;
import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.Curves.CurveSpacing;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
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
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;

import static org.junit.Assert.*;

/** Pending paths share one edit mode, straight and curved alike (spec 3.5, AC6, AC7). */
public class PendingPathsTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap;
    private LinkType savedType;
    private ToolSettings.Shape savedShape;
    private int savedControlPoints;
    private double savedSpacing;
    private int savedTargetSpeed;
    private LinkButton tool;
    private MouseListener mouse;
    private MapNode a, b;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedType = ToolSettings.getLinkType();
        savedShape = ToolSettings.getShape();
        savedControlPoints = EditorXML.curveControlPointDefault;
        ToolSettings.setShape(ToolSettings.Shape.STRAIGHT);
        savedSpacing = ToolSettings.getSpacing();
        savedTargetSpeed = ToolSettings.getTargetSpeed();
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bNodeSnapEnabled = false;
        ToolSettings.setSpacing(NodeSpacing.MAX);
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        // node spacing is at most 12 m: the scene is drawn small (world = test units x SCALE) and seen
        // closer, so a link between two test nodes stays shorter than the spacing and the screen is as before
        MapPanel.zoomLevel = 4 / SCALE;
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        mouse = new MouseListener();
        a = node(1, -20, 0);
        b = node(2, 20, 0);
        tool = (LinkButton) SharedToolbar.byId("LinkButton");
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
        ToolSettings.setTargetSpeed(savedTargetSpeed);
        ConnectionSelectBaseButton.connectionsList.clear();
    }

    static final double SCALE = 0.2;

    private static MapNode node(int id, double x, double z) {
        MapNode n = new MapNode(id, x * SCALE, 0, z * SCALE, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    private void click(Point p, int button, int mask) {
        Component c = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, mask, p.x, p.y, 1, false, button));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, button));
        mouse.mouseClicked(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, p.x, p.y, 1, false, button));
    }

    private void leftClick(MapNode n) { leftClickAt(n.x / SCALE, n.z / SCALE); }

    private void leftClickAt(double x, double z) {
        click(MapPanel.worldPosToScreenPos(x * SCALE, z * SCALE), MouseEvent.BUTTON1, InputEvent.BUTTON1_DOWN_MASK);
    }

    private void rightClickAt(double x, double z) {
        click(MapPanel.worldPosToScreenPos(x * SCALE, z * SCALE), MouseEvent.BUTTON3, InputEvent.BUTTON3_DOWN_MASK);
    }

    private MapNode c() { return node(3, 0, 40); }

    @Test
    public void switchingTheShapeTurnsEveryPendingPathIntoACurveAndBack() {
        leftClick(a);
        leftClick(b);
        assertFalse(LinkButton.pendingPaths().get(0).isCurve());
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        assertTrue(LinkButton.pendingPaths().get(0).isCurve());
        ToolSettings.setShape(ToolSettings.Shape.STRAIGHT);
        assertFalse(LinkButton.pendingPaths().get(0).isCurve());
    }

    @Test
    public void startingALinkAsACurveTurnsThePendingStraightOnesIntoCurves() {
        MapNode c = c();
        leftClick(a);
        leftClick(b);
        Action bKey = AutoDriveEditor.getMapPanel().getActionMap().get(ShortcutID.BEZIER_CURVE_SHORTCUT);
        bKey.actionPerformed(null);
        assertEquals(ToolSettings.Shape.CURVE, ToolSettings.getShape());
        // links are continuous: the second one already starts at b
        leftClick(c);
        assertEquals(2, LinkButton.pendingCount());
        for (PendingPath l : LinkButton.pendingPaths()) assertTrue(l.isCurve());
    }

    @Test
    public void movedHandlesComeBackWhenTheLinkIsACurveAgain() {
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        leftClick(a);
        leftClick(b);
        // drop the next link, started at b, to shape the pending one
        assertTrue(LinkButton.escape());
        PendingPath link = LinkButton.pendingPaths().get(0);
        MapNode handle = link.getCurve().getActiveControlPoints().get(0);
        Point grab = MapPanel.worldPosToScreenPos(handle.x, handle.z);
        Point drop = new Point(grab.x + 20, grab.y + 30);
        drag(grab, drop);
        double movedX = handle.x, movedZ = handle.z;
        assertNotEquals(MapPanel.screenPosToWorldPos(grab.x, grab.y).getX(), movedX, 0.5);
        assertEquals("a handle drag starts no link", 1, LinkButton.pendingCount());
        assertFalse(LinkButton.isDrawing());
        ToolSettings.setShape(ToolSettings.Shape.STRAIGHT);
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        MapNode back = link.getCurve().getActiveControlPoints().get(0);
        assertEquals(movedX, back.x, 1e-6);
        assertEquals(movedZ, back.z, 1e-6);
    }

    @Test
    public void aDraggedHandleStaysUnderTheMouseAndIsTheBezierControlPoint() {
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        leftClick(a);
        leftClick(b);
        assertTrue(LinkButton.escape());
        PendingPath link = LinkButton.pendingPaths().get(0);
        MapNode handle = link.getCurve().getActiveControlPoints().get(0);
        Point centre = MapPanel.worldPosToScreenPos(handle.x, handle.z);
        // grabbed off its centre: the offset is kept all along the drag
        Point grab = new Point(centre.x + 2, centre.y - 1);
        Point drop = new Point(grab.x + 200, grab.y + 120);
        drag(grab, drop);
        Point after = MapPanel.worldPosToScreenPos(handle.x, handle.z);
        assertEquals(centre.x + 200, after.x, 1);
        assertEquals(centre.y + 120, after.y, 1);
        // the curve is the Bézier of start, the handle shown and end
        java.util.List<Point2D> controls = Arrays.asList(link.getCurve().getStartNode().getWorldPosition2D(),
                handle.getWorldPosition2D(), link.getCurve().getEndNode().getWorldPosition2D());
        for (Point2D p : link.intermediates(0.5)) {
            double best = Double.MAX_VALUE;
            for (int i = 0; i <= 20000; i++) {
                best = Math.min(best, p.distance(CurveSpacing.bezierPoint(controls, i / 20000.0)));
            }
            assertEquals("node " + p + " is off the Bézier of the handle", 0, best, 0.002);
        }
    }

    @Test
    public void resetCurvePutsEveryPendingCurveBackAsOneChange() {
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        leftClick(a);
        leftClick(b);
        leftClick(c());
        assertTrue(LinkButton.escape());
        java.util.List<java.util.List<Point2D>> defaults = new ArrayList<>();
        for (PendingPath l : LinkButton.pendingPaths()) defaults.add(l.getCurve().getHandlePositions());
        for (PendingPath l : LinkButton.pendingPaths()) {
            MapNode h = l.getCurve().getActiveControlPoints().get(0);
            Point grab = MapPanel.worldPosToScreenPos(h.x, h.z);
            drag(grab, new Point(grab.x + 60, grab.y - 40));
        }
        int[] changes = {0};
        Runnable count = () -> changes[0]++;
        LinkButton.addPendingListener(count);
        try {
            LinkButton.resetPending();
        } finally {
            LinkButton.removePendingListener(count);
        }
        assertEquals("one change for every pending curve", 1, changes[0]);
        for (int i = 0; i < defaults.size(); i++) {
            assertEquals(defaults.get(i), LinkButton.pendingPaths().get(i).getCurve().getHandlePositions());
        }
    }

    private void drag(Point from, Point to) {
        Component comp = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(comp, MouseEvent.MOUSE_MOVED, 0, 0, from.x, from.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(comp, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, from.x, from.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseDragged(new MouseEvent(comp, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK, (from.x + to.x) / 2, (from.y + to.y) / 2, 0, false, MouseEvent.NOBUTTON));
        mouse.mouseDragged(new MouseEvent(comp, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK, to.x, to.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mouseReleased(new MouseEvent(comp, MouseEvent.MOUSE_RELEASED, 0, 0, to.x, to.y, 1, false, MouseEvent.BUTTON1));
    }

    @Test
    public void aPendingCurveIsSpacedSoThatAutoDriveDoesNotSlowDownOnIt() {
        ToolSettings.setSpacing(NodeSpacing.MAX);
        ToolSettings.setTargetSpeed(TargetSpeed.NO_LIMIT);
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        leftClick(a);
        leftClick(b);
        assertTrue(LinkButton.escape());
        PendingPath link = LinkButton.pendingPaths().get(0);
        link.getCurve().refreshPreview();
        double[] turns = link.getCurve().getTurnDegrees();
        assertEquals("start, intermediates, end", link.intermediates(NodeSpacing.MAX).size() + 2, turns.length);
        assertTrue(turns.length > 4);
        // the speed feedback measures the refined nodes: none of them slows AutoDrive down
        for (int i = 1; i + 1 < turns.length; i++) assertTrue("node " + i + ": " + turns[i], turns[i] < 5);
    }

    @Test
    public void aPendingCurveIsSpacedForTheTargetSpeed() {
        ToolSettings.setSpacing(NodeSpacing.MAX);
        ToolSettings.setTargetSpeed(50);
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        leftClick(a);
        leftClick(b);
        assertTrue(LinkButton.escape());
        PendingPath link = LinkButton.pendingPaths().get(0);
        link.getCurve().refreshPreview();
        double[] turns = link.getCurve().getTurnDegrees();
        assertEquals("start, intermediates, end", link.intermediates(NodeSpacing.MAX).size() + 2, turns.length);
        assertTrue(turns.length > 4);
        // AutoDrive drives every node at 50 km/h or faster
        double limit = TargetSpeed.maxTurnDegrees(50);
        for (int i = 1; i + 1 < turns.length; i++) assertTrue("node " + i + ": " + turns[i], turns[i] < limit);
    }

    @Test
    public void aCurveIsAppliedAlongItsCurveAsOneUndoStepTogetherWithAStraightLink() {
        MapNode c = c();
        ToolSettings.setSpacing(5);
        leftClick(a);
        leftClick(b);
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        leftClick(c);
        // the straight link between a and b became a curve too
        int expected = 0;
        for (PendingPath l : LinkButton.pendingPaths()) {
            assertTrue(l.isCurve());
            expected += l.intermediates(5).size();
        }
        assertTrue(expected > 0);
        LinkButton.applyPending();
        assertEquals(3 + expected, RoadMap.networkNodesList.size());
        AutoDriveEditor.changeManager.undo();
        assertEquals(3, RoadMap.networkNodesList.size());
        assertTrue(a.outgoing.isEmpty() && b.outgoing.isEmpty());
    }

    @Test
    public void theControlPointCountChangesEveryPendingCurve() {
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        leftClick(a);
        leftClick(b);
        LinkButton.setControlPoints(3);
        assertEquals(3, LinkButton.pendingPaths().get(0).getCurve().getActiveControlPoints().size());
        assertEquals(3, EditorXML.curveControlPointDefault);
    }

    @Test
    public void reverseDirectionReversesEveryPendingPath() {
        MapNode c = c();
        leftClick(a);
        leftClick(b);
        leftClick(c);
        LinkButton.reversePending();
        LinkButton.applyPending();
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(b, a));
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(c, b));
    }

    @Test
    public void undoDoesNothingWhileLinksArePending() {
        LinkKinds.set(a, b, LinkType.TWO_WAY);
        leftClickAt(15, 0);
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, b));
        MapNode c = c();
        leftClick(a);
        leftClick(c);
        AutoDriveEditor.changeManager.undo();
        assertEquals("the retype is not undone", LinkType.ONE_WAY, LinkKinds.kindOf(a, b));
        assertEquals(1, LinkButton.pendingCount());
        assertTrue(TextPanel.getMessage(), TextPanel.getMessage().contains("pending"));
        LinkButton.cancelPending();
        AutoDriveEditor.changeManager.undo();
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(a, b));
    }

    @Test
    public void theBKeyPutsTheToolInCurveShapeAndThenCyclesTheTypeAndLGoesBackToStraight() {
        AutoDriveEditor.buttonManager.deSelectAll();
        ToolSettings.setLinkType(LinkType.ONE_WAY);
        Action bKey = AutoDriveEditor.getMapPanel().getActionMap().get(ShortcutID.BEZIER_CURVE_SHORTCUT);
        Action lKey = AutoDriveEditor.getMapPanel().getActionMap().get(ShortcutID.NEW_LINEAR_LINE_SHORTCUT);
        bKey.actionPerformed(null);
        assertSame(tool, AutoDriveEditor.buttonManager.getCurrentButton());
        assertEquals(ToolSettings.Shape.CURVE, ToolSettings.getShape());
        assertEquals(LinkType.ONE_WAY, ToolSettings.getLinkType());
        bKey.actionPerformed(null);
        assertEquals(LinkType.TWO_WAY, ToolSettings.getLinkType());
        lKey.actionPerformed(null);
        assertEquals(ToolSettings.Shape.STRAIGHT, ToolSettings.getShape());
        assertEquals(LinkType.TWO_WAY, ToolSettings.getLinkType());
    }

    @Test
    public void thePageShowsTheShapeAndTheCurveSectionOnlyForCurves() {
        JComponent page = tool.createToolOptions();
        JComponent curveSection = (JComponent) page.getClientProperty("curveSection");
        assertNotNull(curveSection);
        ToolSettings.setShape(ToolSettings.Shape.STRAIGHT);
        assertFalse(curveSection.isVisible());
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        assertTrue(curveSection.isVisible());
        assertNotNull(page.getClientProperty("reverseButton"));
    }

    @Test
    public void resetCurveSitsNextToFlipDirectionForCurvesOnly() {
        JComponent page = tool.createToolOptions();
        JButton reset = (JButton) page.getClientProperty("resetButton");
        assertEquals("Reset curve", reset.getText());
        JButton flip = (JButton) page.getClientProperty("reverseButton");
        assertSame("next to Flip direction", flip.getParent(), reset.getParent());
        ToolSettings.setShape(ToolSettings.Shape.STRAIGHT);
        assertFalse(reset.isVisible());
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        assertTrue(reset.isVisible());
        leftClick(a);
        leftClick(b);
        assertTrue(LinkButton.escape());
        MapNode h = LinkButton.pendingPaths().get(0).getCurve().getActiveControlPoints().get(0);
        java.util.List<Point2D> defaults = LinkButton.pendingPaths().get(0).getCurve().getHandlePositions();
        Point grab = MapPanel.worldPosToScreenPos(h.x, h.z);
        drag(grab, new Point(grab.x + 50, grab.y + 50));
        assertNotEquals(defaults, LinkButton.pendingPaths().get(0).getCurve().getHandlePositions());
        reset.doClick();
        assertEquals(defaults, LinkButton.pendingPaths().get(0).getCurve().getHandlePositions());
    }

    @Test
    public void aCurveEndsOnANewNodeAtThePointerWithAPlainClick() {
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        leftClick(a);
        leftClickAt(-20, 30);
        assertTrue(LinkButton.pendingPaths().get(0).isCurve());
        assertTrue(LinkButton.pendingPaths().get(0).getEnd().isNew());
        LinkButton.cancelPending();
        assertEquals("a cancelled curve leaves no node", 2, RoadMap.networkNodesList.size());
    }

    @Test
    public void aRightDragAlsoMovesAPendingHandle() {
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        leftClick(a);
        leftClick(b);
        MapNode handle = LinkButton.pendingPaths().get(0).getCurve().getActiveControlPoints().get(0);
        double x = handle.x;
        Point grab = MapPanel.worldPosToScreenPos(handle.x, handle.z);
        Component comp = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(comp, MouseEvent.MOUSE_MOVED, 0, 0, grab.x, grab.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(comp, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON3_DOWN_MASK, grab.x, grab.y, 1, false, MouseEvent.BUTTON3));
        mouse.mouseDragged(new MouseEvent(comp, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON3_DOWN_MASK, grab.x + 15, grab.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mouseDragged(new MouseEvent(comp, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON3_DOWN_MASK, grab.x + 30, grab.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mouseReleased(new MouseEvent(comp, MouseEvent.MOUSE_RELEASED, 0, 0, grab.x + 30, grab.y, 1, false, MouseEvent.BUTTON3));
        assertTrue(handle.x > x + 1);
        assertEquals("the right drag dropped nothing", 1, LinkButton.pendingCount());
    }
}
