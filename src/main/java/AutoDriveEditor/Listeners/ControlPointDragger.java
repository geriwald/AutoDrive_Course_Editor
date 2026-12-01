package AutoDriveEditor.Listeners;

import AutoDriveEditor.Classes.Curves.CurveHandleDisplay;
import AutoDriveEditor.Classes.Interfaces.CurveInterface;
import AutoDriveEditor.Classes.Interfaces.WidgetInterface;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.Listeners.ControlPointGestures.PressAction;
import AutoDriveEditor.Listeners.ControlPointGestures.PressTarget;
import AutoDriveEditor.Managers.CurveManager;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;

import static AutoDriveEditor.AutoDriveEditor.curveManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.getNodeAtScreenPosition;
import static AutoDriveEditor.GUI.MapPanel.screenPosToWorldPos;

/**
 * Drags a curve control point directly: press on it and move, no prior
 * selection and no move widget needed. Also shows a move cursor while the
 * mouse is over a control point, and tracks the point hovered or dragged so
 * it can be drawn in the accent colour.
 * <p>
 * The press is captured: tools, widgets and the map do not see it. When the
 * mouse is released without moving past {@link ControlPointGestures#DRAG_THRESHOLD},
 * the gesture was a click, and {@link #mouseReleased} hands the press back so the
 * caller can deliver it to the tools as usual (selecting the point, ...).
 */
public class ControlPointDragger {

    private MouseEvent press;
    private MapNode point;
    private CurveInterface curve;
    private double grabOffsetX;
    private double grabOffsetZ;
    private boolean dragging;
    private boolean moveCursorShown;
    // set instead of point and curve when the press grabbed the end of a pending path
    private LinkEnd pathEnd;

    private static MapNode hoveredHandle;
    private static MapNode draggedHandle;

    /** @return true when the handle is the one being dragged, or, when none is, the one under the mouse */
    public static boolean isActiveHandle(MapNode handle) {
        return CurveHandleDisplay.isActive(handle, hoveredHandle, draggedHandle);
    }

    /** @return the control point under the mouse, of the curve preview or of a curve pending in the Link tool */
    private static MapNode handleAt(int x, int y) {
        if (curveManager.isCurvePreviewCreated()) {
            MapNode node = curveManager.getControlNodeAt(x, y);
            if (node != null) return node;
        }
        Object[] pending = LinkButton.pendingHandleAt(x, y);
        return pending != null ? (MapNode) pending[1] : null;
    }

    /** @return what lies under the mouse: control points first, then the ends of the pending paths */
    public static PressTarget targetAt(int x, int y) {
        if (curveManager.isCurvePreviewCreated() && curveManager.getControlNodeAt(x, y) != null) return PressTarget.CONTROL_POINT;
        if (LinkButton.pendingHandleAt(x, y) != null) return PressTarget.CONTROL_POINT;
        if (LinkButton.pendingEndAt(x, y) != null) return PressTarget.PATH_END;
        return (getNodeAtScreenPosition(x, y) != null) ? PressTarget.NODE : PressTarget.EMPTY;
    }

    /** @return true when the press grabbed a control point; the caller must not pass it on */
    public boolean mousePressed(MouseEvent e) {
        if (press != null) return true; // another button while dragging: ignore it
        PressAction action = ControlPointGestures.decidePress(e.getButton(), targetAt(e.getX(), e.getY()));
        if (action == PressAction.DRAG_PATH_END) return grabPathEnd(e);
        return action == PressAction.DRAG_CONTROL_POINT && grab(e);
    }

    // the end moves only once the drag starts: a click on it stays a click for the Link tool
    private boolean grabPathEnd(MouseEvent e) {
        LinkEnd end = LinkButton.pendingEndAt(e.getX(), e.getY());
        if (end == null) return false;
        press = e;
        pathEnd = end;
        dragging = false;
        showMoveCursor(true);
        return true;
    }

    /**
     * Grabs the control point under the press, whatever the button.
     * For callers that apply their own press rule.
     *
     * @return true when a control point was grabbed
     */
    public boolean grab(MouseEvent e) {
        MapNode node = curveManager.getControlNodeAt(e.getX(), e.getY());
        CurveInterface grabbed = null;
        if (node != null) {
            CurveManager.CurveInfo info = curveManager.getCurveNode(node);
            if (info != null) grabbed = info.getCurve();
        } else {
            // a handle of a curve pending in the Link tool
            Object[] pending = AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton.pendingHandleAt(e.getX(), e.getY());
            if (pending != null) {
                grabbed = (CurveInterface) pending[0];
                node = (MapNode) pending[1];
            }
        }
        if (grabbed == null) return false;
        press = e;
        point = node;
        curve = grabbed;
        Point2D mouseWorld = screenPosToWorldPos(e.getX(), e.getY());
        grabOffsetX = node.getX() - mouseWorld.getX();
        grabOffsetZ = node.getZ() - mouseWorld.getY();
        dragging = false;
        draggedHandle = node;
        showMoveCursor(true);
        getMapPanel().repaint();
        return true;
    }

    public boolean isCapturing() { return press != null; }

    /** @return true when the event comes from the button that grabbed the point */
    public boolean isCapturedButton(MouseEvent e) { return press != null && e.getButton() == press.getButton(); }

    public void mouseDragged(MouseEvent e) {
        if (press == null) return;
        if (!dragging && !ControlPointGestures.isPastDragThreshold(press.getX(), press.getY(), e.getX(), e.getY())) return;
        if (pathEnd != null) {
            if (!dragging) LinkButton.beginEndDrag(pathEnd);
            dragging = true;
            LinkButton.dragEndTo(e);
            return;
        }
        dragging = true;
        Point2D mouseWorld = screenPosToWorldPos(e.getX(), e.getY());
        double diffX = mouseWorld.getX() + grabOffsetX - point.getX();
        double diffZ = mouseWorld.getY() + grabOffsetZ - point.getZ();
        curve.dragControlPoint(point, diffX, diffZ, e.getX(), e.getY());
        // a move widget anchored on this point follows it
        WidgetInterface widget = curveManager.getCurrentCurveWidget(curve);
        if (widget != null && widget.isEnabled() && widget.getCurrentAnchor() == point) widget.setCurrentAnchor(point);
        getMapPanel().repaint();
    }

    /**
     * Ends the capture.
     *
     * @return the captured press when the gesture was a click, so the caller can deliver
     *         it to the tools before this release; null after a drag or when nothing was captured
     */
    public MouseEvent mouseReleased(MouseEvent e) {
        if (press == null) return null;
        MouseEvent click = dragging ? null : press;
        if (dragging && pathEnd != null) LinkButton.endEndDrag(e);
        else if (dragging) LinkButton.handleMoved();
        press = null;
        pathEnd = null;
        point = null;
        curve = null;
        dragging = false;
        draggedHandle = null;
        getMapPanel().repaint();
        mouseMoved(e);
        return click;
    }

    /** Hover feedback: a move cursor over a control point, and the point in the accent colour. */
    public void mouseMoved(MouseEvent e) {
        if (press != null) return;
        PressTarget target = targetAt(e.getX(), e.getY());
        showMoveCursor(target == PressTarget.CONTROL_POINT || target == PressTarget.PATH_END);
        LinkButton.setHoveredEnd(target == PressTarget.PATH_END ? LinkButton.pendingEndAt(e.getX(), e.getY()) : null);
        MapNode hovered = handleAt(e.getX(), e.getY());
        if (hovered != hoveredHandle) {
            hoveredHandle = hovered;
            getMapPanel().repaint();
        }
    }

    private void showMoveCursor(boolean show) {
        if (show == moveCursorShown) return;
        moveCursorShown = show;
        getMapPanel().setCursor(show ? Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR) : Cursor.getDefaultCursor());
    }
}
