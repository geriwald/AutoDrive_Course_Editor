package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.Classes.Util_Classes.TargetSpeed;
import AutoDriveEditor.Tools.TestTrack.LanePlacer.Variant;
import AutoDriveEditor.Tools.TestTrack.TestCourses.Course;
import org.junit.Test;

import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.*;

import static org.junit.Assert.*;

/** The turn-angle and long-approach lanes: angles, radii, approach and exit lengths, node turns, the loop's exit, names. */
public class TurnAngleCoursesTest {

    private static final double EPS = 1e-6;

    private static Course course(String name) {
        for (Course c : TestCourses.turnAngles()) if (c.name.equals(name)) return c;
        throw new AssertionError("no course " + name);
    }

    // signed turn at node i, degrees, positive to the right (clockwise in the x east, y north frame)
    private static double signedTurn(List<Point2D> p, int i) {
        double ux = p.get(i).getX() - p.get(i - 1).getX(), uy = p.get(i).getY() - p.get(i - 1).getY();
        double vx = p.get(i + 1).getX() - p.get(i).getX(), vy = p.get(i + 1).getY() - p.get(i).getY();
        return -Math.toDegrees(Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy));
    }

    private static double angleOf(Course c) {
        if (c.name.startsWith("L90")) return 90;
        return Double.parseDouble(c.name.substring(1, c.name.indexOf(' ')));
    }

    @Test
    public void theCatalogueAndItsDestinationNames() {
        List<String> names = new ArrayList<>();
        for (Course c : TestCourses.turnAngles()) {
            names.add(c.startMarker());
            names.add(c.endMarker());
        }
        assertEquals(Arrays.asList(
                "TT A180 R20 dense start", "TT A180 R20 dense end", "TT A180 R20 safe start", "TT A180 R20 safe end",
                "TT A270 R20 dense start", "TT A270 R20 dense end", "TT A270 R20 safe start", "TT A270 R20 safe end",
                "TT A360 R20 dense start", "TT A360 R20 dense end", "TT A360 R20 safe start", "TT A360 R20 safe end",
                "TT L90 R10 dense start", "TT L90 R10 dense end", "TT L90 R10 safe start", "TT L90 R10 safe end",
                "TT L90 R20 dense start", "TT L90 R20 dense end", "TT L90 R20 safe start", "TT L90 R20 safe end"), names);
        // no name of the first catalogue comes back
        Set<String> old = new HashSet<>();
        for (Course c : TestCourses.all()) old.add(c.name);
        for (Course c : TestCourses.turnAngles()) assertFalse(c.name, old.contains(c.name));
    }

    @Test
    public void everyLaneIsALongApproachTheTurnAndASixtyMetreExit() {
        for (Course c : TestCourses.turnAngles()) {
            List<LaneShape.Segment> segs = c.shape.segments();
            LaneShape.Segment first = segs.get(0), last = segs.get(segs.size() - 1);
            assertFalse(c.name, first.isArc());
            assertEquals(c.name + " approach", TestCourses.LONG_APPROACH, first.length, EPS);
            assertFalse(c.name, last.isArc());
            assertEquals(c.name + " exit", TestCourses.STRAIGHT, last.length, EPS);
            double sweep = 0;
            double radius = c.name.contains("R10") ? 10 : 20;
            for (LaneShape.Segment s : segs) {
                if (!s.isArc()) continue;
                assertEquals(c.name + " radius", radius, s.radius, EPS);
                assertTrue(c.name + " turns right only", s.sweepDegrees > 0);
                sweep += s.sweepDegrees;
            }
            assertEquals(c.name + " total turn", angleOf(c), sweep, EPS);
        }
    }

    @Test
    public void theNodesTurnByTheLanesAngleAndNoNodeTurnsMoreThanThirtyDegrees() {
        double denseLimit = TargetSpeed.maxTurnDegrees(TargetSpeed.DEFAULT);
        for (Course c : TestCourses.turnAngles()) {
            List<Point2D> p = c.nodes();
            double sum = 0;
            for (int i = 1; i + 1 < p.size(); i++) {
                double t = signedTurn(p, i);
                sum += t;
                assertTrue(c.name + " node turn " + t, Math.abs(t) <= (c.variant == Variant.SAFE ? 30 : denseLimit) + 1e-9);
                // AutoDrive leaves a node only by a link turning 80 degrees or less
                assertTrue(c.name, Math.abs(t) <= 80);
            }
            assertEquals(c.name + " summed node turn", angleOf(c), sum, 1e-6);
            for (int i = 0; i + 1 < p.size(); i++) assertTrue(c.name + " link " + i, p.get(i).distance(p.get(i + 1)) <= 12 + 1e-6);
        }
    }

    @Test
    public void theApproachIsStraightForItsWholeHundredAndFiftyMetres() {
        for (Course c : TestCourses.turnAngles()) {
            List<Point2D> p = c.nodes();
            int i = 1;
            for (; i + 1 < p.size() && p.get(i).getY() < TestCourses.LONG_APPROACH - 1e-6; i++) {
                assertEquals(c.name + " approach node " + i + " on the line", 0, p.get(i).getX(), EPS);
                // the last approach node turns towards the arc's first node
                if (p.get(i + 1).getY() <= TestCourses.LONG_APPROACH + 1e-6) assertEquals(c.name + " approach node " + i + " turns", 0, signedTurn(p, i), 1e-6);
            }
            // the approach covers its 150 m with nodes: no link reaches past the arc's entry
            assertTrue(c.name, p.get(i - 1).getY() > TestCourses.LONG_APPROACH - 12 - 1e-6);
        }
    }

    @Test
    public void safeArcNodesLieOnTheRadius() {
        for (Course c : TestCourses.turnAngles()) {
            if (c.variant != Variant.SAFE) continue;
            double r = c.name.contains("R10") ? 10 : 20;
            List<Point2D> p = c.nodes();
            int onArc = 0;
            for (int i = 2; i + 2 < p.size(); i++) {
                // three nodes inside one arc: their circumcircle is the arc's
                if (Math.abs(signedTurn(p, i - 1)) < 1e-6 || Math.abs(signedTurn(p, i)) < 1e-6 || Math.abs(signedTurn(p, i + 1)) < 1e-6) continue;
                assertEquals(c.name + " circumradius at " + i, r, circumradius(p.get(i - 1), p.get(i), p.get(i + 1)), 1e-6);
                onArc++;
            }
            assertTrue(c.name + " arc nodes " + onArc, onArc >= SafeSpacing.arcLinks(r, 90) - 2);
        }
    }

    @Test
    public void everyNodeLiesOnItsShape() {
        for (Course c : TestCourses.turnAngles()) {
            List<Point2D> p = c.nodes();
            assertEquals(c.name, 0, p.get(0).distance(0, 0), EPS);
            assertEquals(c.name, 0, p.get(p.size() - 1).distance(c.shape.end().point()), EPS);
            for (Point2D q : p) {
                double best = Double.POSITIVE_INFINITY;
                for (double s = 0; s <= c.shape.length(); s += 0.05) best = Math.min(best, q.distance(c.shape.poseAt(s).point()));
                assertTrue(c.name + " node off the shape by " + best, best < 0.05);
            }
        }
    }

    @Test
    public void theFullLoopLeavesFifteenMetresBesideItsApproachWithoutTouchingIt() {
        for (String name : new String[]{"A360 R20 dense", "A360 R20 safe"}) {
            Course c = course(name);
            LaneShape.Pose end = c.shape.end();
            // heading north again, offset to the right by the loop's straight
            assertEquals(name, TestCourses.LOOP_OFFSET, end.x, EPS);
            assertEquals(name, 1, end.hy, EPS);
            List<Point2D> p = c.nodes();
            int approachEnd = -1, exitStart = -1;
            for (int i = 0; i < p.size(); i++) {
                if (p.get(i).distance(0, TestCourses.LONG_APPROACH) < EPS) approachEnd = i;
                if (p.get(i).distance(TestCourses.LOOP_OFFSET, TestCourses.LONG_APPROACH) < EPS) exitStart = i;
            }
            if (c.variant == Variant.SAFE) {
                assertTrue(name, approachEnd > 0 && exitStart > approachEnd);
                // no link of the exit comes within the offset of a link of the approach
                for (int i = 0; i < approachEnd; i++) {
                    for (int j = exitStart; j + 1 < p.size(); j++) {
                        double d = segmentDistance(p.get(i), p.get(i + 1), p.get(j), p.get(j + 1));
                        assertTrue(name + " approach " + i + " to exit " + j + ": " + d, d >= TestCourses.LOOP_OFFSET - 1e-6);
                    }
                }
            }
            // never two nodes at one place: the loop has no shortcut
            for (int i = 0; i < p.size(); i++) for (int j = i + 1; j < p.size(); j++) assertTrue(name + " nodes " + i + ", " + j, p.get(i).distance(p.get(j)) > 0.5);
        }
    }

    @Test
    public void theLongNinetyDegreeLanesAreTheOldOnesWithAHundredAndFiftyMetreApproach() {
        for (String r : new String[]{"R10", "R20"}) {
            for (String v : new String[]{"dense", "safe"}) {
                Course old = null;
                for (Course c : TestCourses.all()) if (c.name.equals(r + " " + v)) old = c;
                Course longer = course("L90 " + r + " " + v);
                assertNotNull(old);
                assertEquals(old.variant, longer.variant);
                assertEquals(longer.name, old.shape.length() + TestCourses.LONG_APPROACH - TestCourses.STRAIGHT, longer.shape.length(), EPS);
                assertEquals(old.shape.end().x, longer.shape.end().x, EPS);
                assertEquals(old.shape.end().y + TestCourses.LONG_APPROACH - TestCourses.STRAIGHT, longer.shape.end().y, EPS);
            }
        }
    }

    static double circumradius(Point2D a, Point2D b, Point2D c) {
        double ab = a.distance(b), bc = b.distance(c), ca = c.distance(a);
        double cross = Math.abs((b.getX() - a.getX()) * (c.getY() - a.getY()) - (b.getY() - a.getY()) * (c.getX() - a.getX()));
        return ab * bc * ca / (2 * cross);
    }

    static double segmentDistance(Point2D a, Point2D b, Point2D c, Point2D d) {
        if (Line2D.linesIntersect(a.getX(), a.getY(), b.getX(), b.getY(), c.getX(), c.getY(), d.getX(), d.getY())) return 0;
        return Math.min(Math.min(Line2D.ptSegDist(a.getX(), a.getY(), b.getX(), b.getY(), c.getX(), c.getY()),
                        Line2D.ptSegDist(a.getX(), a.getY(), b.getX(), b.getY(), d.getX(), d.getY())),
                Math.min(Line2D.ptSegDist(c.getX(), c.getY(), d.getX(), d.getY(), a.getX(), a.getY()),
                        Line2D.ptSegDist(c.getX(), c.getY(), d.getX(), d.getY(), b.getX(), b.getY())));
    }
}
