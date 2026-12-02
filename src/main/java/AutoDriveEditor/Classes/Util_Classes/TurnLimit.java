package AutoDriveEditor.Classes.Util_Classes;

/**
 * The turn a node of a new or resampled path may make, for the radius of the curve it sits on.
 * <p>
 * AutoDrive sets its corner speed from the turn at each node only, never from the radius
 * ({@code DrivePathModule.getMaxSpeedForAngle}; research note 2026-12-02). A fixed turn would let it
 * drive the Target speed through a 10 m bend. So the turn is chosen from a speed that is safe for
 * the radius: {@code v = min(Target speed, sqrt(a_lat x R))}, read backwards through AutoDrive's
 * rule ({@link TargetSpeed#turnDegreesFor}).
 * <ul>
 *   <li>Where the radius rule asks for a wider turn than the Target speed, the nodes aim at that
 *       turn itself: AutoDrive then drives the safe speed or a little slower, never faster.</li>
 *   <li>Elsewhere the Target speed rule holds as before: the nodes aim at 90 % of its turn, so none
 *       lands on it and AutoDrive keeps the Target speed.</li>
 * </ul>
 */
public final class TurnLimit {

    /** A starting value, to calibrate in game (research note 2026-12-02, section 7.1). */
    public static final double DEFAULT_LATERAL_ACCELERATION = 2.5;
    public static final double MIN_LATERAL_ACCELERATION = 1.0;
    public static final double MAX_LATERAL_ACCELERATION = 5.0;

    // the placement aims a little under the Target speed turn, so a node does not land on it
    private static final double MARGIN = 0.9;
    // a tight curve aims this much over its radius turn, so the even fit still reaches it
    private static final double OVERSHOOT = 1.1;

    private final double straightDegrees;
    // m/s², infinite for a limit that ignores the radius
    private final double lateralAcceleration;

    private TurnLimit(double straightDegrees, double lateralAcceleration) {
        this.straightDegrees = straightDegrees;
        this.lateralAcceleration = lateralAcceleration;
    }

    /** The Target speed rule with the radius rule on top. */
    public static TurnLimit of(int targetKmh, double lateralAcceleration) {
        return new TurnLimit(TargetSpeed.maxTurnDegrees(targetKmh), clampLateralAcceleration(lateralAcceleration));
    }

    /** One turn for every radius, as before radius-safe spacing. */
    public static TurnLimit fixed(double degrees) {
        return new TurnLimit(degrees, Double.POSITIVE_INFINITY);
    }

    public static double clampLateralAcceleration(double a) {
        if (Double.isNaN(a)) return DEFAULT_LATERAL_ACCELERATION;
        return Math.max(MIN_LATERAL_ACCELERATION, Math.min(MAX_LATERAL_ACCELERATION, a));
    }

    /** The Target speed turn, the limit on a straight or a wide curve. */
    public double straightDegrees() { return straightDegrees; }

    /** @return the speed safe on a curve of this radius, capped at the Target speed's (km/h) */
    public double safeKmh(double radius) {
        double target = TargetSpeed.speedForTurn(straightDegrees);
        return Math.min(target, 3.6 * Math.sqrt(lateralAcceleration * radius));
    }

    /**
     * @return the turn at which AutoDrive drives sqrt(a_lat x R); 0 for a fixed limit and for a
     * curve wide enough for 60 km/h, where AutoDrive does not slow down
     */
    public double radiusDegrees(double radius) {
        if (Double.isInfinite(lateralAcceleration) || Double.isInfinite(radius)) return 0;
        double kmh = 3.6 * Math.sqrt(lateralAcceleration * radius);
        double turn = TargetSpeed.turnDegreesFor(kmh);
        return turn <= TargetSpeed.NO_SLOWDOWN_DEGREES ? 0 : turn;
    }

    /**
     * @return the turn the nodes aim at on a curve of this radius; on a tight curve a little over
     * the radius turn, because fitting a whole number of links only shortens them
     */
    public double aimDegrees(double radius) {
        return Math.max(MARGIN * straightDegrees, OVERSHOOT * radiusDegrees(radius));
    }

    /** Whether curves start with a gentle entry (AdaptiveSpacing): only with the radius rule. */
    public boolean rampsCurveEntries() { return !Double.isInfinite(lateralAcceleration); }

    /** @return the turn above which a node's links are respaced: the aim plus the same margin */
    public double ceilingDegrees(double radius) {
        return Math.max(straightDegrees, OVERSHOOT * radiusDegrees(radius) / MARGIN);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof TurnLimit)) return false;
        TurnLimit t = (TurnLimit) o;
        return t.straightDegrees == straightDegrees && t.lateralAcceleration == lateralAcceleration;
    }

    @Override
    public int hashCode() {
        return Double.hashCode(straightDegrees) * 31 + Double.hashCode(lateralAcceleration);
    }

    @Override
    public String toString() {
        return "TurnLimit[" + straightDegrees + " deg, " + lateralAcceleration + " m/s2]";
    }
}
