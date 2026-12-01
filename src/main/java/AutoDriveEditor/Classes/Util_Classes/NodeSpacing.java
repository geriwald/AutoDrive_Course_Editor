package AutoDriveEditor.Classes.Util_Classes;

import java.util.Locale;

/**
 * Pure rules for the "modifier + mouse wheel" node spacing gesture, kept free of any Swing or
 * editor state so they can be unit tested.
 */
public final class NodeSpacing {

    public static final double MIN = 1.0;
    /** AutoDrive's recorder never places two nodes further apart than this. */
    public static final double MAX = 12.0;
    /** Below this spacing (and when going down from it) the wheel moves in {@link #FINE_STEP}s. */
    public static final double FINE_LIMIT = 5.0;
    public static final double FINE_STEP = 0.5;
    public static final double COARSE_STEP = 1.0;

    /** What a wheel event with the spacing modifier should change. */
    public enum Target { NONE, LINE, CURVE }

    private NodeSpacing() {}

    /**
     * Decides what the wheel changes.
     *
     * @param modifierDown     the spacing modifier (Ctrl) is held
     * @param lineInProgress   straight links are pending (drawn, not applied yet)
     * @param curveInProgress  a curve preview is being edited
     */
    public static Target decide(boolean modifierDown, boolean lineInProgress, boolean curveInProgress) {
        if (!modifierDown) return Target.NONE;
        if (lineInProgress) return Target.LINE;
        if (curveInProgress) return Target.CURVE;
        return Target.NONE;
    }

    /** Applies one wheel event. A negative rotation (wheel up) raises the spacing. */
    public static double adjust(double current, int wheelRotation) {
        double value = clamp(current);
        int notches = Math.abs(wheelRotation);
        for (int i = 0; i < notches; i++) {
            if (wheelRotation < 0) {
                value += value < FINE_LIMIT ? FINE_STEP : COARSE_STEP;
            } else {
                value -= value <= FINE_LIMIT ? FINE_STEP : COARSE_STEP;
            }
            value = clamp(value);
        }
        return value;
    }

    public static double clamp(double value) {
        return Math.min(MAX, Math.max(MIN, value));
    }

    // slider positions: every half metre from MIN to MAX
    public static final int SLIDER_MAX_INDEX = (int) Math.round((MAX - MIN) / FINE_STEP);
    /** Slider positions between two whole metres, the slider's tick spacing. */
    public static final int SLIDER_POSITIONS_PER_METRE = (int) Math.round(1 / FINE_STEP);

    /** The slider position of a spacing, the nearest step for a value between steps. */
    public static int toSliderIndex(double spacing) {
        return (int) Math.round((clamp(spacing) - MIN) / FINE_STEP);
    }

    public static double fromSliderIndex(int index) {
        return clamp(MIN + index * FINE_STEP);
    }

    public static String format(double spacing) {
        return String.format(Locale.ROOT, "%.1f m", spacing);
    }
}
