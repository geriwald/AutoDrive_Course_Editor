package AutoDriveEditor.Classes.Curves;

import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.*;

public class AdaptiveSpacingTest {

    private static final double LIMIT = AdaptiveSpacing.MAX_TURN_DEGREES;
    private static final double MIN = AdaptiveSpacing.MIN_SPACING;

    private static Point2D p(double x, double z) { return new Point2D.Double(x, z); }

    // an arc of radius r around the origin, sweeping the given degrees from (r, 0)
    private static AdaptiveSpacing.Path arc(double r, double sweepDegrees) {
        double sweep = Math.toRadians(sweepDegrees);
        return t -> p(r * Math.cos(t * sweep), r * Math.sin(t * sweep));
    }

    private static AdaptiveSpacing.Path bezier(Point2D... controls) {
        List<Point2D> list = Arrays.asList(controls);
        return t -> CurveSpacing.bezierPoint(list, t);
    }

    // start, intermediates, end
    private static List<Point2D> chain(AdaptiveSpacing.Path path, List<Point2D> inner) {
        List<Point2D> all = new ArrayList<>();
        all.add(path.at(0));
        all.addAll(inner);
        all.add(path.at(1));
        return all;
    }

    private static double maxInnerTurn(List<Point2D> chain) {
        double max = 0;
        for (int i = 1; i + 1 < chain.size(); i++) max = Math.max(max, AdaptiveSpacing.turnDegrees(chain.get(i - 1), chain.get(i), chain.get(i + 1)));
        return max;
    }

    private static double minGap(List<Point2D> chain) {
        double min = Double.MAX_VALUE;
        for (int i = 1; i < chain.size(); i++) min = Math.min(min, chain.get(i).distance(chain.get(i - 1)));
        return min;
    }

    private static double maxGap(List<Point2D> chain) {
        double max = 0;
        for (int i = 1; i < chain.size(); i++) max = Math.max(max, chain.get(i).distance(chain.get(i - 1)));
        return max;
    }

    @Test
    public void anArcWideEnoughForTheMinimumKeepsEveryTurnBelowFiveDegrees() {
        // R x 5 degrees (in radians) >= 1 m: from R = 11.46 m
        for (double r : new double[]{11.5, 12, 15, 20, 50, 100, 300}) {
            for (double sweep : new double[]{45, 90, 180, 270}) {
                for (double spacing : new double[]{1, 1.5, 2.5, 5, 10, 12}) {
                    AdaptiveSpacing.Path path = arc(r, sweep);
                    List<Point2D> nodes = chain(path, AdaptiveSpacing.intermediates(path, spacing, 2));
                    String what = "R " + r + " sweep " + sweep + " spacing " + spacing;
                    assertTrue(what + ": " + maxInnerTurn(nodes), maxInnerTurn(nodes) < LIMIT);
                    for (Point2D n : nodes) assertEquals(what + ": the nodes stay on the curve", r, n.distance(0, 0), 1e-9);
                }
            }
        }
    }

    @Test
    public void aTightArcStopsAtTheMinimumSpacing() {
        // R = 1 m: even 0.25 m links turn by more than 5 degrees
        AdaptiveSpacing.Path path = arc(1, 180);
        List<Point2D> nodes = chain(path, AdaptiveSpacing.intermediates(path, 10, 2));
        assertTrue("never below the minimum: " + minGap(nodes), minGap(nodes) >= MIN * 0.99);
        assertTrue("down to the minimum: " + maxGap(nodes), maxGap(nodes) < MIN * 1.1);
        assertTrue(maxInnerTurn(nodes) >= LIMIT);
    }

    @Test
    public void aStraightLineKeepsTheSliderSpacing() {
        AdaptiveSpacing.Path line = bezier(p(0, 0), p(100, 0));
        List<Point2D> inner = AdaptiveSpacing.intermediates(line, 10, 1);
        assertEquals(9, inner.size());
        for (int i = 0; i < inner.size(); i++) {
            assertEquals(10 * (i + 1), inner.get(i).getX(), 1e-9);
            assertEquals(0, inner.get(i).getY(), 1e-9);
        }
    }

    @Test
    public void aShortStraightLineHasNoIntermediateNode() {
        assertEquals(0, AdaptiveSpacing.intermediates(bezier(p(0, 0), p(8, 0)), 10, 1).size());
    }

    @Test
    public void theSpacingNeverExceedsTheSlider() {
        Random random = new Random(42);
        for (int k = 0; k < 200; k++) {
            Point2D[] controls = new Point2D[2 + random.nextInt(4)];
            for (int i = 0; i < controls.length; i++) controls[i] = p(random.nextDouble() * 200, random.nextDouble() * 200);
            double spacing = 1 + random.nextInt(23) * 0.5;
            AdaptiveSpacing.Path path = bezier(controls);
            List<Point2D> nodes = chain(path, AdaptiveSpacing.intermediates(path, spacing, 1));
            assertTrue("curve " + k + " spacing " + spacing + ": " + maxGap(nodes), maxGap(nodes) <= spacing + 1e-6);
        }
    }

    @Test
    public void aStraightLineWhoseLengthIsNotAMultipleIsSplitBelowTheSlider() {
        // 14 m at 10 m: two links of 7 m, not one of 14 m
        List<Point2D> inner = AdaptiveSpacing.intermediates(bezier(p(0, 0), p(14, 0)), 10, 1);
        assertEquals(1, inner.size());
        assertEquals(7, inner.get(0).getX(), 1e-9);
    }

    @Test
    public void theSpacingTightensOnlyWhereTheCurveTurns() {
        // a long straight stretch, then a sharp bend at its end
        AdaptiveSpacing.Path path = bezier(p(0, 0), p(200, 0), p(200, 0), p(200, 30));
        List<Point2D> nodes = chain(path, AdaptiveSpacing.intermediates(path, 10, 2));
        assertTrue(maxInnerTurn(nodes) < LIMIT);
        double straightGap = 0;
        for (int i = 1; i < nodes.size() && nodes.get(i).getX() < 80; i++) straightGap = Math.max(straightGap, nodes.get(i).distance(nodes.get(i - 1)));
        assertTrue("the straight part keeps a long spacing: " + straightGap, straightGap > 5);
        assertTrue("the bend is tight", minGap(nodes) < 2);
    }

    // Geraud's hairpin: 40 m straight, a half turn of radius 8 m, 40 m straight back, by arc length
    private static AdaptiveSpacing.Path hairpin() {
        double tail = 40, r = 8, bend = Math.PI * r, total = 2 * tail + bend;
        return t -> {
            double s = t * total;
            if (s <= tail) return p(s, 0);
            if (s <= tail + bend) {
                double a = (s - tail) / r;
                return p(tail + r * Math.sin(a), r - r * Math.cos(a));
            }
            return p(tail - (s - tail - bend), 2 * r);
        };
    }

    private static void assertSmoothGrading(String what, List<Point2D> nodes) {
        for (int i = 2; i < nodes.size(); i++) {
            double a = nodes.get(i - 1).distance(nodes.get(i - 2)), b = nodes.get(i).distance(nodes.get(i - 1));
            assertTrue(what + ": links " + a + " then " + b, Math.max(a, b) / Math.min(a, b) <= 2.0 + 1e-9);
        }
    }

    @Test
    public void aHairpinIsDenseOnlyInItsBend() {
        AdaptiveSpacing.Path path = hairpin();
        List<Point2D> nodes = chain(path, AdaptiveSpacing.intermediates(path, 12, 2));
        assertTrue("every turn under 5 degrees: " + maxInnerTurn(nodes), maxInnerTurn(nodes) < LIMIT);
        assertTrue(minGap(nodes) >= MIN * 0.99);
        // far from the bend (x < 15 m) the straight tails get long links
        for (int i = 1; i < nodes.size(); i++) {
            if (nodes.get(i).getX() < 15 && nodes.get(i - 1).getX() < 15) {
                assertTrue("tail link " + nodes.get(i - 1) + " " + nodes.get(i), nodes.get(i).distance(nodes.get(i - 1)) >= 6);
            }
        }
        assertSmoothGrading("hairpin", nodes);
        assertTrue("node count " + nodes.size(), nodes.size() < 70);
    }

    @Test
    public void aBezierHairpinKeepsLongLinksOnItsGentleTails() {
        // a 4 m radius at the tip (still above 0.25 m / 5 degrees), tails of radius over 140 m
        AdaptiveSpacing.Path path = bezier(p(0, 0), p(55, 0), p(55, 24), p(0, 24));
        List<Point2D> nodes = chain(path, AdaptiveSpacing.intermediates(path, 12, 2));
        assertTrue("every turn under 5 degrees: " + maxInnerTurn(nodes), maxInnerTurn(nodes) < LIMIT);
        for (int i = 1; i < nodes.size(); i++) {
            if (nodes.get(i).getX() < 10 && nodes.get(i - 1).getX() < 10) {
                assertTrue("tail link " + nodes.get(i - 1) + " " + nodes.get(i), nodes.get(i).distance(nodes.get(i - 1)) >= 6);
            }
        }
        assertSmoothGrading("bezier hairpin", nodes);
    }

    @Test
    public void aTargetSpeedOfFiftyRoughlyHalvesTheNodesOfABend() {
        AdaptiveSpacing.Path path = arc(30, 180);
        int noLimit = AdaptiveSpacing.intermediates(path, 12, 2, AdaptiveSpacing.DEFAULT_SAMPLES, AutoDriveEditor.Classes.Util_Classes.TargetSpeed.maxTurnDegrees(0)).size();
        double fifty = AutoDriveEditor.Classes.Util_Classes.TargetSpeed.maxTurnDegrees(50);
        List<Point2D> nodes = chain(path, AdaptiveSpacing.intermediates(path, 12, 2, AdaptiveSpacing.DEFAULT_SAMPLES, fifty));
        double ratio = (nodes.size() - 2) / (double) noLimit;
        assertTrue("ratio " + ratio, ratio > 0.4 && ratio < 0.6);
        assertTrue("turns under the 50 km/h angle: " + maxInnerTurn(nodes), maxInnerTurn(nodes) < fifty);
        assertTrue("but above 5 degrees", maxInnerTurn(nodes) > LIMIT);
    }

    @Test
    public void theThreeArgumentFormKeepsTheFiveDegreeLimit() {
        AdaptiveSpacing.Path path = arc(30, 180);
        assertEquals(AdaptiveSpacing.intermediates(path, 12, 2, AdaptiveSpacing.DEFAULT_SAMPLES, LIMIT), AdaptiveSpacing.intermediates(path, 12, 2));
    }

    @Test
    public void theResultIsDeterministic() {
        AdaptiveSpacing.Path path = bezier(p(0, 0), p(60, 80), p(-20, 40), p(50, 10));
        assertEquals(AdaptiveSpacing.intermediates(path, 7.5, 2), AdaptiveSpacing.intermediates(path, 7.5, 2));
    }

    @Test
    public void aCurveKeepsAtLeastTheMinimumNumberOfSegments() {
        assertEquals(1, AdaptiveSpacing.intermediates(bezier(p(0, 0), p(2, 0), p(4, 0)), 10, 2).size());
    }

    @Test
    public void turnDegreesIsTheAngleBetweenTheTwoLinks() {
        assertEquals(0, AdaptiveSpacing.turnDegrees(p(0, 0), p(1, 0), p(2, 0)), 1e-9);
        assertEquals(90, AdaptiveSpacing.turnDegrees(p(0, 0), p(1, 0), p(1, 1)), 1e-9);
        assertEquals(45, AdaptiveSpacing.turnDegrees(p(0, 0), p(1, 0), p(2, 1)), 1e-9);
    }

    @Test
    public void aFiveHundredMetreCurveIsRespacedWellUnderAFrame() {
        AdaptiveSpacing.Path path = bezier(p(0, 0), p(400, 300), p(-200, 300), p(250, 0), p(300, 40));
        for (int i = 0; i < 30; i++) AdaptiveSpacing.intermediates(path, 1 + (i % 12), 2); // warm-up
        long[] times = new long[21];
        for (int i = 0; i < times.length; i++) {
            long start = System.nanoTime();
            AdaptiveSpacing.intermediates(path, i % 2 == 0 ? 12 : 1, 2);
            times[i] = System.nanoTime() - start;
        }
        Arrays.sort(times);
        double medianMs = times[times.length / 2] / 1e6;
        assertTrue("median " + medianMs + " ms", medianMs < 8);
    }

    @Test
    public void theDefaultSampleCountGivesTheSameNodesAsBefore() {
        AdaptiveSpacing.Path path = bezier(p(0, 0), p(60, 80), p(-20, 40), p(50, 10));
        assertEquals(AdaptiveSpacing.intermediates(path, 7.5, 2),
                AdaptiveSpacing.intermediates(path, 7.5, 2, AdaptiveSpacing.DEFAULT_SAMPLES));
    }

    @Test
    public void aLargeSampleCountKeepsTheRules() {
        // a 1 km road with 40 gentle waves: measured with 64 samples per wave
        AdaptiveSpacing.Path path = t -> p(1000 * t, 2 * Math.sin(t * 40 * 2 * Math.PI));
        List<Point2D> all = chain(path, AdaptiveSpacing.intermediates(path, 12, 1, 64 * 40));
        assertTrue(maxGap(all) <= 12 + 1e-6);
        assertTrue(minGap(all) >= MIN - 1e-6);
        assertTrue(maxInnerTurn(all) < LIMIT);
    }
}
