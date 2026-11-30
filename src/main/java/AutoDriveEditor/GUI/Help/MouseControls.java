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
     * The pan row follows {@link MouseGestures#panButton(boolean)}, the rule the map itself uses.
     * In game-controls mode the Select tool is the default tool: the left drag selects, the right
     * drag moves the node under it or pans from empty space, and a right click with nothing to
     * cancel returns to the Select tool.
     *
     * @param middleMouseMove the "Pan the map with the middle button" setting
     * @param gameControls the Game Controls setting
     */
    public static List<GestureRow> rows(boolean middleMouseMove, boolean gameControls) {
        MouseGestures.MouseButton pan = MouseGestures.panButton(middleMouseMove);
        List<GestureRow> rows = new ArrayList<>();
        // one row per glyph: the tool and the destination edit share the plain left click
        rows.add(new GestureRow(LEFT_CLICK, gameControls ? "help_mouse_left_click_game" : "help_mouse_left_click"));
        rows.add(new GestureRow(LEFT_DRAG, "help_mouse_left_drag_select"));
        if (pan == MouseGestures.MouseButton.MIDDLE) rows.add(new GestureRow(MIDDLE_DRAG, "help_mouse_pan"));
        if (gameControls) {
            rows.add(new GestureRow(RIGHT_DRAG, pan == MouseGestures.MouseButton.MIDDLE ? "help_mouse_right_drag_move_game_middle" : "help_mouse_right_drag_move_game"));
        } else {
            rows.add(new GestureRow(RIGHT_DRAG, pan == MouseGestures.MouseButton.RIGHT ? "help_mouse_pan" : "help_mouse_right_drag_select"));
        }
        rows.add(new GestureRow(RIGHT_CLICK, gameControls ? "help_mouse_right_click_game" : "help_mouse_right_click"));
        rows.add(new GestureRow(WHEEL, "help_mouse_wheel_zoom"));
        return rows;
    }

    /** @return the locale key of the phrase that tells how to area-select, used by the tool steps */
    public static String areaSelectPhraseKey(boolean middleMouseMove) {
        return "help_select_phrase";
    }
}
