package AutoDriveEditor.GUI.Checks;

import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class CurveTurnsTest {

    private static Point2D p(double x, double z) { return new Point2D.Double(x, z); }
    private static final List<Point2D> NONE = Collections.emptyList();

    @Test
    public void aStraightCurveHasNoSlowDown() {
        double[] speeds = CurveTurns.speeds(CurveTurns.turns(Arrays.asList(p(0, 0), p(10, 0), p(20, 0), p(30, 0)), NONE, NONE, NONE, NONE, false));
        for (double s : speeds) assertEquals(Double.POSITIVE_INFINITY, s, 0);
    }

    @Test
    public void aRightAngleInTheCurveSlowsTo3Kmh() {
        double[] turns = CurveTurns.turns(Arrays.asList(p(0, 0), p(10, 0), p(10, 10)), NONE, NONE, NONE, NONE, false);
        assertEquals(90, turns[1], 1e-9);
        assertEquals(3, CurveTurns.speeds(turns)[1], 0);
        // the open ends have no arrival or no way on: no turn there
        assertEquals(0, turns[0], 0);
        assertEquals(0, turns[2], 0);
    }

    @Test
    public void anEvenArcGivesTheSameSpeedAtEveryInnerNode() {
        // quarter circle, radius 50, 16 segments: about 5.6 degrees at each inner node
        List<Point2D> arc = new ArrayList<>();
        for (int i = 0; i <= 16; i++) {
            double a = Math.PI / 2 * i / 16;
            arc.add(p(50 * Math.cos(a), 50 * Math.sin(a)));
        }
        double[] speeds = CurveTurns.speeds(CurveTurns.turns(arc, NONE, NONE, NONE, NONE, false));
        for (int i = 1; i < 16; i++) {
            assertEquals(speeds[1], speeds[i], 1e-6);
            assertTrue(speeds[i] > 12 && speeds[i] < 60);
        }
    }

    @Test
    public void theStartJunctionCountsTheTurnFromAnExistingArrival() {
        // a road arrives at the start from the west, the curve leaves to the north
        List<Point2D> curve = Arrays.asList(p(0, 0), p(0, 10), p(0, 20));
        double[] turns = CurveTurns.turns(curve, Collections.singletonList(p(-10, 0)), NONE, NONE, NONE, false);
        assertEquals(90, turns[0], 1e-9);
    }

    @Test
    public void aStraightExistingContinuationIsTheGentlestWayOnAtTheStart() {
        // same as above, but the road also goes on straight to the east: no turn is forced at the start
        List<Point2D> curve = Arrays.asList(p(0, 0), p(0, 10), p(0, 20));
        double[] turns = CurveTurns.turns(curve, Collections.singletonList(p(-10, 0)), Collections.singletonList(p(10, 0)), NONE, NONE, false);
        assertEquals(0, turns[0], 1e-9);
    }

    @Test
    public void theEndJunctionCountsTheTurnOntoAnExistingRoad() {
        // the curve arrives from the west, the only way on goes north
        List<Point2D> curve = Arrays.asList(p(-20, 0), p(-10, 0), p(0, 0));
        double[] turns = CurveTurns.turns(curve, NONE, NONE, NONE, Collections.singletonList(p(0, 10)), false);
        assertEquals(90, turns[2], 1e-9);
    }

    @Test
    public void aTwoWayCurveIsCheckedInBothDirections() {
        // the existing road leaves the start to the east; driving the curve back, it is a right angle
        List<Point2D> curve = Arrays.asList(p(0, 0), p(0, 10), p(0, 20));
        double[] oneWay = CurveTurns.turns(curve, NONE, Collections.singletonList(p(10, 0)), NONE, NONE, false);
        double[] twoWay = CurveTurns.turns(curve, NONE, Collections.singletonList(p(10, 0)), NONE, NONE, true);
        assertEquals(0, oneWay[0], 1e-9);
        assertEquals(90, twoWay[0], 1e-9);
    }

    @Test
    public void theSlowestNodeIsTheSharpestTurn() {
        double[] turns = {0, 8, 38, 12, 0};
        assertEquals(2, CurveTurns.slowestIndex(turns));
        assertEquals(-1, CurveTurns.slowestIndex(new double[]{0, 2, 4.9, 0}));
    }

    @Test
    public void speedBandsFollowTheCornerSpeeds() {
        assertEquals(CurveTurns.Band.NONE, CurveTurns.band(Double.POSITIVE_INFINITY));
        assertEquals(CurveTurns.Band.SLOWER, CurveTurns.band(60));
        assertEquals(CurveTurns.Band.SLOWER, CurveTurns.band(12.5));
        assertEquals(CurveTurns.Band.SLOW, CurveTurns.band(12));
        assertEquals(CurveTurns.Band.CRAWL, CurveTurns.band(3));
    }
}
