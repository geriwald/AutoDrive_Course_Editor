package AutoDriveEditor.Classes.Util_Classes;

/**
 * The Target speed setting: the speed AutoDrive should keep through the bends of new and
 * resampled paths, turned into the largest turn allowed at a node.
 * <p>
 * AutoDrive's corner speed (FS25_AutoDrive, {@code DrivePathModule.getMaxSpeedForAngle}): under
 * 5 degrees no limit; 5 to 30 degrees from 60 down to 12 km/h, linear; then 12 km/h and slower.
 * The turn for a speed is that rule read backwards, with AutoDrive's Corner speed at 100 %.
 */
public final class TargetSpeed {

    /** No slowdown at all: every turn under 5 degrees. */
    public static final int NO_LIMIT = 0;
    public static final int[] CHOICES = {NO_LIMIT, 60, 50, 40, 30, 20};
    public static final int DEFAULT = 50;

    static final double NO_SLOWDOWN_DEGREES = 5;
    private static final double SLOWEST_RAMP_DEGREES = 30;
    private static final double FASTEST_KMH = 60;
    private static final double SLOWEST_RAMP_KMH = 12;

    private TargetSpeed() {}

    /** @return the turn at a node AutoDrive drives at the speed or faster; reaching it slows down */
    public static double maxTurnDegrees(int kmh) {
        if (kmh <= NO_LIMIT) return NO_SLOWDOWN_DEGREES;
        return turnDegreesFor(kmh);
    }

    /** @return the turn at which AutoDrive drives this speed: 5 degrees from 60 km/h up, 30 degrees at 12 km/h and below */
    public static double turnDegreesFor(double kmh) {
        if (kmh >= FASTEST_KMH) return NO_SLOWDOWN_DEGREES;
        if (kmh <= SLOWEST_RAMP_KMH) return SLOWEST_RAMP_DEGREES;
        double ramp = 1 - (kmh - SLOWEST_RAMP_KMH) / (FASTEST_KMH - SLOWEST_RAMP_KMH);
        return NO_SLOWDOWN_DEGREES + (SLOWEST_RAMP_DEGREES - NO_SLOWDOWN_DEGREES) * ramp;
    }

    /** @return AutoDrive's speed at this turn on the 5 to 30 degree ramp; unlimited at 5 degrees and under */
    public static double speedForTurn(double degrees) {
        if (degrees <= NO_SLOWDOWN_DEGREES) return Double.POSITIVE_INFINITY;
        double ramp = Math.min(1, (degrees - NO_SLOWDOWN_DEGREES) / (SLOWEST_RAMP_DEGREES - NO_SLOWDOWN_DEGREES));
        return SLOWEST_RAMP_KMH + (FASTEST_KMH - SLOWEST_RAMP_KMH) * (1 - ramp);
    }

    /** @return the choice nearest a saved value; zero and below mean no limit */
    public static int snap(int kmh) {
        if (kmh <= NO_LIMIT) return NO_LIMIT;
        int best = CHOICES[1];
        for (int c : CHOICES) if (c != NO_LIMIT && Math.abs(c - kmh) < Math.abs(best - kmh)) best = c;
        return best;
    }
}
