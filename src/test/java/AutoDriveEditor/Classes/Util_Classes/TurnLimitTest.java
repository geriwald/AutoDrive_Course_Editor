package AutoDriveEditor.Classes.Util_Classes;

import org.junit.Test;

import static org.junit.Assert.*;

/** The turn a node may make for a curve's radius (speed view spec, revised 2026-12-02: radius-safe spacing). */
public class TurnLimitTest {

    private static final TurnLimit FIFTY = TurnLimit.of(50, 2.5);

    @Test
    public void theSafeSpeedIsTheSquareRootOfLateralAccelerationTimesRadius() {
        assertEquals(18.0, FIFTY.safeKmh(10), 1e-9);
        assertEquals(25.46, FIFTY.safeKmh(20), 0.01);
        assertEquals(40.25, FIFTY.safeKmh(50), 0.01);
        assertEquals("never above the Target speed", 50, FIFTY.safeKmh(500), 1e-9);
    }

    @Test
    public void theRadiusTurnIsAutoDrivesCornerSpeedReadBackwards() {
        // 5 + 25 x (1 - (v - 12) / 48)
        assertEquals(26.875, FIFTY.radiusDegrees(10), 1e-9);
        assertEquals(22.99, FIFTY.radiusDegrees(20), 0.01);
        assertEquals(15.29, FIFTY.radiusDegrees(50), 0.01);
        assertEquals("12 km/h and slower: 30 degrees", 30, FIFTY.radiusDegrees(3), 1e-9);
        assertEquals("a fixed limit has none", 0, TurnLimit.fixed(5).radiusDegrees(10), 0);
    }

    @Test
    public void aTightCurveAimsJustOverItsSafeTurnSoAutoDriveDrivesTheSafeSpeedOrSlower() {
        // 10 % over: fitting a whole number of links only shortens them, so the turns end at or over the safe turn
        assertEquals(1.1 * 26.875, FIFTY.aimDegrees(10), 1e-9);
        assertTrue(FIFTY.ceilingDegrees(10) > FIFTY.aimDegrees(10));
        assertEquals("respaced above the aim / 0.9, as for the Target speed", 1.1 * 26.875 / 0.9, FIFTY.ceilingDegrees(10), 1e-9);
    }

    @Test
    public void aWideCurveKeepsTheTargetSpeedRuleWithItsNinetyPercentMargin() {
        double fifty = TargetSpeed.maxTurnDegrees(50);
        assertEquals(0.9 * fifty, FIFTY.aimDegrees(1000), 1e-9);
        assertEquals(fifty, FIFTY.ceilingDegrees(1000), 1e-9);
        assertEquals(0.9 * fifty, FIFTY.aimDegrees(Double.POSITIVE_INFINITY), 1e-9);
    }

    @Test
    public void theAimIsContinuousWhereTheTwoRulesMeet() {
        double prev = FIFTY.aimDegrees(1);
        for (double r = 1.05; r < 400; r += 0.05) {
            double aim = FIFTY.aimDegrees(r);
            assertTrue("aim falls with the radius at " + r, aim <= prev + 1e-9);
            assertTrue("no jump at " + r, prev - aim < 0.2);
            prev = aim;
        }
    }

    @Test
    public void aFixedLimitIgnoresTheRadius() {
        TurnLimit fixed = TurnLimit.fixed(5);
        assertEquals(4.5, fixed.aimDegrees(10), 1e-9);
        assertEquals(5, fixed.ceilingDegrees(10), 1e-9);
        assertEquals(5, fixed.straightDegrees(), 1e-9);
        assertFalse("and keeps the old placement, without the gentle entry", fixed.rampsCurveEntries());
        assertTrue(FIFTY.rampsCurveEntries());
    }

    @Test
    public void noLimitStillSlowsDownForATightCurve() {
        TurnLimit none = TurnLimit.of(TargetSpeed.NO_LIMIT, 2.5);
        assertEquals(4.5, none.aimDegrees(10000), 1e-9);
        assertEquals(1.1 * 26.875, none.aimDegrees(10), 1e-9);
        assertEquals("wide enough for 60 km/h: no radius turn", 0, none.radiusDegrees(112), 1e-9);
    }

    @Test
    public void moreLateralAccelerationAllowsAFasterCurve() {
        assertTrue(TurnLimit.of(50, 5).aimDegrees(10) < FIFTY.aimDegrees(10));
        assertTrue(TurnLimit.of(50, 1).aimDegrees(10) > FIFTY.aimDegrees(10));
    }

    @Test
    public void theLateralAccelerationIsClampedFromOneToFive() {
        assertEquals(2.5, TurnLimit.DEFAULT_LATERAL_ACCELERATION, 0);
        assertEquals(1.0, TurnLimit.clampLateralAcceleration(0.2), 0);
        assertEquals(5.0, TurnLimit.clampLateralAcceleration(9), 0);
        assertEquals(3.2, TurnLimit.clampLateralAcceleration(3.2), 1e-9);
        assertEquals(2.5, TurnLimit.clampLateralAcceleration(Double.NaN), 0);
    }

    @Test
    public void equalLimitsAreEqual() {
        assertEquals(TurnLimit.of(50, 2.5), TurnLimit.of(50, 2.5));
        assertNotEquals(TurnLimit.of(50, 2.5), TurnLimit.of(50, 3));
        assertEquals(TurnLimit.of(50, 2.5).hashCode(), TurnLimit.of(50, 2.5).hashCode());
    }
}
