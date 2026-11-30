package AutoDriveEditor.GUI.Help;

import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;

/**
 * The Mouse section rows. This is the single place that describes what the mouse does
 * on the map: update it when the mouse rules change.
 */
public final class MouseControls {

    private MouseControls() {}

    /**
     * Upstream rules: the left button pans (or the middle one with "Middle Mouse Move"),
     * the right button drags an area selection.
     *
     * @param middleMouseMove the "Middle Mouse Move" setting
     */
    public static List<GestureRow> rows(boolean middleMouseMove) {
        List<GestureRow> rows = new ArrayList<>();
        rows.add(new GestureRow(LEFT_CLICK, "help_mouse_left_click_tool"));
        if (middleMouseMove) {
            rows.add(new GestureRow(LEFT_DRAG, "help_mouse_left_drag_tool"));
            rows.add(new GestureRow(MIDDLE_DRAG, "help_mouse_pan"));
        } else {
            rows.add(new GestureRow(LEFT_DRAG, "help_mouse_pan"));
        }
        rows.add(new GestureRow(RIGHT_DRAG, "help_mouse_right_drag_select"));
        rows.add(new GestureRow(RIGHT_CLICK, "help_mouse_right_click"));
        rows.add(new GestureRow(WHEEL, "help_mouse_wheel_zoom"));
        return rows;
    }

    /** @return the locale key of the phrase that tells how to area-select, used by the tool steps */
    public static String areaSelectPhraseKey(boolean middleMouseMove) {
        return "help_select_phrase";
    }
}
