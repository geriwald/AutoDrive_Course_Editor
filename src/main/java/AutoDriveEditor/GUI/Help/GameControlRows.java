package AutoDriveEditor.GUI.Help;

import java.util.Collections;
import java.util.List;

/**
 * The Game controls section rows: the gestures of AutoDrive's in-game editor, one row per line of
 * the gesture table in docs/game-controls-mode.md. Empty on builds without the game controls mode;
 * the panel hides the section when this list is empty.
 */
public final class GameControlRows {

    private GameControlRows() {}

    /** @param gameControlsOn the game controls setting; ignored on builds without that mode */
    public static List<GestureRow> rows(boolean gameControlsOn) {
        return Collections.emptyList();
    }
}
