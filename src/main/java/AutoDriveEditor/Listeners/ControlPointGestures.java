package AutoDriveEditor.Listeners;

import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.List;

/**
 * Pure rules for dragging curve control points directly with the mouse,
 * without selecting them first. Kept free of Swing state so it can be unit tested.
 * The stateful side lives in {@link ControlPointDragger}.
 */
public final class ControlPointGestures {

    /** What lies under the mouse when a button is pressed. */
    public enum PressTarget { CONTROL_POINT, NODE, EMPTY }

    /** What the press does. DEFAULT leaves the press to the tools, widgets and map as before. */
    public enum PressAction { DRAG_CONTROL_POINT, DEFAULT }

    // a press that moves less than this, in pixels, is a click and not a drag
    public static final int DRAG_THRESHOLD = 3;

    private ControlPointGestures() {}

    /**
     * A left press on a control point grabs it, whatever tool is selected.
     * Everything else keeps its usual meaning (pan, area selection, tool click, ...).
     */
    public static PressAction decidePress(int awtButton, PressTarget target) {
        return decidePress(awtButton, target, false);
    }

    /**
     * In game-controls mode the right button moves what it is dragged on, as in
     * the game: a right press on a control point grabs it, and a left press keeps
     * the tool's meaning. Outside game-controls mode the left button grabs it.
     * A press anywhere else keeps its usual meaning (pan, node move, click).
     *
     * @param gameControls the game-controls mode setting is on
     */
    public static PressAction decidePress(int awtButton, PressTarget target, boolean gameControls) {
        if (target != PressTarget.CONTROL_POINT) return PressAction.DEFAULT;
        int dragButton = gameControls ? MouseEvent.BUTTON3 : MouseEvent.BUTTON1;
        return awtButton == dragButton ? PressAction.DRAG_CONTROL_POINT : PressAction.DEFAULT;
    }

    /**
     * Square hit test, the same shape the editor uses for nodes.
     *
     * @param handles screen positions of the handles, in drawing order
     * @param half half the handle size in pixels
     * @return the index of the topmost (last drawn) handle under (x, y), or -1
     */
    public static int hitIndex(List<? extends Point2D> handles, int x, int y, double half) {
        for (int i = handles.size() - 1; i >= 0; i--) {
            Point2D h = handles.get(i);
            if (x < h.getX() + half && x > h.getX() - half && y < h.getY() + half && y > h.getY() - half) return i;
        }
        return -1;
    }

    public static boolean isPastDragThreshold(int pressX, int pressY, int x, int y) {
        int dx = x - pressX;
        int dy = y - pressY;
        return dx * dx + dy * dy >= DRAG_THRESHOLD * DRAG_THRESHOLD;
    }
}
