package AutoDriveEditor.GUI.Config;

/** The node size setting: its range, its step and the tenths the Settings slider works in. */
public final class NodeSize {

    public static final float MIN = 0.1f;
    public static final float MAX = 10f;

    private NodeSize() {}

    public static float clamp(float size) {
        float rounded = Math.round(size * 10f) / 10f;
        return Math.max(MIN, Math.min(MAX, rounded));
    }

    /** @param direction +1 for bigger, -1 for smaller */
    public static float step(float size, int direction) {
        return clamp(size + 0.1f * direction);
    }

    public static int toSlider(float size) { return Math.round(size * 10f); }

    public static float fromSlider(int value) { return clamp(value / 10f); }

    public static int sliderMin() { return toSlider(MIN); }

    public static int sliderMax() { return toSlider(MAX); }
}
