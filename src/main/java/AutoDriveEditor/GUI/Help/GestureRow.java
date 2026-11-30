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
    /** A second mouse gesture with the same meaning, shown next to the first; null for none. */
    public final Mouse alsoMouse;

    public GestureRow(Mouse mouse, String meaningKey, String... keys) {
        this(mouse, null, meaningKey, keys);
    }

    private GestureRow(Mouse mouse, Mouse alsoMouse, String meaningKey, String... keys) {
        this.keys = Collections.unmodifiableList(Arrays.asList(keys));
        this.mouse = mouse;
        this.alsoMouse = alsoMouse;
        this.meaningKey = meaningKey;
    }

    /** One row for two mouse gestures that mean the same, e.g. a left click and a right click. */
    public static GestureRow either(Mouse mouse, Mouse alsoMouse, String meaningKey, String... keys) {
        return new GestureRow(mouse, alsoMouse, meaningKey, keys);
    }

    @Override
    public String toString() {
        return keys + " " + mouse + (alsoMouse != null ? "|" + alsoMouse : "") + " -> " + meaningKey;
    }
}
