package AutoDriveEditor.Classes.Curves;

import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class CatmullRomTest {

    private static Point2D p(double x, double z) { return new Point2D.Double(x, z); }

    private static CatmullRom reflected(Point2D... points) {
        List<Point2D> list = Arrays.asList(points);
        return new CatmullRom(list, CatmullRom.reflect(list.get(0), list.get(1)),
                CatmullRom.reflect(list.get(list.size() - 1), list.get(list.size() - 2)));
    }

    @Test
    public void theCurvePassesThroughEveryPoint() {
        Point2D[] pts = {p(0, 0), p(10, 2), p(14, 9), p(14.5, 9.6), p(30, 30)};
        CatmullRom spline = reflected(pts);
        for (int i = 0; i + 1 < pts.length; i++) {
            assertEquals(0, spline.at(i, 0).distance(pts[i]), 1e-9);
            assertEquals(0, spline.at(i, 1).distance(pts[i + 1]), 1e-9);
        }
    }

    @Test
    public void collinearPointsGiveAStraightCurve() {
        CatmullRom spline = reflected(p(0, 0), p(3, 3), p(20, 20), p(20.5, 20.5), p(50, 50));
        for (int i = 0; i < spline.segments(); i++) {
            for (int k = 0; k <= 50; k++) {
                Point2D q = spline.at(i, k / 50.0);
                assertEquals("off the line at segment " + i, 0, (q.getX() - q.getY()) / Math.sqrt(2), 1e-9);
            }
        }
    }

    @Test
    public void unevenSpacingMakesNoLoopAndStaysNearTheOldLinks() {
        // a 20 m link next to a 0.5 m one around a right angle: the uniform spline loops here
        Point2D[] pts = {p(0, 0), p(20, 0), p(20.5, 0.5), p(20.5, 20.5)};
        CatmullRom spline = reflected(pts);
        for (int i = 0; i < spline.segments(); i++) {
            double dx = pts[i + 1].getX() - pts[i].getX(), dz = pts[i + 1].getY() - pts[i].getY();
            Point2D previous = spline.at(i, 0);
            for (int k = 1; k <= 200; k++) {
                Point2D q = spline.at(i, k / 200.0);
                double step = (q.getX() - previous.getX()) * dx + (q.getY() - previous.getY()) * dz;
                assertTrue("goes backwards in segment " + i, step > -1e-12);
                assertTrue("too far from the old links", distanceToPolyline(q, pts) < 1.0);
                previous = q;
            }
        }
    }

    @Test
    public void aPhantomOnTheOuterRoadTurnsTheEndTangentTowardsThatRoad() {
        // the road arrives along +x at (0, 0); the path then heads to (10, 10)
        List<Point2D> pts = Arrays.asList(p(0, 0), p(10, 10));
        Point2D after = CatmullRom.reflect(pts.get(1), pts.get(0));
        double road = startAngle(new CatmullRom(pts, p(-10, 0), after));
        double own = startAngle(new CatmullRom(pts, CatmullRom.reflect(pts.get(0), pts.get(1)), after));
        assertEquals(45, own, 0.5);
        assertTrue("towards the road: " + road, road < own - 10 && road > 0);
    }

    private static double startAngle(CatmullRom spline) {
        Point2D q = spline.at(0, 1e-5);
        return Math.toDegrees(Math.atan2(q.getY(), q.getX()));
    }

    @Test
    public void reflectionMirrorsTheSecondPointThroughTheEnd() {
        assertEquals(p(-2, -4), CatmullRom.reflect(p(1, 1), p(4, 6)));
    }

    @Test
    public void aSpanPathRunsFromItsFirstToItsLastPoint() {
        Point2D[] pts = {p(0, 0), p(10, 2), p(14, 9), p(30, 30)};
        CatmullRom spline = reflected(pts);
        AdaptiveSpacing.Path span = spline.span(1, 3);
        assertEquals(0, span.at(0).distance(pts[1]), 1e-9);
        assertEquals(0, span.at(0.5).distance(pts[2]), 1e-9);
        assertEquals(0, span.at(1).distance(pts[3]), 1e-9);
    }

    @Test
    public void repeatedPointsDoNotBreakTheCurve() {
        CatmullRom spline = reflected(p(0, 0), p(0, 0), p(10, 0));
        for (int k = 0; k <= 10; k++) {
            Point2D q = spline.at(1, k / 10.0);
            assertFalse(Double.isNaN(q.getX()) || Double.isNaN(q.getY()));
        }
    }

    static double distanceToPolyline(Point2D q, Point2D[] pts) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i + 1 < pts.length; i++) {
            java.awt.geom.Line2D.Double line = new java.awt.geom.Line2D.Double(pts[i], pts[i + 1]);
            best = Math.min(best, line.ptSegDist(q));
        }
        return best;
    }
}
