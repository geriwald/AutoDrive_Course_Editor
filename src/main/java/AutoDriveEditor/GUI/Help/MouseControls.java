package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Listeners.MouseGestures;

import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;

/**
 * The Mouse section rows. This is the single place that describes what the mouse does
 * on the map: update it when the mouse rules in {@link MouseGestures} change.
 */
public final class MouseControls {

    private MouseControls() {}

    /**
     * The left button acts in the current tool and drags an area selection from empty ground;
     * the pan button (right, or middle with "Middle Mouse Move") pans; a right click cancels.
     *
     * @param middleMouseMove the "Middle Mouse Move" setting
     */
    public static List<GestureRow> rows(boolean middleMouseMove) {
        return rows(middleMouseMove, false);
    }

    /**
     * In game-controls mode the right button moves nodes; with no tool selected the left
     * button pans, unless the middle button is the pan button.
     *
     * @param middleMouseMove the "Middle Mouse Move" setting
     * @param gameControls the Game Controls setting
     */
    public static List<GestureRow> rows(boolean middleMouseMove, boolean gameControls) {
        boolean middlePans = MouseGestures.panButton(middleMouseMove) == MouseGestures.MouseButton.MIDDLE;
        List<GestureRow> rows = new ArrayList<>();
        rows.add(new GestureRow(LEFT_CLICK, "help_mouse_left_click_tool"));
        rows.add(new GestureRow(LEFT_CLICK, "help_mouse_left_click_marker"));
        if (gameControls && !middlePans) {
            rows.add(new GestureRow(LEFT_DRAG, "help_mouse_left_drag_pan_game"));
            rows.add(new GestureRow(RIGHT_DRAG, "help_mouse_right_drag_move_game"));
        } else {
            rows.add(new GestureRow(LEFT_DRAG, "help_mouse_left_drag_select"));
            if (middlePans) {
                rows.add(new GestureRow(MIDDLE_DRAG, "help_mouse_pan"));
                rows.add(new GestureRow(RIGHT_DRAG, gameControls ? "help_mouse_right_drag_move_game_middle" : "help_mouse_right_drag_select"));
            } else {
                rows.add(new GestureRow(RIGHT_DRAG, "help_mouse_pan"));
            }
        }
        rows.add(new GestureRow(RIGHT_CLICK, "help_mouse_right_click"));
        rows.add(new GestureRow(WHEEL, "help_mouse_wheel_zoom"));
        return rows;
    }

    /** @return the locale key of the phrase that tells how to area-select, used by the tool steps */
    public static String areaSelectPhraseKey(boolean middleMouseMove) {
        return "help_select_phrase";
    }
}
