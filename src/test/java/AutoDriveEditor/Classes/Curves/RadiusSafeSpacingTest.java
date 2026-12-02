package AutoDriveEditor.Classes.Curves;

import AutoDriveEditor.Classes.Util_Classes.TurnLimit;
import AutoDriveEditor.GUI.Checks.NetworkChecks;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Radius-safe spacing (speed view spec, revised 2026-12-02): on a curve of radius R the node turn
 * is chosen so that AutoDrive drives at most sqrt(a_lat x R), with a gentle entry from a straight.
 */
public class RadiusSafeSpacingTest {

    private static final TurnLimit FIFTY = TurnLimit.of(50, 2.5);
    private static final double APPROACH = 60;

    // a straight approach along +x to (0, 0), a 90 degree left arc of radius r, a straight exit along +z
    static AdaptiveSpacing.Path bend(double r) {
        double arc = r * Math.PI / 2, total = APPROACH + arc + APPROACH;
        return t -> {
            double s = t * total;
            if (s <= APPROACH) return new Point2D.Double(s - APPROACH, 0);
            if (s <= APPROACH + arc) {
                double phi = (s - APPROACH) / r;
                return new Point2D.Double(r * Math.sin(phi), r - r * Math.cos(phi));
            }
            return new Point2D.Double(r, r + (s - APPROACH - arc));
        };
    }

    static List<Point2D> nodes(double r, TurnLimit limit) {
        AdaptiveSpacing.Path path = bend(r);
        List<Point2D> all = new ArrayList<>();
        all.add(path.at(0));
        all.addAll(AdaptiveSpacing.intermediates(path, 12, 2, AdaptiveSpacing.DEFAULT_SAMPLES, limit));
        all.add(path.at(1));
        return all;
    }

    private static double[] turns(List<Point2D> n) {
        double[] t = new double[n.size()];
        for (int i = 1; i + 1 < n.size(); i++) t[i] = AdaptiveSpacing.turnDegrees(n.get(i - 1), n.get(i), n.get(i + 1));
        return t;
    }

    private static double slowestKmh(List<Point2D> n) {
        double slowest = Double.POSITIVE_INFINITY;
        for (double t : turns(n)) slowest = Math.min(slowest, NetworkChecks.cornerSpeedKmh(t));
        return slowest;
    }

    // the mean link length well inside the arc (between 30 % and 70 % of its sweep)
    private static double midArcLink(List<Point2D> n, double r) {
        double sum = 0;
        int count = 0;
        for (int i = 1; i < n.size(); i++) {
            Point2D a = n.get(i - 1), b = n.get(i);
            double pa = Math.atan2(a.getX(), r - a.getY()), pb = Math.atan2(b.getX(), r - b.getY());
            double lo = Math.toRadians(20), hi = Math.toRadians(70);
            if (a.getX() > 0 && b.getY() < r && pa >= lo && pb <= hi) {
                sum += a.distance(b);
                count++;
            }
        }
        assertTrue("links inside the arc", count > 0);
        return sum / count;
    }

    @Test
    public void aTenMetreCurveIsDrivenAtEighteenKmhOrSlower() {
        List<Point2D> n = nodes(10, FIFTY);
        double v = slowestKmh(n);
        assertTrue("AD speed " + v, v <= 18.5 && v >= 12.5);
        assertEquals(2 * 10 * Math.sin(Math.toRadians(26.875 / 2)), midArcLink(n, 10), 0.3);
    }

    @Test
    public void aTwentyMetreCurveIsDrivenAtTwentyFiveKmhOrSlower() {
        List<Point2D> n = nodes(20, FIFTY);
        double v = slowestKmh(n);
        assertTrue("AD speed " + v, v <= 26 && v >= 20);
        assertEquals(2 * 20 * Math.sin(Math.toRadians(22.99 / 2)), midArcLink(n, 20), 0.5);
    }

    @Test
    public void aFiftyMetreCurveIsCappedByTheMaxNodeSpacing() {
        List<Point2D> n = nodes(50, FIFTY);
        double v = slowestKmh(n);
        // the safe turn wants 13.3 m links (14.6 m with the 10 % aim); 12 m links turn 13.8 degrees, about 43 km/h
        assertTrue("AD speed " + v, v <= 45 && v >= 38);
        assertEquals(12, midArcLink(n, 50), 0.6);
    }

    @Test
    public void theOldRuleDroveEveryCurveAtAboutFiftyKmh() {
        // the bug this fixes: the Target speed alone gives the same turn on every radius
        TurnLimit old = TurnLimit.fixed(AutoDriveEditor.Classes.Util_Classes.TargetSpeed.maxTurnDegrees(50));
        for (double r : new double[]{10, 20}) assertTrue("r " + r, slowestKmh(nodes(r, old)) > 50);
    }

    @Test
    public void theApproachStraightStaysSparse() {
        for (double r : new double[]{10, 20, 50}) {
            List<Point2D> n = nodes(r, FIFTY);
            for (int i = 1; i < n.size(); i++) {
                Point2D a = n.get(i - 1), b = n.get(i);
                if (b.getY() == 0 && b.getX() < -30) assertTrue("r " + r + " link to x " + b.getX() + ": " + a.distance(b), a.distance(b) > 11);
            }
        }
    }

    @Test
    public void theTurnRisesOverTwoNodesWhenTheCurveStarts() {
        for (double r : new double[]{10, 20, 50}) {
            double[] t = turns(nodes(r, FIFTY));
            double peak = 0;
            for (double v : t) peak = Math.max(peak, v);
            int full = 0;
            while (t[full] < 0.9 * peak) full++;
            assertTrue("r " + r + ": two nodes before the first full turn", full >= 3);
            double a = t[full - 2], b = t[full - 1];
            String seq = "r " + r + ": " + t[full - 3] + ", " + a + ", " + b + ", " + t[full];
            assertTrue(seq, t[full - 3] < a && a < b);
            assertTrue(seq, a >= 0.15 * peak && a <= 0.6 * peak);
            assertTrue(seq, b >= 0.45 * peak && b < 0.9 * peak);
        }
    }

    @Test
    public void aFixedLimitPlacesTheSameNodesAsBefore() {
        AdaptiveSpacing.Path path = bend(20);
        double fifty = AutoDriveEditor.Classes.Util_Classes.TargetSpeed.maxTurnDegrees(50);
        assertEquals(AdaptiveSpacing.intermediates(path, 12, 2, AdaptiveSpacing.DEFAULT_SAMPLES, fifty),
                AdaptiveSpacing.intermediates(path, 12, 2, AdaptiveSpacing.DEFAULT_SAMPLES, TurnLimit.fixed(fifty)));
    }
}
