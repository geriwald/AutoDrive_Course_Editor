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
    public enum PressTarget { CONTROL_POINT, PATH_END, NODE, EMPTY }

    /** What the press does. DEFAULT leaves the press to the tools, widgets and map as before. */
    public enum PressAction { DRAG_CONTROL_POINT, DRAG_PATH_END, DEFAULT }

    // a press that moves less than this, in pixels, is a click and not a drag
    public static final int DRAG_THRESHOLD = 3;

    private ControlPointGestures() {}

    /**
     * A left or right press on a control point grabs it, in every mode and with every tool,
     * before area selection, panning or the tool see it. The middle button and every press
     * off a control point keep their usual meaning. A left press on the end of a path pending in
     * the Link tool moves that end; a right press there is the node move, as on any node.
     */
    public static PressAction decidePress(int awtButton, PressTarget target) {
        if (target == PressTarget.PATH_END) return awtButton == MouseEvent.BUTTON1 ? PressAction.DRAG_PATH_END : PressAction.DEFAULT;
        if (target != PressTarget.CONTROL_POINT) return PressAction.DEFAULT;
        boolean grabs = awtButton == MouseEvent.BUTTON1 || awtButton == MouseEvent.BUTTON3;
        return grabs ? PressAction.DRAG_CONTROL_POINT : PressAction.DEFAULT;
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
