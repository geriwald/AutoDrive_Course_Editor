package AutoDriveEditor.GUI;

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
import java.util.List;

import static org.junit.Assert.*;

/**
 * A pending curve between two nodes already on roads continues both roads: with one control point
 * it sits where the two roads extended past the nodes cross (Géraud's junction case); with more,
 * the curve stays the same. The shared control point count is left alone.
 */
public class PendingTangentCurveTest {

    private int savedControlPoints;
    private MapNode a, b;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedControlPoints = EditorXML.curveControlPointDefault;
        EditorXML.curveControlPointDefault = 3;
        // A ends a road heading +x; B sits on a crossing road running north-south at x = 40
        a = node(1, 0, 0);
        link(node(10, -20, 0), a);
        b = node(2, 40, 30);
        link(b, node(20, 40, 50));
        link(node(21, 40, 10), b);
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

    // handles are rounded to the millimetre
    private static void assertHandle(double x, double z, MapNode handle) {
        assertEquals(x, handle.x, 1e-3);
        assertEquals(z, handle.z, 1e-3);
    }

    private static PendingPath free(int i) {
        return new PendingPath(LinkEnd.at(node(100 + i, 200 + 40 * i, 200)), LinkEnd.at(node(200 + i, 240 + 40 * i, 210)));
    }

    // a Bézier is tangent to its first and last handle line: the first handle must sit on A's road
    // ahead of A, the last on B's road ahead of B
    private static void assertTangent(BezierCurve curve, int count) {
        List<MapNode> handles = curve.getActiveControlPoints();
        assertEquals(count, handles.size());
        MapNode first = handles.get(0), last = handles.get(count - 1);
        assertEquals(0, first.z, 1e-3);
        assertTrue(first.x > 0);
        assertEquals(40, last.x, 1e-3);
        assertTrue(last.z < 30);
    }

    @Test
    public void aCurveEndPlacedOnAJunctionGetsOneControlPointWhereTheRoadsCross() {
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, 1);
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
        BezierCurve curve = set.getLinks().get(0).getCurve();
        assertEquals(1, curve.getNumCurrentControlPoints());
        assertHandle(40, 0, curve.getActiveControlPoints().get(0));
    }

    @Test
    public void aJunctionCurveStaysTangentAtOneTwoAndThreeControlPoints() {
        for (int count = 1; count <= 3; count++) {
            PendingPathSet set = new PendingPathSet();
            set.setCurves(true, count);
            set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
            assertTangent(set.getLinks().get(0).getCurve(), count);
        }
    }

    @Test
    public void otherPendingCurvesKeepTheirControlPointCount() {
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, 3);
        set.add(free(1));
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
        assertEquals(3, set.getControlPoints());
        for (PendingPath p : set.getLinks()) assertEquals(3, p.getCurve().getNumCurrentControlPoints());
        assertTangent(set.getLinks().get(1).getCurve(), 3);
    }

    @Test
    public void anEndWithoutLinksKeepsTheDefaultLayout() {
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, 3);
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.newAt(40, 30)));
        assertEquals(3, set.getLinks().get(0).getCurve().getNumCurrentControlPoints());
        assertEquals(3, set.getControlPoints());
    }

    @Test
    public void switchingFromStraightToCurveUsesTheJunctionLayout() {
        PendingPathSet set = new PendingPathSet();
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
        assertFalse(set.getLinks().get(0).isCurve());
        set.setCurves(true, 2);
        assertTangent(set.getLinks().get(0).getCurve(), 2);
        assertEquals(2, set.getControlPoints());
    }

    @Test
    public void handlesTheUserMovedWinOverTheJunctionLayout() {
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, 1);
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
        BezierCurve curve = set.getLinks().get(0).getCurve();
        MapNode handle = curve.getActiveControlPoints().get(0);
        curve.moveControlNodeBy(handle, -5, 7, false);
        set.setCurves(false, 1);
        set.setCurves(true, 1);
        assertHandle(35, 7, set.getLinks().get(0).getCurve().getActiveControlPoints().get(0));
    }

    @Test
    public void moreControlPointsKeepTheCurveTangentToBothRoads() {
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, 1);
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
        set.setControlPoints(2);
        List<MapNode> handles = set.getLinks().get(0).getCurve().getActiveControlPoints();
        assertHandle(80.0 / 3, 0, handles.get(0));
        assertHandle(40, 10, handles.get(1));
    }

    @Test
    public void theRefinedNodesLeaveAAlongItsRoadAndReachBAlongItsRoad() {
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, 3);
        set.add(new PendingPath(LinkEnd.at(a), LinkEnd.at(b)));
        List<Point2D> points = set.getLinks().get(0).intermediates(4);
        assertTrue(points.size() > 3);
        Point2D first = points.get(0);
        Point2D last = points.get(points.size() - 1);
        // leaving A heading +x, arriving at B heading +z: small angles at both ends
        assertTrue(Math.abs(Math.atan2(first.getY(), first.getX())) < Math.toRadians(15));
        assertTrue(Math.abs(Math.atan2(40 - last.getX(), 30 - last.getY())) < Math.toRadians(15));
    }
}
