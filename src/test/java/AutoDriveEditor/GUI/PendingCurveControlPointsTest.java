package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.Curves.BezierCurve;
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
 * Pending curves of the Link tool live outside the CurveManager: changing their control
 * points, their shape or their direction must not reach the curve tool's current widget,
 * which does not exist while only pending curves are on the map.
 */
public class PendingCurveControlPointsTest {

    private int savedControlPoints;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedControlPoints = EditorXML.curveControlPointDefault;
        // the live situation: no curve in the curve tool, so no current curve widget
        assertNull(AutoDriveEditor.curveManager.getCurrentCurveWidget());
    }

    @After
    public void tearDown() {
        EditorXML.curveControlPointDefault = savedControlPoints;
    }

    private static MapNode node(int id, double x, double z) {
        return new MapNode(id, x, 0, z, MapNode.NODE_FLAG_REGULAR, false);
    }

    /** n curves in a row, all with the given number of control points. */
    private static PendingPathSet curves(int n, int controlPoints) {
        EditorXML.curveControlPointDefault = controlPoints;
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, controlPoints);
        for (int i = 0; i < n; i++) {
            set.add(new PendingPath(LinkEnd.at(node(i + 1, i * 40, 0)), LinkEnd.at(node(i + 100, i * 40 + 40, 10))));
        }
        return set;
    }

    private static void assertHandles(PendingPathSet set, int expected) {
        for (PendingPath p : set.getLinks()) {
            assertTrue(p.isCurve());
            assertEquals(expected, p.getCurve().getNumCurrentControlPoints());
            assertEquals(expected, p.getCurve().getActiveControlPoints().size());
        }
    }

    private void fewerControlPoints(int curves) {
        PendingPathSet set = curves(curves, 3);
        set.setControlPoints(1);
        assertHandles(set, 1);
        set.setControlPoints(4);
        assertHandles(set, 4);
        set.setControlPoints(2);
        assertHandles(set, 2);
    }

    @Test
    public void fewerControlPointsOnOnePendingCurve() { fewerControlPoints(1); }

    @Test
    public void fewerControlPointsOnTwoPendingCurves() { fewerControlPoints(2); }

    @Test
    public void fewerControlPointsOnFivePendingCurves() { fewerControlPoints(5); }

    @Test
    public void removingAHandleRemovesItAndUpdatesThePreview() {
        PendingPathSet set = curves(2, 2);
        List<List<Point2D>> before = new ArrayList<>();
        for (PendingPath p : set.getLinks()) before.add(p.intermediates(2));
        set.setControlPoints(1);
        for (int i = 0; i < set.size(); i++) {
            BezierCurve curve = set.getLinks().get(i).getCurve();
            assertEquals(1, curve.getActiveControlPoints().size());
            assertNotEquals(before.get(i), set.getLinks().get(i).intermediates(2));
        }
    }

    @Test
    public void removingAHandleKeepsTheOnesTheUserMoved() {
        PendingPathSet set = curves(1, 2);
        BezierCurve curve = set.getLinks().get(0).getCurve();
        MapNode first = curve.getActiveControlPoints().get(0);
        curve.moveControlNodeBy(first, 3, 4, false);
        double x = first.x, z = first.z;
        set.setControlPoints(1);
        assertEquals(1, curve.getActiveControlPoints().size());
        assertSame(first, curve.getActiveControlPoints().get(0));
        assertEquals(x, first.x, 1e-9);
        assertEquals(z, first.z, 1e-9);
    }

    @Test
    public void aSelectedHandleThatIsRemovedIsNoLongerSelected() {
        PendingPathSet set = curves(1, 2);
        MapNode second = set.getLinks().get(0).getCurve().getActiveControlPoints().get(1);
        second.setSelected(true);
        set.setControlPoints(1);
        assertFalse(second.isSelected());
    }

    @Test
    public void switchingToCurveWithFewerControlPointsThanTheDefault() {
        PendingPathSet set = new PendingPathSet();
        set.add(new PendingPath(LinkEnd.at(node(1, 0, 0)), LinkEnd.at(node(2, 40, 10))));
        set.add(new PendingPath(LinkEnd.at(node(3, 40, 10)), LinkEnd.at(node(4, 80, 0))));
        EditorXML.curveControlPointDefault = 4;
        set.setCurves(true, 1);
        assertHandles(set, 1);
        set.setCurves(false, 1);
        set.setCurves(true, 1);
        assertHandles(set, 1);
    }

    @Test
    public void reversingPendingCurvesKeepsTheirHandles() {
        PendingPathSet set = curves(2, 3);
        set.setControlPoints(2);
        set.reverseAll();
        assertHandles(set, 2);
    }

    @Test
    public void draggingAPendingHandleNeedsNoCurveWidget() {
        PendingPathSet set = curves(2, 2);
        BezierCurve curve = set.getLinks().get(1).getCurve();
        MapNode handle = curve.getActiveControlPoints().get(1);
        double x = handle.x;
        curve.dragControlPoint(handle, 5, 0, 0, 0);
        assertEquals(x + 5, handle.x, 1e-9);
        set.setControlPoints(1);
        assertHandles(set, 1);
    }
}
