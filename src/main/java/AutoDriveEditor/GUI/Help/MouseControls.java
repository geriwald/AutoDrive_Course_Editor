package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Listeners.MouseGestures;
import AutoDriveEditor.XMLConfig.EditorXML;

import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;

/**
 * The Mouse section rows. This is the single place that describes what the mouse does
 * on the map: update it when the mouse rules in {@link MouseGestures} change.
 */
public final class MouseControls {

    private MouseControls() {}

    /** @return the rows for the current settings; the Help panel shows these */
    public static List<GestureRow> currentRows() {
        return rows(EditorXML.bMiddleMouseMove, EditorXML.bGameControls);
    }

    /**
     * The pan row follows {@link MouseGestures#panButton(boolean, boolean)}, the rule the map
     * itself uses. In game-controls mode (rows shown with no tool selected) the right button
     * moves nodes, and left Shift + left drag from empty ground selects.
     *
     * @param middleMouseMove the "Pan the map with the middle button" setting
     * @param gameControls the Game Controls setting
     */
    public static List<GestureRow> rows(boolean middleMouseMove, boolean gameControls) {
        MouseGestures.MouseButton pan = MouseGestures.panButton(middleMouseMove, gameControls);
        List<GestureRow> rows = new ArrayList<>();
        rows.add(new GestureRow(LEFT_CLICK, "help_mouse_left_click_tool"));
        rows.add(new GestureRow(LEFT_CLICK, "help_mouse_left_click_marker"));
        if (pan == MouseGestures.MouseButton.LEFT) {
            rows.add(new GestureRow(LEFT_DRAG, "help_mouse_left_drag_pan_game"));
        } else {
            rows.add(new GestureRow(LEFT_DRAG, "help_mouse_left_drag_select"));
        }
        if (gameControls) rows.add(new GestureRow(LEFT_DRAG, "help_mouse_shift_drag_select_game", GameControlRows.L_SHIFT));
        if (pan == MouseGestures.MouseButton.MIDDLE) rows.add(new GestureRow(MIDDLE_DRAG, "help_mouse_pan"));
        if (gameControls) {
            rows.add(new GestureRow(RIGHT_DRAG, pan == MouseGestures.MouseButton.MIDDLE ? "help_mouse_right_drag_move_game_middle" : "help_mouse_right_drag_move_game"));
        } else {
            rows.add(new GestureRow(RIGHT_DRAG, pan == MouseGestures.MouseButton.RIGHT ? "help_mouse_pan" : "help_mouse_right_drag_select"));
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
