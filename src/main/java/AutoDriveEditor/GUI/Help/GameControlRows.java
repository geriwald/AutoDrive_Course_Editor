package AutoDriveEditor.GUI.Help;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;
import static AutoDriveEditor.XMLConfig.EditorXML.bGameControls;

/**
 * The gestures of AutoDrive's in-game editor, condensed from the gesture table in
 * docs/game-controls-mode.md. Keep both in step. The text panel lists them with the shortcuts.
 */
public final class GameControlRows {

    static final String L_CTRL = "L-Ctrl", L_ALT = "L-Alt", L_SHIFT = "L-Shift", R_SHIFT = "R-Shift";

    private GameControlRows() {}

    /** @return true on builds that have the game controls mode */
    public static boolean isSupported() {
        return true;
    }

    /** @return the Game Controls setting */
    public static boolean isOn() {
        return bGameControls;
    }

    /** @param gameControlsOn the Game Controls setting */
    public static List<GestureRow> rows(boolean gameControlsOn) {
        if (!gameControlsOn) return Collections.emptyList();
        List<GestureRow> rows = new ArrayList<>();
        rows.add(new GestureRow(LEFT_CLICK, "help_game_click"));
        rows.add(new GestureRow(LEFT_CLICK, "help_game_ctrl_alt_click", L_CTRL, L_ALT));
        rows.add(new GestureRow(LEFT_CLICK, "help_game_rshift_click", R_SHIFT));
        rows.add(new GestureRow(LEFT_CLICK, "help_game_shift_click", L_SHIFT));
        rows.add(new GestureRow(LEFT_CLICK, "help_game_alt_click", L_ALT));
        rows.add(new GestureRow(LEFT_CLICK, "help_game_ctrl_click", L_CTRL));
        rows.add(new GestureRow(LEFT_CLICK, "help_game_ctrl_shift_click", L_CTRL, L_SHIFT));
        rows.add(new GestureRow(LEFT_CLICK, "help_game_ctrl_rshift_click", L_CTRL, R_SHIFT));
        rows.add(new GestureRow(LEFT_CLICK, "help_game_section_delete", L_SHIFT, L_CTRL, L_ALT));
        rows.add(new GestureRow(LEFT_DRAG, "help_game_shift_drag_select", L_SHIFT));
        rows.add(new GestureRow(RIGHT_DRAG, "help_game_right_drag_node"));
        rows.add(new GestureRow(RIGHT_DRAG, "help_game_shift_drag_node", L_SHIFT));
        rows.add(new GestureRow(RIGHT_CLICK, "help_game_destination_edit", L_CTRL));
        rows.add(new GestureRow(RIGHT_CLICK, "help_game_destination_delete", L_ALT));
        return rows;
    }
}
