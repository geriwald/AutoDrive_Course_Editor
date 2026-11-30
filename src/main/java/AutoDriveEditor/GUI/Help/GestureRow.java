package AutoDriveEditor.GUI.Help;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * One mouse row of the Controls &amp; Legend panel: the keys held, the mouse action, and what it does.
 * Used by the Mouse section and by the Game controls section.
 */
public final class GestureRow {

    public enum Mouse { LEFT_CLICK, LEFT_DRAG, MIDDLE_CLICK, MIDDLE_DRAG, RIGHT_CLICK, RIGHT_DRAG, WHEEL }

    public final List<String> keys;
    public final Mouse mouse;
    public final String meaningKey;

    public GestureRow(Mouse mouse, String meaningKey, String... keys) {
        this.keys = Collections.unmodifiableList(Arrays.asList(keys));
        this.mouse = mouse;
        this.meaningKey = meaningKey;
    }

    @Override
    public String toString() {
        return keys + " " + mouse + " -> " + meaningKey;
    }
}
