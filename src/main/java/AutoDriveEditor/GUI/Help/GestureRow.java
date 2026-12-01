package AutoDriveEditor.GUI.Help;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * One row of a Controls table: the keys held, the mouse action (none for a key alone), and what it
 * does. The meaning key is also the row's id in its tool's {@link ToolControls}.
 */
public final class GestureRow {

    public enum Mouse { LEFT_CLICK, LEFT_DOUBLE_CLICK, LEFT_DRAG, MIDDLE_CLICK, MIDDLE_DRAG, RIGHT_CLICK, RIGHT_DRAG, WHEEL }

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

    /** A gesture made of keys only, e.g. Esc or Delete: no mouse. */
    public static GestureRow keys(String meaningKey, String... keys) {
        return new GestureRow(null, null, meaningKey, keys);
    }

    /** @return true when the gesture is keys alone */
    public boolean isKeysOnly() { return mouse == null; }

    /** One row for two mouse gestures that mean the same, e.g. a left click and a right click. */
    public static GestureRow either(Mouse mouse, Mouse alsoMouse, String meaningKey, String... keys) {
        return new GestureRow(mouse, alsoMouse, meaningKey, keys);
    }

    @Override
    public String toString() {
        return keys + " " + mouse + (alsoMouse != null ? "|" + alsoMouse : "") + " -> " + meaningKey;
    }
}
