package AutoDriveEditor.GUI.Speed;

import java.awt.*;

/**
 * The speed view's colours. A sequential ramp (ColorBrewer YlOrRd): light yellow at 60 km/h,
 * through orange to red at 12 km/h, dark red at 3 km/h, so lightness alone orders the speeds for
 * every colour vision; no limit is a cool steel blue, apart from the whole ramp.
 */
public final class SpeedRamp {

    /** nodes where AutoDrive does not slow down (turns under 5 degrees) */
    public static final Color NO_LIMIT = new Color(0x9FB7CC);

    /** the speeds the legend marks, fastest first; AutoDrive's corner speeds are 60 to 12, or 3 */
    public static final int[] TICKS = {60, 48, 36, 24, 12, 3};

    private static final Color[] STOPS = {
            new Color(0xFED976), new Color(0xFEB24C), new Color(0xFD8D3C),
            new Color(0xFC4E2A), new Color(0xE31A1C), new Color(0x800026)};

    private SpeedRamp() {}

    /** @return the node colour for a corner speed in km/h, {@link #NO_LIMIT} for an infinite one */
    public static Color colourOf(double kmh) {
        if (kmh == Double.POSITIVE_INFINITY) return NO_LIMIT;
        if (kmh >= TICKS[0]) return STOPS[0];
        for (int i = 1; i < TICKS.length; i++) {
            if (kmh >= TICKS[i]) {
                double t = (TICKS[i - 1] - kmh) / (TICKS[i - 1] - TICKS[i]);
                return blend(STOPS[i - 1], STOPS[i], t);
            }
        }
        return STOPS[STOPS.length - 1];
    }

    private static Color blend(Color a, Color b, double t) {
        return new Color(mix(a.getRed(), b.getRed(), t), mix(a.getGreen(), b.getGreen(), t), mix(a.getBlue(), b.getBlue(), t));
    }

    private static int mix(int a, int b, double t) {
        return (int) Math.round(a + (b - a) * t);
    }

    /** @return the speed in whole km/h, as the hover box and the legend write it */
    public static String kmhText(double kmh) {
        return String.valueOf(Math.round(kmh));
    }
}
