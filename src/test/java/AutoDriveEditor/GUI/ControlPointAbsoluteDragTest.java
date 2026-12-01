package AutoDriveEditor.GUI;

import AutoDriveEditor.Classes.Curves.BezierCurve;
import AutoDriveEditor.Classes.Curves.CurveSpacing;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.Classes.Links.PendingPathSet;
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
 * A dragged handle is the Bézier control point itself: it goes exactly where the mouse takes it,
 * and the curve is always the Bézier of the handles as they are now, whatever the drag history.
 */
public class ControlPointAbsoluteDragTest {

    private static final double SPACING = 2;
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

    private static PendingPathSet curves(int controlPoints, PendingPath... paths) {
        EditorXML.curveControlPointDefault = controlPoints;
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, controlPoints);
        for (PendingPath p : paths) set.add(p);
        return set;
    }

    private static PendingPath free() {
        return new PendingPath(LinkEnd.at(node(1, 0, 0)), LinkEnd.at(node(2, 60, 10)));
    }

    // what the mouse does: the handle goes to the mouse plus the offset at which it was grabbed
    private static void dragTo(BezierCurve curve, MapNode handle, double mouseX, double mouseZ, double offX, double offZ) {
        curve.dragControlPoint(handle, mouseX + offX - handle.x, mouseZ + offZ - handle.z, 0, 0);
    }

    private static List<Point2D> controls(PendingPath path) {
        BezierCurve curve = path.getCurve();
        List<Point2D> controls = new ArrayList<>();
        controls.add(curve.getStartNode().getWorldPosition2D());
        for (MapNode h : curve.getActiveControlPoints()) controls.add(h.getWorldPosition2D());
        controls.add(curve.getEndNode().getWorldPosition2D());
        return controls;
    }

    // every node of the curve lies on the Bézier drawn by the handles shown on the map
    private static void assertOnBezierOfHandles(PendingPath path) {
        List<Point2D> controls = controls(path);
        List<Point2D> nodes = path.intermediates(SPACING);
        assertFalse(nodes.isEmpty());
        for (Point2D p : nodes) {
            double best = Double.MAX_VALUE;
            for (int i = 0; i <= 20000; i++) best = Math.min(best, p.distance(CurveSpacing.bezierPoint(controls, i / 20000.0)));
            assertEquals("node " + p + " is off the Bézier of the handles", 0, best, 0.01);
        }
    }

    private static List<Point2D> handles(PendingPath path) {
        List<Point2D> list = new ArrayList<>();
        for (MapNode h : path.getCurve().getActiveControlPoints()) list.add(h.getWorldPosition2D());
        return list;
    }

    private static void assertSameHandles(List<Point2D> expected, List<Point2D> actual) {
        assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) {
            assertEquals("handle " + i + " x", expected.get(i).getX(), actual.get(i).getX(), 1e-3);
            assertEquals("handle " + i + " z", expected.get(i).getY(), actual.get(i).getY(), 1e-3);
        }
    }

    @Test
    public void aDraggedHandleStaysUnderTheMouseWithItsGrabOffset() {
        PendingPath path = free();
        curves(2, path);
        BezierCurve curve = path.getCurve();
        MapNode handle = curve.getActiveControlPoints().get(0);
        double offX = 0.4, offZ = -0.3;
        double grabX = handle.x - offX, grabZ = handle.z - offZ;
        dragTo(curve, handle, grabX + 7, grabZ - 4, offX, offZ);
        dragTo(curve, handle, grabX + 12, grabZ + 5, offX, offZ);
        assertEquals(grabX + 12 + offX, handle.x, 1e-3);
        assertEquals(grabZ + 5 + offZ, handle.z, 1e-3);
    }

    @Test
    public void theCurveIsTheBezierOfTheHandlesItShows() {
        for (int count = 1; count <= 4; count++) {
            PendingPath path = free();
            curves(count, path);
            BezierCurve curve = path.getCurve();
            for (MapNode handle : curve.getActiveControlPoints()) dragTo(curve, handle, handle.x + 6, handle.z + 9, 0, 0);
            assertOnBezierOfHandles(path);
        }
    }

    @Test
    public void theCurveDoesNotDependOnTheDragHistory() {
        PendingPath direct = free(), wandering = free();
        curves(3, direct);
        curves(3, wandering);
        MapNode d = direct.getCurve().getActiveControlPoints().get(1);
        MapNode w = wandering.getCurve().getActiveControlPoints().get(1);
        double targetX = d.x + 5, targetZ = d.z - 8;
        dragTo(direct.getCurve(), d, targetX, targetZ, 0, 0);
        dragTo(wandering.getCurve(), w, w.x + 40, w.z + 30, 0, 0);
        dragTo(wandering.getCurve(), w, w.x - 70, w.z + 2, 0, 0);
        dragTo(wandering.getCurve(), w, targetX, targetZ, 0, 0);
        assertSameHandles(handles(direct), handles(wandering));
        assertEquals(direct.intermediates(SPACING), wandering.intermediates(SPACING));
        assertOnBezierOfHandles(wandering);
    }

    @Test
    public void theMoveWidgetAndTheDragMoveTheCurveTheSameWay() {
        PendingPath dragged = free(), moved = free();
        curves(2, dragged);
        curves(2, moved);
        MapNode d = dragged.getCurve().getActiveControlPoints().get(0);
        MapNode m = moved.getCurve().getActiveControlPoints().get(0);
        dragTo(dragged.getCurve(), d, d.x + 3, d.z + 4, 0, 0);
        moved.getCurve().moveControlNodeBy(m, 3, 4);
        moved.getCurve().updateCurve();
        assertEquals(dragged.intermediates(SPACING), moved.intermediates(SPACING));
    }
}
