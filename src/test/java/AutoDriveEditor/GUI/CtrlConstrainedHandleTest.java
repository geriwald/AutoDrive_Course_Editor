package AutoDriveEditor.GUI;

import AutoDriveEditor.Classes.Curves.BezierCurve;
import AutoDriveEditor.Classes.Curves.CurveSpacing;
import AutoDriveEditor.Classes.Curves.HandleConstraint;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.Classes.Links.PendingPathSet;
import AutoDriveEditor.Listeners.ConstrainedHandleDrag;
import AutoDriveEditor.Listeners.ControlPointDragger;
import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Ctrl-dragging a pending curve's handle keeps the curve tangent to the road at the handle's end.
 */
public class CtrlConstrainedHandleTest {

    private int savedControlPoints;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedControlPoints = EditorXML.curveControlPointDefault;
    }

    @After
    public void tearDown() {
        EditorXML.curveControlPointDefault = savedControlPoints;
    }

    private static MapNode node(int id, double x, double z) {
        return new MapNode(id, x, 0, z, MapNode.NODE_FLAG_REGULAR, false);
    }

    private static void link(MapNode from, MapNode to) {
        from.outgoing.add(to);
        to.incoming.add(from);
    }

    private static void curves(int controlPoints, PendingPath path) {
        EditorXML.curveControlPointDefault = controlPoints;
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, controlPoints);
        set.add(path);
    }

    // A ends a road heading +x; B is a new node at (40, 30), free
    private static PendingPath roadThenFree() {
        MapNode a = node(11, 0, 0);
        link(node(12, -20, 0), a);
        return new PendingPath(LinkEnd.at(a), LinkEnd.newAt(40, 30));
    }

    // the drag as the dragger does it: the handle goes where the drag state says
    private static void ctrlDrag(BezierCurve curve, MapNode handle, double mouseX, double mouseZ) {
        ConstrainedHandleDrag drag = new ConstrainedHandleDrag(handle.getWorldPosition2D(), handle.getWorldPosition2D());
        Point2D target = drag.next(new Point2D.Double(mouseX, mouseZ), true,
                d -> ControlPointDragger.constrain(curve, handle, d, 1), handle.getWorldPosition2D());
        curve.dragControlPoint(handle, target.getX() - handle.x, target.getY() - handle.z, 0, 0);
    }

    private static List<Point2D> controls(BezierCurve curve) {
        List<Point2D> controls = new ArrayList<>();
        controls.add(curve.getStartNode().getWorldPosition2D());
        for (MapNode h : curve.getActiveControlPoints()) controls.add(h.getWorldPosition2D());
        controls.add(curve.getEndNode().getWorldPosition2D());
        return controls;
    }

    @Test
    public void afterACtrlDragTheCurveLeavesTheStartAlongTheRoad() {
        PendingPath path = roadThenFree();
        curves(2, path);
        BezierCurve curve = path.getCurve();
        MapNode first = curve.getActiveControlPoints().get(0);
        ctrlDrag(curve, first, 25, 17);
        assertEquals(25, first.x, 1e-3);
        assertEquals(0, first.z, 1e-3);
        // the curve's direction at A is the road's (+x)
        Point2D near = CurveSpacing.bezierPoint(controls(curve), 1e-4);
        Point2D a = curve.getStartNode().getWorldPosition2D();
        double dx = near.getX() - a.getX(), dz = near.getY() - a.getY();
        assertTrue(dx > 0);
        assertEquals(0, dz / dx, 1e-3);
    }

    @Test
    public void ctrlOnTheHandleOfAFreeEndChangesNothing() {
        PendingPath path = roadThenFree();
        curves(2, path);
        BezierCurve curve = path.getCurve();
        MapNode last = curve.getActiveControlPoints().get(1);
        ctrlDrag(curve, last, 33, 21);
        assertEquals(33, last.x, 1e-3);
        assertEquals(21, last.z, 1e-3);
    }

    @Test
    public void aNewEndInsertedOnALinkFollowsThatLink() {
        MapNode w = node(21, 40, 10), e = node(22, 40, 50);
        link(w, e);
        ConnectionSplitter.Hit hit = ConnectionSplitter.findClosest(java.util.Collections.singletonList(w), 40, 30, 1);
        PendingPath path = new PendingPath(LinkEnd.at(node(23, 0, 0)), LinkEnd.onLink(hit));
        HandleConstraint.Line line = path.outerLine(false);
        assertNotNull(line);
        assertEquals(40, line.origin.getX(), 1e-9);
        assertEquals(30, line.origin.getY(), 1e-9);
        assertEquals(0, line.direction.getX(), 1e-9);
        assertEquals(1, Math.abs(line.direction.getY()), 1e-9);
        assertNull(path.outerLine(true));
    }
}
