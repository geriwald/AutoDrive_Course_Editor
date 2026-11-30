package AutoDriveEditor.Classes.UI_Components;

import javax.swing.*;
import java.util.Dictionary;
import java.util.Hashtable;

/**
 * One place that decides how every slider in the editor paints its tick marks, so they all look the same.
 * <p>
 * Swing paints major ticks at {@code minimum + n * major}, so labels are always placed on that same grid.
 * Note that {@code setSnapToTicks(true)} snaps to the <em>minor</em> spacing when one is set, so only combine
 * snapping with a minor spacing that is a real step of the value.
 */
public final class SliderTicks {

    private SliderTicks() {}

    /**
     * Shows ticks on a slider, with labels on the major ticks.
     *
     * @param major  spacing between major ticks, must be positive
     * @param minor  spacing between minor ticks, 0 for none
     * @param labels explicit label table, or null to label every major tick with its value. The automatic
     *               table is rebuilt whenever the slider's range changes (some sliders change their maximum).
     */
    public static void apply(JSlider slider, int major, int minor, Dictionary<Integer, JComponent> labels) {
        if (major <= 0) throw new IllegalArgumentException("major tick spacing must be positive");
        if (minor < 0) throw new IllegalArgumentException("minor tick spacing must not be negative");
        slider.setMajorTickSpacing(major);
        slider.setMinorTickSpacing(minor);
        slider.setPaintTicks(true);
        slider.setPaintLabels(true);
        if (labels != null) {
            slider.setLabelTable(labels);
            return;
        }
        slider.setLabelTable(majorLabels(slider.getMinimum(), slider.getMaximum(), major, ""));
        final int[] range = {slider.getMinimum(), slider.getMaximum()};
        slider.addChangeListener(e -> {
            if (range[0] != slider.getMinimum() || range[1] != slider.getMaximum()) {
                range[0] = slider.getMinimum();
                range[1] = slider.getMaximum();
                slider.setLabelTable(majorLabels(range[0], range[1], slider.getMajorTickSpacing(), ""));
            }
        });
    }

    /** Ticks with automatic labels, which is what most sliders need. */
    public static void apply(JSlider slider, int major, int minor) {
        apply(slider, major, minor, null);
    }

    /** Builds a label for every major tick ({@code min + n * major}) between min and max, followed by a suffix. */
    public static Hashtable<Integer, JComponent> majorLabels(int min, int max, int major, String suffix) {
        Hashtable<Integer, JComponent> table = new Hashtable<>();
        for (int v = min; v <= max; v += major) {
            table.put(v, smallLabel(v + suffix));
        }
        return table;
    }

    /** Builds labels for exactly the given values, each shown as {@code value + suffix}. */
    public static Hashtable<Integer, JComponent> labelsAt(String suffix, int... values) {
        Hashtable<Integer, JComponent> table = new Hashtable<>();
        for (int v : values) table.put(v, smallLabel(v + suffix));
        return table;
    }

    private static JLabel smallLabel(String text) {
        JLabel label = new JLabel(text);
        label.putClientProperty("FlatLaf.styleClass", "small");
        return label;
    }
}
