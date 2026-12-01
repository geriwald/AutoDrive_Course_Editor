package AutoDriveEditor.GUI;

import AutoDriveEditor.Classes.Curves.BezierCurve;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.Classes.Links.PendingPathSet;
import AutoDriveEditor.Classes.Util_Classes.TargetSpeed;
import AutoDriveEditor.Listeners.ControlPointDragger;
import AutoDriveEditor.Listeners.ControlPointDragger.Cone;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import static org.junit.Assert.*;

/**
 * Around each road guide line, a cone from the end node whose half-angle is the Target speed's
 * turn limit: where the handle may go without AutoDrive slowing down at the junction.
 */
public class RoadGuideConeTest {

    private int savedControlPoints;
    private int savedSpeed;
    private MapNode a, b;

    // a uniform zoom with a pan, as the map panel maps world to screen
    private static final Function<Point2D, Point2D> SCREEN = w -> new Point2D.Double(w.getX() * 4.3 + 211.7, w.getY() * 4.3 + 95.2);

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedControlPoints = EditorXML.curveControlPointDefault;
        savedSpeed = ToolSettings.getTargetSpeed();
        // A ends a road heading 27 degrees off +x; B ends a road heading -z
        a = node(1, 0, 0);
        link(node(10, -20 * Math.cos(Math.toRadians(27)), -20 * Math.sin(Math.toRadians(27))), a);
        b = node(2, 40, 30);
        link(node(20, 40, 50), b);
    }

    @After
    public void tearDown() {
        EditorXML.curveControlPointDefault = savedControlPoints;
        ToolSettings.setTargetSpeed(savedSpeed);
    }

    private static MapNode node(int id, double x, double z) {
        return new MapNode(id, x, 0, z, MapNode.NODE_FLAG_REGULAR, false);
    }

    private static void link(MapNode from, MapNode to) {
        from.outgoing.add(to);
        to.incoming.add(from);
    }

    private static BezierCurve curve(LinkEnd from, LinkEnd to) {
        EditorXML.curveControlPointDefault = 2;
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, 2);
        PendingPath path = new PendingPath(from, to);
        set.add(path);
        return path.getCurve();
    }

    private static double angle(Point2D apex, Point2D p, Point2D q) {
        double a1 = Math.atan2(p.getY() - apex.getY(), p.getX() - apex.getX());
        double a2 = Math.atan2(q.getY() - apex.getY(), q.getX() - apex.getX());
        double d = Math.abs(Math.toDegrees(a1 - a2));
        return d > 180 ? 360 - d : d;
    }

    @Test
    public void theConeHalfAngleFollowsTheTargetSpeed() {
        for (int kmh : new int[]{TargetSpeed.NO_LIMIT, 50, 20}) {
            ToolSettings.setTargetSpeed(kmh);
            List<Cone> cones = ControlPointDragger.cones(curve(LinkEnd.at(a), LinkEnd.at(b)), Collections.emptyList(), SCREEN);
            assertEquals(2, cones.size());
            for (Cone c : cones) {
                double half = TargetSpeed.maxTurnDegrees(kmh);
                assertEquals(kmh + " km/h, full angle", 2 * half, angle(c.apex, c.left, c.right), 1e-6);
                // the axis is the guide line, and the cone reaches as far as it
                Line2D axis = c.guide;
                assertEquals(0, axis.getP1().distance(c.apex), 1e-9);
                assertEquals(half, angle(c.apex, axis.getP2(), c.left), 1e-6);
                assertEquals(half, angle(c.apex, axis.getP2(), c.right), 1e-6);
                double reach = axis.getP1().distance(axis.getP2());
                Point2D mid = new Point2D.Double((c.left.getX() + c.right.getX()) / 2, (c.left.getY() + c.right.getY()) / 2);
                assertEquals(reach, c.apex.distance(mid), 1e-6);
            }
        }
        assertEquals(5, TargetSpeed.maxTurnDegrees(TargetSpeed.NO_LIMIT), 1e-9);
        assertEquals(10.2, TargetSpeed.maxTurnDegrees(50), 0.05);
    }

    @Test
    public void onlyEndsWithARoadLineGetACone() {
        List<Cone> cones = ControlPointDragger.cones(curve(LinkEnd.at(a), LinkEnd.newAt(40, 30)), Collections.emptyList(), SCREEN);
        assertEquals(1, cones.size());
        assertEquals(0, cones.get(0).apex.distance(SCREEN.apply(new Point2D.Double(0, 0))), 1e-9);
        assertTrue(ControlPointDragger.cones(curve(LinkEnd.newAt(0, 0), LinkEnd.newAt(40, 30)), Collections.emptyList(), SCREEN).isEmpty());
    }

    @Test
    public void theConeFollowsTheIdleAndHeldOpacityOfItsLine() {
        BezierCurve curve = curve(LinkEnd.at(a), LinkEnd.at(b));
        MapNode first = curve.getActiveControlPoints().get(0);
        List<Cone> cones = ControlPointDragger.cones(curve,
                ControlPointDragger.constrain(curve, first, new Point2D.Double(12, 4), 1).lines, SCREEN);
        assertTrue(cones.get(0).held);
        assertFalse(cones.get(1).held);
    }
}
