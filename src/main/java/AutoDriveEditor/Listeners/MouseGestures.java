package AutoDriveEditor.Listeners;

import java.awt.event.MouseEvent;

/**
 * Pure rules that decide what a mouse gesture on the map does: which button
 * pans, which button draws the area selection, and when a press is a click
 * rather than a drag. Kept free of Swing state so it can be unit tested.
 * <p>
 * Default layout: the left button acts in the current tool on a click and
 * draws the area selection when dragged from empty space; the right button
 * pans the map when dragged and keeps its click meaning (cancel, clear the
 * selection, ...) when clicked without moving. The "Pan the map with the middle button"
 * setting moves panning to the middle button. In game-controls mode with no tool
 * selected, the left button pans and the right button moves nodes.
 */
public final class MouseGestures {

    public enum MouseButton {
        LEFT, MIDDLE, RIGHT;

        /** @return the button for an AWT button number, or null for none/extra buttons */
        public static MouseButton fromAwt(int awtButton) {
            switch (awtButton) {
                case MouseEvent.BUTTON1: return LEFT;
                case MouseEvent.BUTTON2: return MIDDLE;
                case MouseEvent.BUTTON3: return RIGHT;
                default: return null;
            }
        }
    }

    // a press that moves less than this, in pixels, is a click and not a drag
    public static final int DRAG_THRESHOLD = 5;

    private MouseGestures() {}

    /**
     * @param middleMouseMove the "Pan the map with the middle button" setting
     * @return the button that pans the map when dragged
     */
    public static MouseButton panButton(boolean middleMouseMove) {
        return panButton(middleMouseMove, false);
    }

    /**
     * In game-controls mode with no tool selected, the right button moves nodes,
     * so the left button pans instead. A selected tool keeps the usual layout.
     *
     * @param middleMouseMove the "Pan the map with the middle button" setting, which always wins
     * @param gameControlsWithoutTool game-controls mode is on and no toolbar tool is selected
     * @return the button that pans the map when dragged
     */
    public static MouseButton panButton(boolean middleMouseMove, boolean gameControlsWithoutTool) {
        if (middleMouseMove) return MouseButton.MIDDLE;
        return gameControlsWithoutTool ? MouseButton.LEFT : MouseButton.RIGHT;
    }

    public static boolean isPastDragThreshold(int pressX, int pressY, int x, int y) {
        int dx = x - pressX;
        int dy = y - pressY;
        return dx * dx + dy * dy >= DRAG_THRESHOLD * DRAG_THRESHOLD;
    }

    /**
     * Left drags always select. Right drags keep selecting as before, as a
     * secondary path, when the middle button pans the map.
     */
    public static boolean canAreaSelect(MouseButton pressed, MouseButton panButton) {
        return (pressed == MouseButton.LEFT || pressed == MouseButton.RIGHT) && pressed != panButton;
    }

    /**
     * The right button has no click meaning inside a selection tool, so its
     * selection starts on the press, as it always did. The left button clicks
     * in every tool, so its selection waits for a real drag.
     */
    public static boolean areaSelectStartsOnPress(MouseButton pressed) {
        return pressed == MouseButton.RIGHT;
    }

    /**
     * @param pressedOnNode the left press was on a node (or a curve control point)
     * @param claimedByTool the current tool or widget took the drag (move widget arrows, rotation handle)
     * @param pastThreshold the mouse moved past {@link #DRAG_THRESHOLD}
     */
    public static boolean leftDragStartsAreaSelection(boolean pressedOnNode, boolean claimedByTool, boolean pastThreshold) {
        return pastThreshold && !pressedOnNode && !claimedByTool;
    }

    /**
     * A pan button press is held back from the tools until the release: a
     * click is then delivered as usual, a drag only pans the map.
     */
    public static boolean holdsPressUntilClick(MouseButton pressed, MouseButton panButton) {
        return pressed == panButton;
    }

    /**
     * In game-controls mode with no tool, the left drag pans; with left Shift held and
     * starting on empty ground it draws the area selection instead, like left Shift + click selects.
     *
     * @param gameControlsWithoutTool game-controls mode is on and no toolbar tool is selected
     * @param leftShiftOnly left Shift is the only modifier held
     * @param onNode the press is on a node
     */
    public static boolean shiftDragSelects(MouseButton pressed, boolean gameControlsWithoutTool, boolean leftShiftOnly, boolean onNode) {
        return pressed == MouseButton.LEFT && gameControlsWithoutTool && leftShiftOnly && !onNode;
    }
}
