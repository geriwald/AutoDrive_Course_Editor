package AutoDriveEditor.Classes.Curves;

import AutoDriveEditor.Classes.Curves.HandleConstraint.Line;
import AutoDriveEditor.Classes.Curves.HandleConstraint.Result;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

/**
 * Ctrl while dragging a handle: the handle slides along the outer line of the end it belongs to,
 * so the curve stays tangent to the road at that end.
 */
public class HandleConstraintTest {

    private static final double SNAP = 2;

    private static Point2D p(double x, double z) { return new Point2D.Double(x, z); }

    // A at the origin ends a road heading +x; B at (40, 30) sits on a road heading -z towards A's line
    private static final Line START = new Line(p(0, 0), p(1, 0));
    private static final Line END = new Line(p(40, 30), p(0, -1));

    private static void assertPoint(double x, double z, Point2D actual) {
        assertNotNull(actual);
        assertEquals(x, actual.getX(), 1e-9);
        assertEquals(z, actual.getY(), 1e-9);
    }

    @Test
    public void theHandleIsProjectedOntoTheLine() {
        assertPoint(10, 0, HandleConstraint.project(START, p(10, 5)));
        assertPoint(40, 12, HandleConstraint.project(END, p(33, 12)));
    }

    @Test
    public void behindTheNodeTheHandleStopsAtTheNode() {
        assertPoint(0, 0, HandleConstraint.project(START, p(-5, 3)));
        assertPoint(40, 30, HandleConstraint.project(END, p(41, 45)));
    }

    @Test
    public void theFirstHandleFollowsTheStartLineAndTheLastTheEndLine() {
        Result first = HandleConstraint.constrain(p(10, 5), 0, 2, START, END, SNAP);
        assertPoint(10, 0, first.point);
        assertEquals(Collections.singletonList(START), first.lines);
        Result last = HandleConstraint.constrain(p(10, 5), 1, 2, START, END, SNAP);
        assertPoint(40, 5, last.point);
        assertEquals(Collections.singletonList(END), last.lines);
    }

    @Test
    public void middleHandlesAreNotConstrained() {
        assertNull(HandleConstraint.constrain(p(10, 5), 1, 3, START, END, SNAP));
        assertNull(HandleConstraint.constrain(p(10, 5), 2, 4, START, END, SNAP));
    }

    @Test
    public void anEndWithoutOuterLinkDoesNothing() {
        assertNull(HandleConstraint.constrain(p(10, 5), 0, 2, null, END, SNAP));
        assertNull(HandleConstraint.constrain(p(10, 5), 1, 2, START, null, SNAP));
        assertNull(HandleConstraint.constrain(p(10, 5), 0, 1, null, null, SNAP));
    }

    @Test
    public void withOneControlPointTheLineNearerThePointerWins() {
        // 3 from A's line, 30 from B's line
        Result nearA = HandleConstraint.constrain(p(10, 3), 0, 1, START, END, SNAP);
        assertPoint(10, 0, nearA.point);
        assertEquals(Collections.singletonList(START), nearA.lines);
        // 4 from B's line, 20 from A's line
        Result nearB = HandleConstraint.constrain(p(36, 20), 0, 1, START, END, SNAP);
        assertPoint(40, 20, nearB.point);
        assertEquals(Collections.singletonList(END), nearB.lines);
    }

    @Test
    public void withOneControlPointAndOneLineThatLineIsUsed() {
        Result r = HandleConstraint.constrain(p(36, 20), 0, 1, START, null, SNAP);
        assertPoint(36, 0, r.point);
        r = HandleConstraint.constrain(p(10, 3), 0, 1, null, END, SNAP);
        assertPoint(40, 3, r.point);
    }

    @Test
    public void withOneControlPointNearTheCrossingItSnapsThere() {
        Result r = HandleConstraint.constrain(p(39, 1), 0, 1, START, END, SNAP);
        assertPoint(40, 0, r.point);
        assertTrue(r.atCrossing);
        assertEquals(Arrays.asList(START, END), r.lines);
        // outside the snap radius: the nearer line only
        r = HandleConstraint.constrain(p(37, 1), 0, 1, START, END, SNAP);
        assertFalse(r.atCrossing);
        assertPoint(37, 0, r.point);
    }

    @Test
    public void linesThatCrossBehindAnEndHaveNoCrossingToSnapTo() {
        Line awayFromA = new Line(p(40, 30), p(0, 1)); // heads +z, away from A's line
        assertNull(HandleConstraint.crossing(START, awayFromA));
        Result r = HandleConstraint.constrain(p(40, 0.5), 0, 1, START, awayFromA, SNAP);
        assertFalse(r.atCrossing);
    }

    @Test
    public void theOuterLineContinuesTheRoadThroughTheEnd() {
        Line line = HandleConstraint.outerLine(p(0, 0), Arrays.asList(p(-20, 0)), p(40, 30));
        assertPoint(0, 0, line.origin);
        assertPoint(1, 0, line.direction);
        assertNull(HandleConstraint.outerLine(p(0, 0), Collections.emptyList(), p(40, 30)));
    }
}
