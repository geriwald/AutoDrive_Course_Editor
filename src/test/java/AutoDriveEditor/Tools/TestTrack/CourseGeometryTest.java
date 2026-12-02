package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.Classes.Util_Classes.TargetSpeed;
import AutoDriveEditor.Tools.TestTrack.LanePlacer.Variant;
import AutoDriveEditor.Tools.TestTrack.TestCourses.Course;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.*;

import static org.junit.Assert.*;

/** The test lanes' geometry: shapes, safe and dense node spacing, node counts and destination names. */
public class CourseGeometryTest {

    private static final double EPS = 1e-6;

    private static Course course(String name) {
        for (Course c : TestCourses.all()) if (c.name.equals(name)) return c;
        throw new AssertionError("no course " + name);
    }

    private static double turn(List<Point2D> p, int i) { return AdaptiveSpacing.turnDegrees(p.get(i - 1), p.get(i), p.get(i + 1)); }

    // --- SafeSpacing: the research note's formula

    @Test
    public void safeSpeedIsTheLateralAccelerationLimitCappedAt50() {
        assertEquals(18.0, SafeSpacing.safeKmh(10), 1e-9);
        assertEquals(3.6 * Math.sqrt(2.5 * 20), SafeSpacing.safeKmh(20), 1e-9);
        assertEquals(50, SafeSpacing.safeKmh(1000), 1e-9);
    }

    @Test
    public void theTurnForASpeedIsAutoDrivesCornerRuleReadBackwards() {
        assertEquals(5, SafeSpacing.adTurnDegrees(60), EPS);
        assertEquals(30, SafeSpacing.adTurnDegrees(12), EPS);
        assertEquals(30, SafeSpacing.adTurnDegrees(5), EPS);
        for (double v = 12.5; v < 60; v += 3.5) assertEquals(v, SafeSpacing.adSpeedKmh(SafeSpacing.adTurnDegrees(v)), 1e-9);
        // the editor's own reading of the rule agrees at whole km/h
        assertEquals(TargetSpeed.maxTurnDegrees(30), SafeSpacing.adTurnDegrees(30), 1e-9);
    }

    @Test
    public void safeArcsTakeTheNearestWholeNumberOfLinksUnderTheTwelveMetreCap() {
        // R 10: 18 km/h, 26.9 degrees, 90 / 26.9 = 3.3 -> 3 links of 30 degrees, 5.18 m
        assertEquals(3, SafeSpacing.arcLinks(5, 90));
        assertEquals(3, SafeSpacing.arcLinks(10, 90));
        assertEquals(4, SafeSpacing.arcLinks(20, 90));
        assertEquals(4, SafeSpacing.arcLinks(15, 90));
        assertEquals(6, SafeSpacing.arcLinks(8, 180));
        // R 50 would take 6 links of 15.6 m: the cap makes it 7 of 11.2 m
        assertEquals(7, SafeSpacing.arcLinks(50, 90));
        assertTrue(SafeSpacing.chord(50, 90.0 / 7) <= 12);
        assertEquals(4.65, SafeSpacing.chord(10, SafeSpacing.adTurnDegrees(18)), 0.01);
    }

    // --- LaneShape

    @Test
    public void aRightArcTurnsFromNorthToEast() {
        LaneShape s = new LaneShape().straight(60).arc(10, 90).straight(60);
        assertEquals(70, s.end().x, EPS);
        assertEquals(70, s.end().y, EPS);
        assertEquals(1, s.end().hx, EPS);
        assertEquals(120 + Math.PI * 5, s.length(), EPS);
        // the arc's middle lies on the circle centred at (10, 60)
        Point2D mid = s.poseAt(60 + Math.PI * 2.5).point();
        assertEquals(10, mid.distance(10, 60), EPS);
    }

    @Test
    public void theSCurveEndsHeadingNorthTwoRadiiToTheRight() {
        LaneShape s = course("S-curve safe").shape;
        assertEquals(30, s.end().x, EPS);
        assertEquals(150, s.end().y, EPS);
        assertEquals(1, s.end().hy, EPS);
    }

    @Test
    public void theHairpinComesBackSouthOneDiameterAway() {
        LaneShape s = course("Hairpin safe").shape;
        assertEquals(16, s.end().x, EPS);
        assertEquals(0, s.end().y, EPS);
        assertEquals(-1, s.end().hy, EPS);
    }

    // --- safe lanes

    @Test
    public void safeArcsAreEqualLinksOnTheCircleWithAHalfTurnAtTheTangentPoints() {
        for (double r : TestCourses.RADII) {
            List<Point2D> p = course("R" + (int) r + " safe").nodes();
            int n = SafeSpacing.arcLinks(r, 90);
            double a = 90.0 / n;
            int t0 = -1;
            for (int i = 0; i < p.size(); i++) if (Math.abs(p.get(i).getY() - 60) < EPS && Math.abs(p.get(i).getX()) < EPS) t0 = i;
            assertTrue("a node on the entry tangent point, R " + r, t0 > 0);
            for (int k = 0; k <= n; k++) assertEquals("on the circle, R " + r, r, p.get(t0 + k).distance(r, 60), 1e-6);
            assertEquals("entry tangent node, R " + r, a / 2, turn(p, t0), 1e-6);
            for (int k = 1; k < n; k++) assertEquals("arc node, R " + r, a, turn(p, t0 + k), 1e-6);
            assertEquals("exit tangent node, R " + r, a / 2, turn(p, t0 + n), 1e-6);
            // AutoDrive's speed on the arc is close to the safe speed (whole links round it)
            assertEquals(SafeSpacing.safeKmh(r), SafeSpacing.adSpeedKmh(a), r == 50 ? 5 : 7);
        }
    }

    @Test
    public void safeStraightsGrowFromTheArcByAtMostTheGradingAndStayUnderTwelveMetres() {
        for (Course c : TestCourses.all()) {
            if (c.variant != Variant.SAFE || !Double.isNaN(c.approach)) continue;
            List<Point2D> p = c.nodes();
            for (int i = 0; i + 1 < p.size(); i++) assertTrue(c.name + " link " + i, p.get(i).distance(p.get(i + 1)) <= 12 + 1e-9);
            for (int i = 1; i + 1 < p.size(); i++) {
                double a = p.get(i - 1).distance(p.get(i)), b = p.get(i).distance(p.get(i + 1));
                // straight links only: on an arc the links are equal
                if (turn(p, i) < 1e-6) assertTrue(c.name + " grading at " + i + ": " + a + " -> " + b,
                        Math.max(a, b) / Math.min(a, b) <= LanePlacer.GRADING + 0.2);
            }
        }
    }

    @Test
    public void everyNodeOfALaneLiesOnItsShape() {
        for (Course c : TestCourses.all()) {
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

    // --- dense lanes: what the editor draws today

    @Test
    public void denseLanesTurnAboutNineDegreesPerNodeOnEveryRadius() {
        double limit = TargetSpeed.maxTurnDegrees(TargetSpeed.DEFAULT);
        for (Course c : TestCourses.all()) {
            if (c.variant != Variant.DENSE) continue;
            List<Point2D> p = c.nodes();
            double sum = 0;
            int bent = 0;
            for (int i = 1; i + 1 < p.size(); i++) {
                double t = turn(p, i);
                assertTrue(c.name + " turn " + t, t < limit);
                if (t > 1) {
                    sum += t;
                    bent++;
                }
            }
            double mean = sum / bent;
            assertTrue(c.name + " mean turn " + mean, mean > 6 && mean < limit);
            for (int i = 0; i + 1 < p.size(); i++) assertTrue(p.get(i).distance(p.get(i + 1)) <= 12 + 1e-6);
        }
        // much denser than the safe lane on a tight arc
        assertTrue(course("R10 dense").nodes().size() > course("R10 safe").nodes().size() + 5);
    }

    // --- braking lanes

    @Test
    public void brakingLanesDifferOnlyInTheirApproach() {
        List<Point2D> sparse = course("Brake sparse").nodes(), dense = course("Brake dense").nodes();
        // 300 m: 25 links of 12 m, or 300 of 1 m
        assertEquals(12, sparse.get(0).distance(sparse.get(1)), EPS);
        assertEquals(1, dense.get(0).distance(dense.get(1)), EPS);
        assertEquals(300 - 25, dense.size() - sparse.size());
        // the same safe arc and exit after the approach
        List<Point2D> tailS = sparse.subList(25, sparse.size()), tailD = dense.subList(300, dense.size());
        assertEquals(tailS.size(), tailD.size());
        for (int i = 0; i < tailS.size(); i++) assertEquals(0, tailS.get(i).distance(tailD.get(i)), EPS);
        // 20 nodes of AutoDrive's look-ahead cover 240 m on the sparse approach, 20 m on the dense one
        assertEquals(240, sparse.get(0).distance(sparse.get(20)), EPS);
        assertEquals(20, dense.get(0).distance(dense.get(20)), EPS);
    }

    // --- catalogue

    @Test
    public void nodeCountsPerCourse() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Course c : TestCourses.all()) counts.put(c.name, c.nodes().size());
        // safe lanes: two graded straights (6 links each next to R 10's 5.2 m chord) and the arc's links
        assertEquals(Integer.valueOf(6 + 3 + 6 + 1), counts.get("R10 safe"));
        assertEquals(Integer.valueOf(25 + 3 + 6 + 1), counts.get("Brake sparse"));
        assertEquals(Integer.valueOf(300 + 3 + 6 + 1), counts.get("Brake dense"));
        for (Map.Entry<String, Integer> e : counts.entrySet()) assertTrue(e.getKey(), e.getValue() >= 12 && e.getValue() <= 320);
    }

    @Test
    public void markerNames() {
        List<String> names = new ArrayList<>();
        for (Course c : TestCourses.all()) {
            names.add(c.startMarker());
            names.add(c.endMarker());
        }
        assertEquals(Arrays.asList(
                "TT R5 dense start", "TT R5 dense end", "TT R5 safe start", "TT R5 safe end",
                "TT R10 dense start", "TT R10 dense end", "TT R10 safe start", "TT R10 safe end",
                "TT R20 dense start", "TT R20 dense end", "TT R20 safe start", "TT R20 safe end",
                "TT R50 dense start", "TT R50 dense end", "TT R50 safe start", "TT R50 safe end",
                "TT S-curve dense start", "TT S-curve dense end", "TT S-curve safe start", "TT S-curve safe end",
                "TT Hairpin dense start", "TT Hairpin dense end", "TT Hairpin safe start", "TT Hairpin safe end",
                "TT Brake sparse start", "TT Brake sparse end", "TT Brake dense start", "TT Brake dense end"), names);
    }
}
