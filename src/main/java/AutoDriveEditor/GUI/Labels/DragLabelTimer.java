package AutoDriveEditor.GUI.Labels;

import java.util.function.LongSupplier;

/**
 * When to hide the labels of a node being dragged: once the drag that started on a
 * node has lasted HIDE_AFTER_MS since its first move, until the button is released.
 */
public final class DragLabelTimer {

    public static final long HIDE_AFTER_MS = 1500;

    private final LongSupplier clock;
    private boolean pressedOnNode;
    private long dragStart = -1;

    public DragLabelTimer(LongSupplier clock) {
        this.clock = clock;
    }

    public void pressed(boolean onNode) {
        pressedOnNode = onNode;
        dragStart = -1;
    }

    public void dragged() {
        if (pressedOnNode && dragStart < 0) dragStart = clock.getAsLong();
    }

    public void released() {
        pressedOnNode = false;
        dragStart = -1;
    }

    public boolean labelsHidden() {
        return pressedOnNode && dragStart >= 0 && clock.getAsLong() - dragStart >= HIDE_AFTER_MS;
    }
}
