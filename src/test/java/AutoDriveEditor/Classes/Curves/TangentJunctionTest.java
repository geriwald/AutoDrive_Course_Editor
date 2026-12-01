package AutoDriveEditor.Classes.Curves;

import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/**
 * A curve between two nodes already on roads continues both roads: its one control point is
 * where the two roads, extended past the nodes, cross.
 */
public class TangentJunctionTest {

    private static Point2D p(double x, double z) { return new Point2D.Double(x, z); }

    private static List<Point2D> links(Point2D... neighbours) { return Arrays.asList(neighbours); }

    private static void assertPoint(double x, double z, Point2D actual) {
        assertNotNull(actual);
        assertEquals(x, actual.getX(), 1e-9);
        assertEquals(z, actual.getY(), 1e-9);
    }

    // A ends a road heading +x; B sits on a crossing road running north-south at x = 40
    @Test
    public void aTypicalJunctionPutsTheControlPointWhereBothRoadsCross() {
        Point2D c = TangentJunction.controlPoint(p(0, 0), links(p(-20, 0)), p(40, 30), links(p(40, 50), p(40, 10)));
        assertPoint(40, 0, c);
    }

    @Test
    public void theOuterLinkIsTheMostStraightThroughContinuationTowardsTheOtherEnd() {
        List<Point2D> junction = links(p(-20, 0), p(0, -20), p(20, 0));
        // towards (40, 30): straight through from the west link (+x) aligns best
        Point2D d = TangentJunction.outerDirection(p(0, 0), junction, p(40, 30));
        assertPoint(1, 0, d);
        // towards (10, 40): straight through from the south link (+z) aligns best
        d = TangentJunction.outerDirection(p(0, 0), junction, p(10, 40));
        assertPoint(0, 1, d);
    }

    @Test
    public void aLinkToTheOtherEndIsNotAnOuterLink() {
        Point2D d = TangentJunction.outerDirection(p(0, 0), links(p(-40, -30), p(-20, 0)), p(-40, -30));
        assertPoint(1, 0, d);
        assertNull(TangentJunction.outerDirection(p(0, 0), links(p(-40, -30)), p(-40, -30)));
    }

    @Test
    public void anEndWithoutLinksFallsBack() {
        assertNull(TangentJunction.controlPoint(p(0, 0), Collections.emptyList(), p(40, 30), links(p(40, 50))));
        assertNull(TangentJunction.controlPoint(p(0, 0), links(p(-20, 0)), p(40, 30), Collections.emptyList()));
    }

    @Test
    public void parallelRoadsFallBack() {
        assertNull(TangentJunction.controlPoint(p(0, 0), links(p(-20, 0)), p(40, 10), links(p(60, 10))));
    }

    @Test
    public void nearlyParallelRoadsFallBack() {
        // B's road is 3 degrees off A's
        double a = Math.toRadians(3);
        Point2D b = p(10, 10);
        Point2D n = p(b.getX() - 20 * Math.cos(a), b.getY() + 20 * Math.sin(a));
        assertNull(TangentJunction.controlPoint(p(0, 0), links(p(-20, 0)), b, links(n)));
    }

    @Test
    public void anIntersectionBehindBFallsBack() {
        // B's only road heads +z, away from A's road: the lines cross behind B
        assertNull(TangentJunction.controlPoint(p(0, 0), links(p(-20, 0)), p(40, 30), links(p(40, 10))));
    }

    @Test
    public void anIntersectionBehindAFallsBack() {
        assertNull(TangentJunction.controlPoint(p(40, 30), links(p(40, 10)), p(0, 0), links(p(-20, 0))));
    }

    @Test
    public void aFarIntersectionFallsBack() {
        // roads about 7 degrees apart: they cross ~90 m away for a 14 m path
        Point2D b = p(10, 10);
        Point2D d = p(1, -0.12);
        Point2D n = p(b.getX() - 20 * d.getX(), b.getY() - 20 * d.getY());
        assertNull(TangentJunction.controlPoint(p(0, 0), links(p(-20, 0)), b, links(n)));
    }

    @Test
    public void moreHandlesKeepTheSameTangentCurve() {
        // degree elevation of the quadratic A, C, B
        Point2D[] one = TangentJunction.handles(p(0, 0), p(40, 0), p(40, 30), 1);
        assertEquals(1, one.length);
        assertPoint(40, 0, one[0]);
        Point2D[] two = TangentJunction.handles(p(0, 0), p(40, 0), p(40, 30), 2);
        assertPoint(80.0 / 3, 0, two[0]);
        assertPoint(40, 10, two[1]);
        Point2D[] four = TangentJunction.handles(p(0, 0), p(40, 0), p(40, 30), 4);
        assertEquals(4, four.length);
        // the first handle stays on A's road, the last on B's road
        assertEquals(0, four[0].getY(), 1e-9);
        assertEquals(40, four[3].getX(), 1e-9);
    }
}
