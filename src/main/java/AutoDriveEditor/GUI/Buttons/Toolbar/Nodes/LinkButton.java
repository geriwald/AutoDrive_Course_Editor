package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.GUI.TextPanel;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.Links.LinkEdit;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.GUI.Speed.PreviewSpeeds;
import AutoDriveEditor.GUI.Speed.MapColours;
import AutoDriveEditor.GUI.Speed.SpeedView;
import AutoDriveEditor.Classes.Links.LinkRetype;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.Classes.Links.PendingPathSet;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.ArrowHead;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.GUI.NodeScreenSize;
import AutoDriveEditor.GUI.RenderThreads.ConnectionDrawThread;
import AutoDriveEditor.GUI.ToolPanel.LinkOptionsPage;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.PathWalk;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.ToolSettings;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.*;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.TextPanel.showToolState;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.MultiSelectManager.releaseEndedAreaSelection;
import static AutoDriveEditor.Managers.ScanManager.checkAreaForNodeOverlap;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.BEZIER_CURVE_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.NEW_LINEAR_LINE_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

/**
 * The Link tool (replaces One-way, Two-way, Reverse and Cycle type). Idle, a click on a node or
 * on the map starts a link, a click on a link or an area gives existing links the Tool panel's
 * type. Once its end is placed (a node, a new node at the pointer, or a new node on a link) a
 * link is pending: nothing is written until Apply (Enter), which writes every pending path as one
 * undo step; Cancel (Esc) drops them. Right click drops the path being drawn and never the
 * pending ones.
 */
public class LinkButton extends ConnectionSelectBaseButton {

    private static LinkButton instance;
    private static final PendingPathSet pending = new PendingPathSet();
    private static final List<Runnable> pendingListeners = new CopyOnWriteArrayList<>();
    // the start of the path being drawn, null when none is
    private static LinkEnd drawStart;
    // where the end of the path being drawn would go now, for the preview
    private static LinkEnd pointerEnd;

    private final ScaleAnimIcon icon;

    public LinkButton(JPanel panel) {
        icon = createScaleAnimIcon(BUTTON_ADD_NORMAL_CONNECTION_ICON, false);
        button = createAnimToggleButton(icon, panel, null, null, false, false, this);
        instance = this;
        // one fixed icon: a toolbar icon never follows the tool's settings (spec 3.1);
        // the tooltip names the type a link gets
        ToolSettings.addListener(() -> SwingUtilities.invokeLater(this::updateTooltip));
        // the shape is shared by every pending path
        ToolSettings.addListener(LinkButton::followShape);
        followShape();
        // while links are pending, undo would change the network under them: Apply or Cancel first
        AutoDriveEditor.Managers.ChangeManager.setUndoBlocker(() -> pending.isEmpty() ? null
                : pendingHint(pending.size()));
    }

    private static void followShape() {
        boolean curved = ToolSettings.getShape() == ToolSettings.Shape.CURVE;
        int before = curvedCount();
        pending.setCurves(curved, curveControlPointDefault);
        if (before != curvedCount()) pendingChanged();
    }

    private static int curvedCount() {
        int n = 0;
        for (PendingPath link : pending.getLinks()) if (link.isCurve()) n++;
        return n;
    }

    /** The number of handles of every pending curve, remembered for the next curves. */
    public static void setControlPoints(int count) {
        curveControlPointDefault = count;
        pending.setControlPoints(count);
        pendingChanged();
    }

    /** Reverses every pending path (Reverse direction of the Tool panel). */
    public static void reversePending() {
        pending.reverseAll();
        pendingChanged();
    }

    /** Puts the handles of every pending curve back to their default layout (Reset curve of the Tool panel). */
    public static void resetPending() {
        pending.resetHandles();
        pendingChanged();
    }

    public static List<PendingPath> pendingPaths() { return pending.getLinks(); }

    public static final String STATE_IDLE = "idle", STATE_DRAWING = "drawing", STATE_PENDING = "pending",
            STATE_DRAWING_PENDING = "drawing_pending";

    /** The Controls state: a path being drawn wins over pending paths, whose ends still move. */
    public static String controlState(boolean drawing, boolean pending) {
        if (drawing) return pending ? STATE_DRAWING_PENDING : STATE_DRAWING;
        return pending ? STATE_PENDING : STATE_IDLE;
    }

    @Override
    public ToolControls controls() {
        String move = ToolControls.moveRow().meaningKey;
        return ToolControls.builder()
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_link_click"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DOUBLE_CLICK, "controls_link_double_click"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DRAG, "controls_link_drag"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DRAG, "controls_link_drag_end"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DRAG, "controls_link_ctrl_drag_handle", "Ctrl"))
                .row(GestureRow.keys("controls_link_key_p", "P"))
                .row(GestureRow.keys("controls_link_key_b", "B"))
                .row(GestureRow.keys("controls_link_enter", "Enter"))
                .row(ToolControls.moveRow())
                .row(new GestureRow(GestureRow.Mouse.RIGHT_CLICK, "controls_link_right_click"))
                .row(GestureRow.keys("controls_link_esc", "Esc"))
                .state(STATE_IDLE, "controls_link_click", "controls_link_double_click", "controls_link_drag", "controls_link_key_p", "controls_link_key_b", move,
                        "controls_link_right_click", "controls_link_esc")
                .state(STATE_DRAWING, "controls_link_click", "controls_link_key_p", "controls_link_key_b",
                        "controls_link_right_click", "controls_link_esc")
                .state(STATE_DRAWING_PENDING, "controls_link_click", "controls_link_drag_end", "controls_link_ctrl_drag_handle", "controls_link_key_p", "controls_link_key_b",
                        "controls_link_right_click", "controls_link_esc")
                .state(STATE_PENDING, "controls_link_click", "controls_link_double_click", "controls_link_drag", "controls_link_drag_end",
                        "controls_link_ctrl_drag_handle", "controls_link_key_p", "controls_link_key_b", "controls_link_enter", "controls_link_esc", move)
                .stateFrom(() -> controlState(isDrawing(), hasPendingPaths()))
                .build();
    }

    @Override
    public String getButtonID() { return "LinkButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Links"; }

    // an area selects links only while no link is being drawn
    @Override
    public Boolean useMultiSelection() { return drawStart == null; }

    /**
     * The handle of a pending curve under the pointer, as {curve, handle}, or null. The control
     * point dragger moves it with either button, like any curve handle.
     */
    public static Object[] pendingHandleAt(int x, int y) {
        List<PendingPath> links = pending.getLinks();
        for (int i = links.size() - 1; i >= 0; i--) {
            PendingPath link = links.get(i);
            if (!link.isCurve()) continue;
            MapNode node = link.getCurve().getControlPointAtScreenPosition(x, y);
            if (node != null) return new Object[]{link.getCurve(), node};
        }
        return null;
    }

    /** A pending curve's handle was dragged: the panel's slowest corner follows. */
    public static void handleMoved() { pendingChanged(); }

    //
    // dragging the end points of the pending paths
    //

    // one end of one pending path that follows the drag
    private static final class Slot {
        final PendingPath path;
        final boolean atStart;

        Slot(PendingPath path, boolean atStart) {
            this.path = path;
            this.atStart = atStart;
        }
    }

    private static final List<Slot> dragSlots = new ArrayList<>();
    // the end grabbed, where the drag puts it now, and whether the path being drawn starts there
    private static LinkEnd dragOriginal, dragCurrent;
    private static boolean dragMovesDrawStart;
    private static LinkEnd hoveredEnd;

    /** The end of a pending path under the pointer (topmost path first), or null. */
    public static LinkEnd pendingEndAt(int x, int y) {
        double reach = nodeSizeScaledHalf + AddNodeBaseButton.NODE_HIT_MARGIN_PIXELS;
        List<PendingPath> links = pending.getLinks();
        for (int i = links.size() - 1; i >= 0; i--) {
            for (LinkEnd end : new LinkEnd[]{links.get(i).getEnd(), links.get(i).getStart()}) {
                Point2D p = worldPosToScreenPos(end.getX(), end.getZ());
                if (Math.hypot(p.getX() - x, p.getY() - y) <= reach) return end;
            }
        }
        return null;
    }

    /** True for the end being dragged, or, when none is, the end under the pointer: it is drawn ringed. */
    public static boolean isActiveEnd(LinkEnd end) {
        LinkEnd active = dragCurrent != null ? dragCurrent : hoveredEnd;
        return active != null && end.sameAs(active);
    }

    /** The end under the pointer, for the hover ring. */
    public static void setHoveredEnd(LinkEnd end) {
        if (end == hoveredEnd) return;
        hoveredEnd = end;
        if (editorSplitPane != null) getMapPanel().repaint();
    }

    /**
     * Starts moving an end: every pending path that ends or starts there follows it, and the path
     * being drawn when it starts there. An end on an existing node detaches from it; the node stays.
     */
    public static void beginEndDrag(LinkEnd grabbed) {
        dragSlots.clear();
        for (PendingPath link : pending.getLinks()) {
            if (link.getStart().sameAs(grabbed)) dragSlots.add(new Slot(link, true));
            if (link.getEnd().sameAs(grabbed)) dragSlots.add(new Slot(link, false));
        }
        dragMovesDrawStart = drawStart != null && drawStart.sameAs(grabbed);
        dragOriginal = grabbed;
        dragCurrent = grabbed;
    }

    public static boolean isDraggingEnd() { return dragOriginal != null; }

    /** Puts the dragged end where a click there would end a path: a node, a new end, a link, or the map. */
    public static void dragEndTo(MouseEvent e) {
        if (dragOriginal == null) return;
        LinkEnd target = endAt(e, dragCurrent);
        // back on its own node: the end it had
        if (target.sameAs(dragOriginal)) target = dragOriginal;
        for (Slot slot : dragSlots) slot.path.setEnd(slot.atStart, target);
        if (dragMovesDrawStart) drawStart = target;
        dragCurrent = target;
        pendingChanged();
    }

    /** Drops the dragged end where the pointer is. */
    public static void endEndDrag(MouseEvent e) {
        if (dragOriginal == null) return;
        dragEndTo(e);
        pending.normalize();
        dragSlots.clear();
        dragOriginal = null;
        dragCurrent = null;
        dragMovesDrawStart = false;
        pendingChanged();
    }

    @Override
    public void onButtonCreation() {
        shapeKey(NEW_LINEAR_LINE_SHORTCUT, ToolSettings.Shape.STRAIGHT);
        shapeKey(BEZIER_CURVE_SHORTCUT, ToolSettings.Shape.CURVE);
    }

    // P (straight) and B (curve) turn the tool on in their shape; the key of the current shape cycles the link types
    private void shapeKey(ShortcutManager.ShortcutID id, ToolSettings.Shape shape) {
        Shortcut key = getUserShortcutByID(id);
        if (key == null) return;
        Action action = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!button.isEnabled()) return;
                boolean on = buttonManager.getCurrentButton() == LinkButton.this;
                if (on && ToolSettings.getShape() == shape) {
                    LinkType[] types = LinkType.values();
                    ToolSettings.setLinkType(types[(ToolSettings.getLinkType().ordinal() + 1) % types.length]);
                } else {
                    ToolSettings.setShape(shape);
                    if (!on) buttonManager.makeCurrent(buttonNode);
                }
                showToolState(stateText());
            }
        };
        registerShortcut(this, key, action, getMapPanel());
    }

    /** The Apply curve key: applies the pending paths while this tool is on. */
    public static void applyKey() {
        if (instance == null || buttonManager == null || buttonManager.getCurrentButton() != instance) return;
        if (!pending.isEmpty()) applyPending();
    }

    //
    // state, for the other parts of the editor and the tests
    //

    public static boolean isDrawing() { return drawStart != null; }

    public static int pendingCount() { return pending.size(); }

    public static boolean hasPendingPaths() { return !pending.isEmpty(); }

    /** The existing nodes the path being drawn and the pending paths start or end on. */
    public static java.util.Set<MapNode> pendingNodes() {
        java.util.Set<MapNode> nodes = new java.util.HashSet<>();
        if (drawStart != null && drawStart.getNode() != null) nodes.add(drawStart.getNode());
        for (PendingPath p : pending.getLinks()) {
            if (p.getStart().getNode() != null) nodes.add(p.getStart().getNode());
            if (p.getEnd().getNode() != null) nodes.add(p.getEnd().getNode());
        }
        return nodes;
    }

    /** A path being drawn or paths pending: a right click has something to keep the tool for. */
    public static boolean hasWorkInProgress() { return isDrawing() || hasPendingPaths(); }

    /** "1 path pending: …" or "N paths pending: …". */
    public static String pendingHint(int n) {
        return n == 1 ? getLocaleString("toolbar_link_pending_hint_one")
                : getLocaleString("toolbar_link_pending_hint").replace("{n}", String.valueOf(n));
    }

    public static void addPendingListener(Runnable listener) { pendingListeners.add(listener); }

    public static void removePendingListener(Runnable listener) { pendingListeners.remove(listener); }

    private static void pendingChanged() {
        for (Runnable r : pendingListeners) r.run();
        if (editorSplitPane != null) getMapPanel().repaint();
    }

    // the Tool panel's settings, and the Checks overlap distance under which intermediate nodes are left out
    private static PendingPathSet.Settings applySettings() {
        return new PendingPathSet.Settings(ToolSettings.getLinkType(), ToolSettings.getNodeType().flag(),
                ToolSettings.getSpacing(), AutoDriveEditor.XMLConfig.EditorXML.overlapScanDistance);
    }

    /** Writes every pending path, with the Tool panel's settings, as one undo step. */
    public static void applyPending() {
        if (pending.isEmpty()) return;
        LinkEdit edit = pending.apply(applySettings(), AutoDriveEditor.GUI.MapPanel::getYValueFromHeightMap);
        changeManager.addChangeable(edit);
        for (MapNode n : edit.getCreatedNodes()) checkAreaForNodeOverlap(n);
        setStale(true);
        showToolState(getLocaleString("toolbar_link_applied_infotext"));
        String dropped = droppedMessage(pending.droppedByLastApply());
        if (dropped != null) AutoDriveEditor.GUI.TextPanel.showInTextArea(dropped, false, false);
        pendingChanged();
    }

    /** "Dropped N intermediate nodes too close to other nodes.", or null when none was dropped. */
    public static String droppedMessage(int n) {
        if (n <= 0) return null;
        return n == 1 ? getLocaleString("toolbar_link_close_nodes_dropped_one")
                : getLocaleString("toolbar_link_close_nodes_dropped").replace("{n}", String.valueOf(n));
    }

    /** Drops the path being drawn and every pending path; nothing is written. */
    public static void cancelPending() {
        dragSlots.clear();
        dragOriginal = null;
        dragCurrent = null;
        dragMovesDrawStart = false;
        drawStart = null;
        pointerEnd = null;
        pending.cancel();
        pendingChanged();
    }

    /**
     * Esc: drops the path being drawn, else cancels the pending paths.
     * @return true when it had something to do
     */
    public static boolean escape() {
        if (drawStart != null) {
            dropDrawing();
            return true;
        }
        if (!pending.isEmpty()) {
            cancelPending();
            showToolState(getLocaleString("toolbar_link_cancelled_infotext"));
            return true;
        }
        return false;
    }

    private static void dropDrawing() {
        drawStart = null;
        pointerEnd = null;
        showToolState(getLocaleString(pending.isEmpty() ? "toolbar_link_dropped_infotext" : "toolbar_link_dropped_kept_infotext"));
        pendingChanged();
    }

    //
    // mouse
    //

    @Override
    public void onButtonSelect() {
        showToolState(stateText());
    }

    /** "Drawing a path" while a path is drawn, else nothing: the Pending section counts the pending paths. */
    @Override
    public String stateText() { return drawStart != null ? getLocaleString("toolbar_link_drawing_state") : ""; }

    @Override
    public void onButtonDeselect() {
        super.onButtonDeselect();
        drawStart = null;
        pointerEnd = null;
        // another tool, or no tool: what is pending is applied, never dropped
        applyPending();
        pendingChanged();
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        if (buttonManager.getCurrentButton() != this) return;
        if (drawStart != null) {
            pointerEnd = endAt(e);
            getMapPanel().repaint();
        } else {
            super.mouseMoved(e);
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (drawStart == null) super.mouseDragged(e);
    }

    @Override
    public void mousePressed(MouseEvent e) {
        if (e.getButton() == MouseEvent.BUTTON3) rightClick();
    }

    private void rightClick() {
        if (drawStart != null) {
            dropDrawing();
        } else if (!pending.isEmpty()) {
            // the text panel says why nothing happened
            TextPanel.showInTextArea(pendingHint(pending.size()), true, false);
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (e.getButton() != MouseEvent.BUTTON1 || buttonManager.getCurrentButton() != this) return;
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        // a click on a pending curve's handle does nothing else
        if (drawStart == null && pendingHandleAt(e.getX(), e.getY()) != null) return;
        if (drawStart == null) {
            if (releaseEndedAreaSelection()) {
                if (!connectionsList.isEmpty()) retype(new ArrayList<>(connectionsList), world.getX(), world.getY());
                resetConnectionList();
                return;
            }
            LinkEnd start = existingEndAt(e);
            if (start == null) {
                ConnectionSplitter.Hit hit = AddNodeBaseButton.connectionHitAt(world.getX(), world.getY());
                if (hit != null) {
                    if (e.getClickCount() >= 2) {
                        retypePath(hit.start, hit.end, world.getX(), world.getY());
                        return;
                    }
                    List<Connection> one = new ArrayList<>();
                    one.add(new Connection(hit.start, hit.end, AutoDriveEditor.RoadNetwork.RoadMap.getConnection(hit.start, hit.end)));
                    lastClickEdit = retype(one, world.getX(), world.getY());
                    return;
                }
                // a click on the empty map starts the link from a new node, created with the link
                start = freeEndAt(e);
            }
            drawStart = start;
            pointerEnd = null;
            showToolState(stateText());
            pendingChanged();
        } else {
            LinkEnd end = endAt(e);
            if (end.sameAs(drawStart)) {
                dropDrawing();
                return;
            }
            pending.add(new PendingPath(drawStart, end));
            // always continuous: the next link starts at this end at once
            drawStart = end;
            pointerEnd = null;
            showToolState(stateText());
            pendingChanged();
        }
    }

    /** The tool picks nodes with a margin: the map hovers that node, not a link beside it. */
    @Override
    public MapNode hoverNodeAt(int screenX, int screenY) { return AddNodeBaseButton.nodeNear(screenX, screenY); }

    // a node, or the new end of a pending path, under the pointer
    private static LinkEnd existingEndAt(MouseEvent e) { return existingEndAt(e, null); }

    // as above, leaving out a new end (the one being dragged)
    private static LinkEnd existingEndAt(MouseEvent e, LinkEnd ignored) {
        MapNode node = AddNodeBaseButton.nodeNear(e.getX(), e.getY());
        if (node != null && node.isMapNode() && node.isSelectable()) return LinkEnd.at(node);
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        double reach = (nodeSizeScaledHalf + AddNodeBaseButton.NODE_HIT_MARGIN_PIXELS) * mapScale / zoomLevel;
        return pending.newEndNear(world.getX(), world.getY(), reach, ignored);
    }

    // a new node at the pointer, placed with grid and node snapping
    private static LinkEnd freeEndAt(MouseEvent e) {
        AddNodeBaseButton.Placement p = AddNodeBaseButton.placeNewNode(e.getX(), e.getY(), e.isAltDown(), e.isShiftDown());
        return LinkEnd.newAt(p.world.getX(), p.world.getY());
    }

    // where a click ends the link: a node, a pending new end, a new node on a link, or a new node at the pointer
    private static LinkEnd endAt(MouseEvent e) { return endAt(e, null); }

    private static LinkEnd endAt(MouseEvent e, LinkEnd ignored) {
        LinkEnd existing = existingEndAt(e, ignored);
        if (existing != null) return existing;
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        ConnectionSplitter.Hit hit = AddNodeBaseButton.connectionHitAt(world.getX(), world.getY());
        if (hit != null) return LinkEnd.onLink(hit);
        return freeEndAt(e);
    }

    // the undo step of the last single click on a link, taken back when that click becomes a double-click
    private static LinkEdit lastClickEdit;

    /**
     * Gives every link of the list the Tool panel's type, as one undo step; see {@link LinkRetype}.
     * @return the undo step, or null when every link had the type already
     */
    public LinkEdit retype(List<Connection> links, double clickX, double clickZ) {
        List<MapNode[]> pairs = new ArrayList<>();
        for (Connection c : links) pairs.add(new MapNode[]{c.getStartNode(), c.getEndNode()});
        return retypePairs(pairs, pair -> new double[]{clickX, clickZ});
    }

    /**
     * A double-click on the link between a and b: the whole path of the link (see {@link PathWalk}),
     * the links to the junctions it stops at included, gets the Tool panel's type as one undo step,
     * which replaces the one of the double-click's first click. A two-way link made one-way points
     * the way the clicked link does, as a single click would point it.
     */
    public void retypePath(MapNode a, MapNode b, double clickX, double clickZ) {
        changeManager.withdraw(lastClickEdit);
        lastClickEdit = null;
        PathWalk.Path path = new PathWalk(RoadMap.networkNodesList).fromLink(a, b);
        MapNode[] oriented = LinkKinds.oriented(a, b);
        LinkType now = oriented == null ? null : LinkKinds.kindOf(oriented[0], oriented[1]);
        boolean towardB = oriented != null && now != LinkType.TWO_WAY ? oriented[1] == b
                : Math.hypot(b.x - clickX, b.z - clickZ) <= Math.hypot(a.x - clickX, a.z - clickZ);
        List<MapNode> chain = path.chain;
        boolean aFirst = true;
        for (int i = 0; i + 1 < chain.size(); i++) {
            if (chain.get(i) == a && chain.get(i + 1) == b) break;
            if (chain.get(i) == b && chain.get(i + 1) == a) { aFirst = false; break; }
        }
        // along the chain's order or against it: each link is "clicked" at the end it should point to
        boolean along = towardB == aFirst;
        retypePairs(path.links(), pair -> {
            MapNode to = along ? pair[1] : pair[0];
            return new double[]{to.x, to.z};
        });
    }

    private LinkEdit retypePairs(List<MapNode[]> pairs, java.util.function.Function<MapNode[], double[]> clickFor) {
        LinkType type = ToolSettings.getLinkType();
        LinkEdit.Builder edit = new LinkEdit.Builder();
        Set<String> done = new HashSet<>();
        for (MapNode[] pair : pairs) {
            MapNode s = pair[0], t = pair[1];
            String key = Math.min(s.id, t.id) + ":" + Math.max(s.id, t.id);
            if (!done.add(key) || !s.isSelectable() || !t.isSelectable()) continue;
            edit.touch(s).touch(t);
            double[] click = clickFor.apply(pair);
            LinkRetype.apply(s, t, type, click[0], click[1]);
        }
        LinkEdit result = edit.finish();
        if (result.isEmpty()) {
            showToolState(getLocaleString("toolbar_link_same_type_infotext"));
            return null;
        }
        changeManager.addChangeable(result);
        setStale(true);
        if (editorSplitPane != null) getMapPanel().repaint();
        return result;
    }

    @Override
    protected void filterConnections() {
        connectionsList.removeIf(connection -> !connection.isSelectable());
    }

    //
    // drawing
    //

    @Override
    public void drawToScreen(Graphics g) {
        if (buttonManager.getCurrentButton() != this) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (drawStart == null && !connectionsList.isEmpty()) {
            // the links an idle click or the area would retype
            g2.setStroke(new BasicStroke(Math.max(4f, (float) nodeSizeScaledHalf), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(new Color(255, 255, 255, 90));
            for (Connection c : connectionsList) {
                Point s = worldPosToScreenPos(c.getStartNode().x, c.getStartNode().z);
                Point t = worldPosToScreenPos(c.getEndNode().x, c.getEndNode().z);
                g2.drawLine(s.x, s.y, t.x, t.y);
            }
        }
        g2.setComposite(AlphaComposite.SrcOver.derive(0.6f));
        double spacing = ToolSettings.getSpacing();
        // the intermediate nodes Apply leaves out for being too close to another node are not drawn
        java.util.Map<PendingPath, boolean[]> dropped = pending.droppedIntermediates(applySettings(), AutoDriveEditor.GUI.MapPanel::getYValueFromHeightMap);
        for (PendingPath link : pending.getLinks()) drawLink(g2, link, spacing, dropped.get(link));
        if (drawStart != null) {
            LinkEnd end = pointerEnd;
            if (end == null) {
                Point2D world = screenPosToWorldPos(AutoDriveEditor.Listeners.MouseListener.currentMouseX, AutoDriveEditor.Listeners.MouseListener.currentMouseY);
                end = LinkEnd.newAt(world.getX(), world.getY());
            }
            if (!end.sameAs(drawStart)) drawLink(g2, new PendingPath(drawStart, end), spacing, null);
            else drawNewNode(g2, drawStart);
        }
        g2.dispose();
    }

    private static void drawLink(Graphics2D g2, PendingPath link, double spacing, boolean[] dropped) {
        // an end dragged onto the other end of its path: nothing to draw until it moves on
        if (link.getStart().sameAs(link.getEnd())) return;
        LinkType type = ToolSettings.getLinkType();
        int flag = ToolSettings.getNodeType().flag();
        List<Point2D> world = new ArrayList<>();
        world.add(new Point2D.Double(link.getStart().getX(), link.getStart().getZ()));
        List<Point2D> points = link.intermediates(spacing);
        for (int i = 0; i < points.size(); i++) {
            if (dropped != null && i < dropped.length && dropped[i]) continue;
            world.add(points.get(i));
        }
        world.add(new Point2D.Double(link.getEnd().getX(), link.getEnd().getZ()));
        List<Point2D> chain = new ArrayList<>();
        for (Point2D q : world) chain.add(worldPosToScreenPos(q.getX(), q.getY()));
        // the speeds, nodes or links: every node of the path, its ends included, as it will be once built
        double[] turns = MapColours.showsSpeeds() ? PreviewSpeeds.turns(world, junction(link.getStart()), junction(link.getEnd()), type) : null;
        drawPreviewChain(g2, chain, type, flag, turns);
        if (!SpeedView.isOn() && link.getStart().isNew()) drawNewNode(g2, link.getStart());
        if (!SpeedView.isOn() && link.getEnd().isNew()) drawNewNode(g2, link.getEnd());
        if (isActiveEnd(link.getStart())) drawEndRing(g2, link.getStart());
        else if (isActiveEnd(link.getEnd())) drawEndRing(g2, link.getEnd());
        if (link.isCurve()) {
            Graphics2D aids = (Graphics2D) g2.create();
            aids.setComposite(AlphaComposite.SrcOver);
            link.getCurve().drawEditAids(aids);
            aids.dispose();
        }
    }

    /**
     * Draws a preview chain of links, given in screen positions from the forward end on, in the
     * colours the map gives the link type, with its inner nodes as dots of the flag's colour.
     * The Link tool's pending paths and the Select tool's resample preview look the same.
     */
    public static void drawPreviewChain(Graphics2D g2, List<Point2D> chain, LinkType type, int flag) {
        drawPreviewChain(g2, chain, type, flag, null);
    }

    // the existing links at an end of a pending path: none for a new node, the split link's for an end on a link
    private static PreviewSpeeds.Junction junction(LinkEnd end) {
        if (end.getNode() != null) return PreviewSpeeds.of(end.getNode(), PreviewSpeeds.none());
        if (end.getLink() != null) return PreviewSpeeds.split(end.getLink().start, end.getLink().end);
        return null;
    }

    /**
     * The same, with the turn at every node of the chain (its ends included), or null: with the
     * speed view on, every node is drawn in its speed colour instead of the flag's, and with
     * Links › Speed every link in the colour of its slower end.
     */
    public static void drawPreviewChain(Graphics2D g2, List<Point2D> chain, LinkType type, int flag, double[] turns) {
        boolean direction = MapColours.links() == MapColours.Links.DIRECTION;
        for (int i = 0; i + 1 < chain.size(); i++) {
            Color colour = previewLinkColour(type, flag, turns, i);
            if (type == LinkType.REVERSE_PLUS_ONE_WAY) {
                // one line in the Reverse + one-way colour under both arrows, as the map will draw it
                Point2D s = chain.get(i), t = chain.get(i + 1);
                ConnectionDrawThread.drawReverseOneWayPair(g2, new Polygon(), (int) s.getX(), (int) s.getY(), (int) t.getX(), (int) t.getY(),
                        nodeSizeScaled, NodeScreenSize.arrowBase(nodeSize, zoomLevel), bFilledArrows, ArrowHead.arrowVisible(nodeSizeScaled),
                        direction ? colourConnectReverseOneWay : colour, colour, direction ? Connection.ConnectionType.REVERSE.getColor(flag) : colour);
            } else {
                drawArrowBetween(g2, chain.get(i), chain.get(i + 1), type == LinkType.TWO_WAY, colour);
            }
        }
        if (turns != null && SpeedView.isOn() && turns.length == chain.size()) {
            for (int i = 0; i < chain.size(); i++) drawSpeedDot(g2, chain.get(i), turns[i]);
        } else {
            for (int i = 1; i + 1 < chain.size(); i++) drawDot(g2, chain.get(i), flag);
        }
    }

    /** A preview node in the speed view's colour for its turn, the map's speed node image. */
    public static void drawSpeedDot(Graphics2D g2, Point2D p, double turnDegrees) {
        int d = (int) Math.max(4, nodeSizeScaled);
        Color colour = SpeedView.colourOf(new AutoDriveEditor.GUI.Checks.NodeSpeed(turnDegrees));
        // opaque, even on a translucent pending path: a blended colour would read as another speed
        Graphics2D g = (Graphics2D) g2.create();
        g.setComposite(AlphaComposite.SrcOver);
        g.drawImage(SpeedView.nodeImage(colour, d), (int) Math.round(p.getX() - d / 2.0), (int) Math.round(p.getY() - d / 2.0), null);
        g.dispose();
    }

    // the hover of a draggable end: a ring in the colour of a hovered curve handle, on a dark edge
    private static void drawEndRing(Graphics2D g2, LinkEnd end) {
        Point2D p = worldPosToScreenPos(end.getX(), end.getZ());
        double r = Math.max(6, nodeSizeScaledHalf + 3);
        java.awt.geom.Ellipse2D ring = new java.awt.geom.Ellipse2D.Double(p.getX() - r, p.getY() - r, 2 * r, 2 * r);
        Graphics2D g = (Graphics2D) g2.create();
        g.setComposite(AlphaComposite.SrcOver);
        g.setColor(AutoDriveEditor.Classes.Curves.CurveHandleDisplay.HANDLE_OUTLINE);
        g.setStroke(new BasicStroke(4.5f));
        g.draw(ring);
        g.setColor(AutoDriveEditor.Classes.Curves.CurveHandleDisplay.pointFill(true, colourNodeControl, UIManager.getColor("Component.accentColor")));
        g.setStroke(new BasicStroke(2.5f));
        g.draw(ring);
        g.dispose();
    }

    /**
     * The colour of the preview link from chain node i to i + 1 in the Links mode: the link type's
     * (Direction), blue or orange by the node type being drawn (Priority), or the colour of the
     * slower of its two ends (Speed; the link type's while the turns are not known).
     */
    public static Color previewLinkColour(LinkType type, int flag, double[] turns, int i) {
        switch (MapColours.links()) {
            case PRIORITY:
                return MapColours.priorityColour(MapNode.isSubprio(flag));
            case SPEED:
                if (turns != null && i + 1 < turns.length) {
                    return MapColours.speedColour(new AutoDriveEditor.GUI.Checks.NodeSpeed(turns[i]), new AutoDriveEditor.GUI.Checks.NodeSpeed(turns[i + 1]));
                }
                return forwardColour(type, flag);
            default:
                return forwardColour(type, flag);
        }
    }

    private static Color forwardColour(LinkType type, int flag) {
        switch (type) {
            case TWO_WAY: return Connection.ConnectionType.DUAL.getColor(flag);
            case REVERSE: return Connection.ConnectionType.REVERSE.getColor(flag);
            default: return Connection.ConnectionType.REGULAR.getColor(flag);
        }
    }

    private static void drawNewNode(Graphics2D g2, LinkEnd end) {
        drawDot(g2, worldPosToScreenPos(end.getX(), end.getZ()), ToolSettings.getNodeType().flag());
    }

    private static void drawDot(Graphics2D g2, Point2D p, int flag) {
        g2.setColor(MapNode.isSubprio(flag) ? colourNodeSubprio : colourNodeRegular);
        int d = (int) Math.max(4, nodeSizeScaled);
        g2.fillOval((int) (p.getX() - d / 2.0), (int) (p.getY() - d / 2.0), d, d);
    }

    //
    // texts
    //

    private static String typeName() {
        return getLocaleString("toolpanel_link_type_" + ToolSettings.getLinkType().name().toLowerCase(Locale.ROOT));
    }

    @Override
    public String getInfoText() {
        return getLocaleString("toolbar_link_infotext").replace("{type}", typeName());
    }

    @Override
    public JComponent createToolOptions() { return new LinkOptionsPage(); }

    @Override
    public boolean usesNodeType() { return true; }

    @Override
    public boolean usesLinkType() { return true; }

    @Override
    protected ShortcutManager.ShortcutID toolTipShortcut() { return ShortcutManager.ShortcutID.NEW_LINEAR_LINE_SHORTCUT; }
}
