package AutoDriveEditor.GUI.Help;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;
import static AutoDriveEditor.XMLConfig.EditorXML.bGameControls;

/**
 * The gestures of AutoDrive's in-game editor, available in the Select tool (the default tool of the mode), condensed from the gesture table in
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

    /** The Select tool guide in game-controls mode: selecting, moving, and how to start a chain. */
    public static List<GestureRow> selectRows() {
        List<GestureRow> rows = new ArrayList<>();
        rows.add(new GestureRow(LEFT_CLICK, "help_game_select_click"));
        rows.add(new GestureRow(LEFT_CLICK, "help_game_select_click", L_SHIFT));
        rows.add(new GestureRow(LEFT_DRAG, "help_game_select_drag"));
        rows.add(new GestureRow(RIGHT_DRAG, "help_game_right_drag_node"));
        rows.add(new GestureRow(RIGHT_DRAG, "help_game_shift_drag_node", L_SHIFT));
        rows.add(new GestureRow(RIGHT_DRAG, "help_game_alt_drag_node", L_ALT));
        rows.add(new GestureRow(LEFT_CLICK, "help_game_chain_start", L_CTRL));
        rows.add(new GestureRow(RIGHT_CLICK, "help_game_clear_selection"));
        return rows;
    }

    /** The Chain guide, shown while a chain is under way (a ringed node and a dotted line to the pointer). */
    public static List<GestureRow> chainRows() {
        List<GestureRow> rows = new ArrayList<>();
        rows.add(new GestureRow(LEFT_CLICK, "help_chain_add", L_CTRL));
        rows.add(new GestureRow(LEFT_CLICK, "help_chain_secondary", L_CTRL, L_SHIFT));
        rows.add(new GestureRow(LEFT_CLICK, "help_chain_two_way", L_CTRL, L_ALT));
        rows.add(new GestureRow(LEFT_CLICK, "help_chain_reverse", L_CTRL, R_SHIFT));
        rows.add(new GestureRow(LEFT_CLICK, "help_chain_reverse_to_node", R_SHIFT));
        rows.add(new GestureRow(LEFT_CLICK, "help_chain_select", L_SHIFT));
        rows.add(new GestureRow(LEFT_CLICK, "help_chain_end"));
        rows.add(new GestureRow(RIGHT_CLICK, "help_chain_end_right_click"));
        return rows;
    }

    /** Destinations from the map, also listed with the marker tools. */
    public static List<GestureRow> destinationRows() {
        List<GestureRow> rows = new ArrayList<>();
        rows.add(new GestureRow(RIGHT_CLICK, "help_game_destination_edit", L_CTRL));
        rows.add(new GestureRow(RIGHT_CLICK, "help_game_destination_delete", L_ALT));
        return rows;
    }

    /** @param gameControlsOn the Game Controls setting; @return every game gesture, for the shortcut list */
    public static List<GestureRow> rows(boolean gameControlsOn) {
        if (!gameControlsOn) return Collections.emptyList();
        List<GestureRow> rows = new ArrayList<>();
        List<GestureRow> all = new ArrayList<>(selectRows());
        all.add(new GestureRow(LEFT_CLICK, "help_game_alt_click", L_ALT));
        all.addAll(chainRows());
        all.addAll(destinationRows());
        // a gesture that means one thing outside a chain and another inside is listed once, with its first meaning
        for (GestureRow r : all) {
            boolean seen = false;
            for (GestureRow k : rows) if (k.mouse == r.mouse && k.keys.equals(r.keys)) seen = true;
            if (!seen) rows.add(r);
        }
        return rows;
    }
}
