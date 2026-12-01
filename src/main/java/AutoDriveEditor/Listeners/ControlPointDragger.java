package AutoDriveEditor.Listeners;

import AutoDriveEditor.Classes.Curves.BezierCurve;
import AutoDriveEditor.Classes.Curves.CurveHandleDisplay;
import AutoDriveEditor.Classes.Curves.HandleConstraint;
import AutoDriveEditor.Classes.Interfaces.CurveInterface;
import AutoDriveEditor.Classes.Interfaces.WidgetInterface;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.Listeners.ControlPointGestures.PressAction;
import AutoDriveEditor.Listeners.ControlPointGestures.PressTarget;
import AutoDriveEditor.Managers.CurveManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.ToolSettings;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.curveManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.getNodeAtScreenPosition;
import static AutoDriveEditor.GUI.MapPanel.screenPosToWorldPos;
import static AutoDriveEditor.GUI.MapPanel.worldPosToScreenPos;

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
    private ConstrainedHandleDrag handleDrag;
    private boolean dragging;
    private boolean moveCursorShown;
    // set instead of point and curve when the press grabbed the end of a pending path
    private LinkEnd pathEnd;

    private static MapNode hoveredHandle;
    private static MapNode draggedHandle;
    // the line(s) a Ctrl-dragged handle slides along, drawn while Ctrl holds it
    private static CurveInterface constrainedCurve;
    private static List<HandleConstraint.Line> constraintLines = new ArrayList<>();

    /** With Ctrl, a single handle near the crossing of both outer lines snaps to it within this many pixels. */
    public static final int CROSSING_SNAP_PX = 12;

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
        handleDrag = new ConstrainedHandleDrag(node.getWorldPosition2D(), screenPosToWorldPos(e.getX(), e.getY()));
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
        double snap = screenPosToWorldPos(e.getX() + CROSSING_SNAP_PX, e.getY()).distance(mouseWorld);
        CurveInterface dragged = curve;
        MapNode handle = point;
        Point2D target = handleDrag.next(mouseWorld, e.isControlDown(), d -> constrain(dragged, handle, d, snap), point.getWorldPosition2D());
        HandleConstraint.Result held = handleDrag.getActiveConstraint();
        constrainedCurve = held != null ? curve : null;
        constraintLines = held != null ? held.lines : new ArrayList<>();
        curve.dragControlPoint(point, target.getX() - point.getX(), target.getY() - point.getZ(), e.getX(), e.getY());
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
        handleDrag = null;
        dragging = false;
        draggedHandle = null;
        constrainedCurve = null;
        constraintLines = new ArrayList<>();
        getMapPanel().repaint();
        mouseMoved(e);
        return click;
    }

    /**
     * Where a handle goes with Ctrl held (see {@link HandleConstraint}): on the outer line of the
     * end it belongs to. Only Bézier curves have such ends.
     *
     * @return the constrained position, or null when Ctrl does nothing for this handle
     */
    public static HandleConstraint.Result constrain(CurveInterface curve, MapNode handle, Point2D desired, double snapRadius) {
        if (!(curve instanceof BezierCurve)) return null;
        List<MapNode> active = curve.getActiveControlPoints();
        int index = active.indexOf(handle);
        if (index < 0) return null;
        HandleConstraint.Line[] lines = endLines((BezierCurve) curve);
        return HandleConstraint.constrain(desired, index, active.size(), lines[0], lines[1], snapRadius);
    }

    // a pending curve's ends may be new nodes on a link: the pending path knows their roads
    private static HandleConstraint.Line[] endLines(BezierCurve curve) {
        for (PendingPath path : LinkButton.pendingPaths()) {
            if (path.getCurve() == curve) return new HandleConstraint.Line[]{path.outerLine(true), path.outerLine(false)};
        }
        MapNode start = curve.getStartNode(), end = curve.getEndNode();
        return new HandleConstraint.Line[]{lineOf(start, end), lineOf(end, start)};
    }

    private static HandleConstraint.Line lineOf(MapNode node, MapNode other) {
        List<Point2D> links = new ArrayList<>();
        for (MapNode n : node.incoming) links.add(n.getWorldPosition2D());
        for (MapNode n : node.outgoing) links.add(n.getWorldPosition2D());
        return HandleConstraint.outerLine(node.getWorldPosition2D(), links, other.getWorldPosition2D());
    }

    /** Opacity of a road line while Ctrl does not hold its handle on it. */
    public static final float GUIDE_ALPHA_IDLE = 0.4f;

    /** A road line shown for a handle that slides on it with Ctrl. */
    public static final class Guide {
        public final HandleConstraint.Line line;
        public final MapNode handle;
        /** True while Ctrl holds the handle on this line. */
        public final boolean held;

        Guide(HandleConstraint.Line line, MapNode handle, boolean held) {
            this.line = line;
            this.handle = handle;
            this.held = held;
        }
    }

    /**
     * The road lines to show on a curve: for each end with a road, its line, drawn past the handle
     * that slides on it with Ctrl (the first handle for the start, the last for the end; a single
     * handle has both). The lines are the ones {@link #constrain} projects on.
     *
     * @param held the lines Ctrl holds a handle of this curve on, empty for none
     */
    public static List<Guide> guides(CurveInterface curve, List<HandleConstraint.Line> held) {
        List<Guide> guides = new ArrayList<>();
        if (!(curve instanceof BezierCurve)) return guides;
        List<MapNode> handles = curve.getActiveControlPoints();
        if (handles.isEmpty()) return guides;
        HandleConstraint.Line[] lines = endLines((BezierCurve) curve);
        if (lines[0] != null) guides.add(new Guide(lines[0], handles.get(0), isHeld(lines[0], held)));
        if (lines[1] != null) guides.add(new Guide(lines[1], handles.get(handles.size() - 1), isHeld(lines[1], held)));
        return guides;
    }

    private static boolean isHeld(HandleConstraint.Line line, List<HandleConstraint.Line> held) {
        for (HandleConstraint.Line h : held) {
            if (h.origin.distance(line.origin) < 1e-9 && h.direction.distance(line.direction) < 1e-9) return true;
        }
        return false;
    }

    /** Opacity of a cone's fill while Ctrl holds its handle; idle cones are dimmed like their line. */
    public static final float CONE_FILL_ALPHA = 0.13f;

    /**
     * The cone around a road guide line, in screen coordinates: from the end node, half-angle the
     * Target speed's turn limit, as far along as the guide line. A handle inside it makes the
     * curve leave the road by less than that turn, so AutoDrive does not slow down there.
     */
    public static final class Cone {
        public final Point2D apex;
        public final Point2D left;
        public final Point2D right;
        /** The guide line drawn on its axis. */
        public final Line2D guide;
        public final boolean held;

        Cone(Point2D apex, Point2D left, Point2D right, Line2D guide, boolean held) {
            this.apex = apex;
            this.left = left;
            this.right = right;
            this.guide = guide;
            this.held = held;
        }
    }

    /**
     * The guide lines of the curve's ends (see {@link #guides}) on screen, each with its cone.
     * The half-angle is {@link ToolSettings#getMaxTurnDegrees}, the turn the node spacing keeps under.
     */
    public static List<Cone> cones(CurveInterface curve, List<HandleConstraint.Line> held, java.util.function.Function<Point2D, Point2D> toScreen) {
        List<Cone> cones = new ArrayList<>();
        double half = Math.toRadians(ToolSettings.getMaxTurnDegrees());
        for (Guide guide : guides(curve, held)) {
            Line2D segment = constraintSegment(guide.line, guide.handle.getWorldPosition2D(), toScreen);
            if (segment == null) continue;
            Point2D o = segment.getP1();
            double reach = o.distance(segment.getP2());
            double ux = (segment.getX2() - o.getX()) / reach, uy = (segment.getY2() - o.getY()) / reach;
            double edge = reach / Math.cos(half);
            cones.add(new Cone(o, rotated(o, ux, uy, half, edge), rotated(o, ux, uy, -half, edge), segment, guide.held));
        }
        return cones;
    }

    private static Point2D rotated(Point2D o, double ux, double uy, double angle, double length) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Point2D.Double(o.getX() + length * (c * ux - s * uy), o.getY() + length * (s * ux + c * uy));
    }

    /**
     * Draws the road lines of the curve's ends (see {@link #guides}): first their cones, a faint
     * light grey fill, then the lines, thin and dashed from the end node along the road, past the
     * handle. Both are dim, and full while Ctrl holds the handle on that line.
     */
    public static void drawConstraint(Graphics2D g, CurveInterface owner) {
        if (owner == null) return;
        List<HandleConstraint.Line> held = owner == constrainedCurve ? constraintLines : new ArrayList<>();
        List<Cone> cones = cones(owner, held, MapPanel::worldPosToScreenPos2D);
        for (Cone cone : cones) CurveHandleDisplay.drawCone(g, cone.apex, cone.left, cone.right, CONE_FILL_ALPHA * (cone.held ? 1f : GUIDE_ALPHA_IDLE));
        for (Cone cone : cones) CurveHandleDisplay.drawConstraintLine(g, cone.guide.getP1(), cone.guide.getP2(), cone.held ? 1f : GUIDE_ALPHA_IDLE);
    }

    private static final double DIRECTION_BASELINE = 1000;

    /**
     * The screen segment drawn for a constraint line: from the end node along the line, past the handle.
     *
     * @param toScreen the world to screen mapping
     * @return the segment, or null when the line has no length on screen
     */
    public static Line2D constraintSegment(HandleConstraint.Line line, Point2D handle, java.util.function.Function<Point2D, Point2D> toScreen) {
        // the direction is taken over a long baseline in double precision: a 1 m step rounded to
        // whole pixels tilts the drawn line by degrees at low zoom, or collapses it
        Point2D o = toScreen.apply(line.origin);
        Point2D d = toScreen.apply(new Point2D.Double(line.origin.getX() + DIRECTION_BASELINE * line.direction.getX(),
                line.origin.getY() + DIRECTION_BASELINE * line.direction.getY()));
        Point2D h = toScreen.apply(handle);
        double dx = d.getX() - o.getX(), dy = d.getY() - o.getY(), len = Math.hypot(dx, dy);
        if (len < 1e-9) return null;
        double reach = Math.max(h.distance(o) + 60, 160);
        return new Line2D.Double(o, new Point2D.Double(o.getX() + dx / len * reach, o.getY() + dy / len * reach));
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
