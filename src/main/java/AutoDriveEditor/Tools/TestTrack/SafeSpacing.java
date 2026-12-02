package AutoDriveEditor.Tools.TestTrack;

/**
 * Radius-safe node spacing on an arc (research note 2026-12-02, section 7.1.1): the speed a
 * vehicle can hold on the radius, {@code v = min(50 km/h, sqrt(2.5 m/s² · R))}, turned into the
 * node turn at which AutoDrive's corner rule allows that speed, then into a chord
 * {@code 2R·sin(a/2)} no longer than {@link #MAX_SPACING}.
 * <p>
 * AutoDrive's corner rule ({@code DrivePathModule.getMaxSpeedForAngle}, Corner speed 100 %):
 * under 5 degrees no limit; 5 to 30 degrees from 60 down to 12 km/h, linear; 12 km/h up to
 * 50 degrees; 3 km/h beyond.
 */
public final class SafeSpacing {

    /** The lateral acceleration a vehicle holds in a curve, m/s² (a starting value, to calibrate). */
    public static final double LATERAL_ACCEL = 2.5;
    public static final double MAX_KMH = 50;
    /** AutoDrive's recorder never places two nodes further apart than this. */
    public static final double MAX_SPACING = 12;

    private SafeSpacing() {}

    /** The speed a vehicle can hold on the radius, km/h. */
    public static double safeKmh(double radius) {
        return Math.min(MAX_KMH, 3.6 * Math.sqrt(LATERAL_ACCEL * radius));
    }

    /** The node turn at which AutoDrive drives at the speed, degrees (5 at 60 km/h and over, 30 at 12 km/h and under). */
    public static double adTurnDegrees(double kmh) {
        if (kmh >= 60) return 5;
        if (kmh <= 12) return 30;
        return 5 + 25 * (1 - (kmh - 12) / 48);
    }

    /** AutoDrive's speed limit for a node turn, km/h; infinite under 5 degrees. */
    public static double adSpeedKmh(double turnDegrees) {
        if (turnDegrees < 5) return Double.POSITIVE_INFINITY;
        if (turnDegrees <= 30) return 12 + 48 * (1 - (turnDegrees - 5) / 25);
        if (turnDegrees < 50) return 12;
        return 3;
    }

    /** The chord of an arc of the radius that turns by the angle. */
    public static double chord(double radius, double turnDegrees) {
        return 2 * radius * Math.sin(Math.toRadians(turnDegrees) / 2);
    }

    /** The node turn the radius asks for, before the arc is cut into whole links. */
    public static double targetTurnDegrees(double radius) {
        double a = adTurnDegrees(safeKmh(radius));
        double cap = Math.toDegrees(2 * Math.asin(Math.min(1, MAX_SPACING / (2 * radius))));
        return Math.min(a, cap);
    }

    /**
     * The number of equal links of an arc: the nearest to the target turn, never a turn over
     * 30 degrees (the slowest step of AutoDrive's corner rule before 3 km/h), never a chord over
     * {@link #MAX_SPACING}.
     */
    public static int arcLinks(double radius, double sweepDegrees) {
        double a = adTurnDegrees(safeKmh(radius));
        int n = Math.max(1, (int) Math.round(sweepDegrees / a));
        n = Math.max(n, (int) Math.ceil(sweepDegrees / 30 - 1e-9));
        double cap = Math.toDegrees(2 * Math.asin(Math.min(1, MAX_SPACING / (2 * radius))));
        return Math.max(n, (int) Math.ceil(sweepDegrees / cap - 1e-9));
    }
}
