package AutoDriveEditor.Classes.Util_Classes;

import java.util.Locale;

/**
 * The node spacing setting (Max node spacing, key LinearLineNodeDistance): its range, and the
 * steps of its slider in Settings › Connections. Pure rules, free of Swing and editor state.
 */
public final class NodeSpacing {

    public static final double MIN = 1.0;
    /** AutoDrive's recorder never places two nodes further apart than this. */
    public static final double MAX = 12.0;
    /** Below this spacing the slider moves in {@link #FINE_STEP}s, above it in whole metres. */
    public static final double FINE_LIMIT = 5.0;
    public static final double FINE_STEP = 0.5;

    private NodeSpacing() {}

    public static double clamp(double value) {
        return Math.min(MAX, Math.max(MIN, value));
    }

    // slider positions: every half metre from MIN to FINE_LIMIT, then every whole metre to MAX
    private static final int FINE_POSITIONS = (int) Math.round((FINE_LIMIT - MIN) / FINE_STEP);
    public static final int SLIDER_MAX_INDEX = FINE_POSITIONS + (int) Math.round(MAX - FINE_LIMIT);

    /** The slider position of a spacing, the nearest step for a value between steps. */
    public static int toSliderIndex(double spacing) {
        double v = clamp(spacing);
        if (v <= FINE_LIMIT) return (int) Math.round((v - MIN) / FINE_STEP);
        return FINE_POSITIONS + (int) Math.round(v - FINE_LIMIT);
    }

    public static double fromSliderIndex(int index) {
        if (index <= FINE_POSITIONS) return clamp(MIN + index * FINE_STEP);
        return clamp(FINE_LIMIT + (index - FINE_POSITIONS));
    }

    public static String format(double spacing) {
        return String.format(Locale.ROOT, "%.1f m", spacing);
    }
}
