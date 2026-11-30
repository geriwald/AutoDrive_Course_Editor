package AutoDriveEditor.Listeners;

import AutoDriveEditor.Classes.Interfaces.CurveInterface;
import AutoDriveEditor.Classes.Interfaces.WidgetInterface;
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
import static AutoDriveEditor.XMLConfig.EditorXML.bGameControls;

/**
 * Drags a curve control point directly: press on it and move, no prior
 * selection and no move widget needed. Also shows a move cursor while the
 * mouse is over a control point.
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

    /** @return what lies under the mouse, control points first */
    public static PressTarget targetAt(int x, int y) {
        if (curveManager.isCurvePreviewCreated() && curveManager.getControlNodeAt(x, y) != null) return PressTarget.CONTROL_POINT;
        return (getNodeAtScreenPosition(x, y) != null) ? PressTarget.NODE : PressTarget.EMPTY;
    }

    /** @return true when the press grabbed a control point; the caller must not pass it on */
    public boolean mousePressed(MouseEvent e) {
        if (press != null) return true; // another button while dragging: ignore it
        PressAction action = ControlPointGestures.decidePress(e.getButton(), targetAt(e.getX(), e.getY()), bGameControls);
        return action == PressAction.DRAG_CONTROL_POINT && grab(e);
    }

    /**
     * Grabs the control point under the press, whatever the button.
     * For callers that apply their own press rule.
     *
     * @return true when a control point was grabbed
     */
    public boolean grab(MouseEvent e) {
        MapNode node = curveManager.getControlNodeAt(e.getX(), e.getY());
        if (node == null) return false;
        CurveManager.CurveInfo info = curveManager.getCurveNode(node);
        if (info == null) return false;
        press = e;
        point = node;
        curve = info.getCurve();
        Point2D mouseWorld = screenPosToWorldPos(e.getX(), e.getY());
        grabOffsetX = node.getX() - mouseWorld.getX();
        grabOffsetZ = node.getZ() - mouseWorld.getY();
        dragging = false;
        showMoveCursor(true);
        return true;
    }

    public boolean isCapturing() { return press != null; }

    /** @return true when the event comes from the button that grabbed the point */
    public boolean isCapturedButton(MouseEvent e) { return press != null && e.getButton() == press.getButton(); }

    public void mouseDragged(MouseEvent e) {
        if (press == null) return;
        if (!dragging && !ControlPointGestures.isPastDragThreshold(press.getX(), press.getY(), e.getX(), e.getY())) return;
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
        press = null;
        point = null;
        curve = null;
        dragging = false;
        mouseMoved(e);
        return click;
    }

    /** Hover feedback: a move cursor over a control point. */
    public void mouseMoved(MouseEvent e) {
        if (press != null) return;
        showMoveCursor(curveManager.isCurvePreviewCreated() && curveManager.getControlNodeAt(e.getX(), e.getY()) != null);
    }

    private void showMoveCursor(boolean show) {
        if (show == moveCursorShown) return;
        moveCursorShown = show;
        getMapPanel().setCursor(show ? Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR) : Cursor.getDefaultCursor());
    }
}
