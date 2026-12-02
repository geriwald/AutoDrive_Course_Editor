package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.Links.LinkEdit;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.Classes.Links.PendingPathSet;
import AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlanner;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingWriter;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.GUI.TextPanel;
import AutoDriveEditor.GUI.ToolPanel.ManoeuvreOptionsPage;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.TextPanel.showToolState;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.ScanManager.checkAreaForNodeOverlap;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;

/**
 * The Manoeuvre tool, with its first manoeuvre: Reverse parking (spec
 * docs/specs/2026-12-01-reverse-parking-tool-design.md). Click the garage, then the turnaround;
 * the manoeuvre is pending until Apply (Enter), which writes it as one undo step, or Cancel (Esc).
 * While pending, the garage and the turnaround move freely (a drop on a node merges into it), the
 * door and Align slide on the axis, and a click on a node of another road makes it the road.
 */
public class ManoeuvreButton extends BaseButton {

    /** The points of a pending manoeuvre a drag can move. */
    public enum Handle {
        GARAGE, DOOR, ALIGN, TURNAROUND,
        // the road joints, one per curve (spec 16.7): they slide along the road
        IN_BEFORE(ReverseParkingPlan.Role.ENTRY_BEFORE), OUT_BEFORE(ReverseParkingPlan.Role.EXIT_BEFORE),
        IN_AFTER(ReverseParkingPlan.Role.ENTRY_AFTER), OUT_AFTER(ReverseParkingPlan.Role.EXIT_AFTER);

        /** The curve of a road joint, null for the other points. */
        public final ReverseParkingPlan.Role role;

        Handle() { this(null); }

        Handle(ReverseParkingPlan.Role role) { this.role = role; }

        public static Handle of(ReverseParkingPlan.Role role) {
            for (Handle h : values()) if (h.role == role) return h;
            return null;
        }
    }

    public static final String STATE_IDLE = "idle", STATE_GARAGE = "garage", STATE_PENDING = "pending";

    private static ManoeuvreButton instance;
    private static final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    // the manoeuvre: the picked ends, the door and Align where the user slid them (null: default),
    // the road the user picked (null: the road nearest the garage)
    private static LinkEnd garage, turnaround;
    private static Point2D door, align;
    // the road joints the user slid, as distances from the crossing along the road
    private static final java.util.EnumMap<ReverseParkingPlan.Role, Double> joints = new java.util.EnumMap<>(ReverseParkingPlan.Role.class);
    private static MapNode roadNode;
    // secondary roads count as roads: Shift held at the last placement or drag (spec 16.8)
    private static boolean secondaryRoads;
    private static String destinationName;

    // a drag of one point
    private static Handle dragging, hovered;
    private static LinkEnd dragStartEnd;
    private static MapNode mergeCandidate;
    private static boolean mergeRefused, dragMoved;

    public ManoeuvreButton(JPanel panel) {
        ScaleAnimIcon icon = createScaleAnimIcon(BUTTON_MANOEUVRE_ICON, false);
        button = createAnimToggleButton(icon, panel, null, null, false, false, this);
        instance = this;
        Shortcut key = getUserShortcutByID(ShortcutManager.ShortcutID.MANOEUVRE_SHORTCUT);
        if (key != null) {
            registerShortcut(this, key, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled() && !button.isSelected()) buttonManager.makeCurrent(buttonNode);
                }
            }, getMapPanel());
        }
        // a pending manoeuvre is not in the network yet: undo waits for Apply or Cancel
        AutoDriveEditor.Managers.ChangeManager.addUndoBlocker(() -> isPending() ? pendingHint() : null);
        ToolSettings.addListener(ManoeuvreButton::changed);
    }

    @Override
    public String getButtonID() { return "ManoeuvreButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Links"; }

    @Override
    public String getInfoText() { return getLocaleString("toolbar_manoeuvre_infotext"); }

    @Override
    public Boolean showHoverNodeSelect() { return true; }

    @Override
    public JComponent createToolOptions() { return new ManoeuvreOptionsPage(); }

    @Override
    protected ShortcutManager.ShortcutID toolTipShortcut() { return ShortcutManager.ShortcutID.MANOEUVRE_SHORTCUT; }

    @Override
    public ToolControls controls() {
        String move = ToolControls.moveRow().meaningKey;
        return ToolControls.builder()
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_manoeuvre_pick_garage"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_manoeuvre_pick_turnaround"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DRAG, "controls_manoeuvre_drag_point"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DRAG, "controls_manoeuvre_drag_slide"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DRAG, "controls_manoeuvre_drag_joint"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_manoeuvre_pick_road"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_manoeuvre_secondary_road", "Shift"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DRAG, "controls_manoeuvre_merge"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DRAG, "controls_manoeuvre_no_merge", "Alt"))
                .row(GestureRow.keys("controls_manoeuvre_enter", "Enter"))
                .row(ToolControls.moveRow())
                .row(new GestureRow(GestureRow.Mouse.RIGHT_CLICK, "controls_manoeuvre_right_click"))
                .row(GestureRow.keys("controls_manoeuvre_esc", "Esc"))
                .state(STATE_IDLE, "controls_manoeuvre_pick_garage", move, "controls_manoeuvre_right_click")
                .state(STATE_GARAGE, "controls_manoeuvre_pick_turnaround", "controls_manoeuvre_secondary_road", "controls_manoeuvre_right_click", "controls_manoeuvre_esc")
                .state(STATE_PENDING, "controls_manoeuvre_drag_point", "controls_manoeuvre_drag_slide", "controls_manoeuvre_drag_joint", "controls_manoeuvre_pick_road", "controls_manoeuvre_secondary_road",
                        "controls_manoeuvre_merge", "controls_manoeuvre_no_merge", "controls_manoeuvre_enter", "controls_manoeuvre_esc", move)
                .stateFrom(ManoeuvreButton::controlState)
                .build();
    }

    public static String controlState() {
        if (garage == null) return STATE_IDLE;
        return turnaround == null ? STATE_GARAGE : STATE_PENDING;
    }

    @Override
    public String stateText() {
        if (garage == null) return getLocaleString("toolbar_manoeuvre_state_pick_garage");
        if (turnaround == null) return getLocaleString("toolbar_manoeuvre_state_pick_turnaround");
        return "";
    }

    //
    // state, for the page, the editor's key and save rules, and the tests
    //

    public static boolean isPending() { return garage != null && turnaround != null; }

    /** A garage picked or a manoeuvre pending: a right click or Esc has something to cancel. */
    public static boolean hasWorkInProgress() { return garage != null; }

    public static LinkEnd getGarage() { return garage; }

    public static LinkEnd getTurnaround() { return turnaround; }

    public static Handle getDragging() { return dragging; }

    public static MapNode getMergeCandidate() { return mergeCandidate; }

    public static String getDestinationName() { return destinationName; }

    public static void setDestinationName(String name) { destinationName = name; }

    public static void addListener(Runnable r) { listeners.add(r); }

    public static void removeListener(Runnable r) { listeners.remove(r); }

    private static void changed() {
        for (Runnable r : listeners) r.run();
        if (editorSplitPane != null) getMapPanel().repaint();
    }

    public static String pendingHint() { return getLocaleString("toolbar_manoeuvre_pending_hint"); }

    public static String secondaryRoadHint() { return getLocaleString("toolbar_manoeuvre_secondary_road_hint"); }

    public static boolean usesSecondaryRoads() { return secondaryRoads; }

    // Shift at a placement or a drag; a secondary road picked with Shift stays allowed
    private static void followShift(MouseEvent e) {
        secondaryRoads = e.isShiftDown() || (roadNode != null && MapNode.isSubprio(roadNode.flag));
    }

    // after a placement: no main road in reach but a secondary one, so the text panel says how to use it
    private static void hintSecondaryRoad() {
        ReverseParkingPlan plan = plan();
        if (plan != null && plan.secondaryRoadCrosses) TextPanel.showInTextArea(secondaryRoadHint(), true, false);
    }

    /** The plan of the pending manoeuvre, read from the network as it is now; null when nothing is pending. */
    public static ReverseParkingPlan plan() {
        if (!isPending()) return null;
        return plan(new Point2D.Double(turnaround.getX(), turnaround.getZ()), turnaround.getNode());
    }

    /**
     * The plan and the preview chains drawn from it, kept until an input changes: the points, the
     * road picked, the settings, the network's links and size, or the position of a node the plan
     * read (the road, the garage, the turnaround). The map repaints many times a second; planning
     * scans the whole network.
     */
    private static final class Cached {
        final List<Object> key;
        final ReverseParkingPlan plan;
        final LinkEnd turnaroundEnd;
        final List<MapNode> watched = new ArrayList<>();
        final double[] coords;
        List<Object[]> chains;

        Cached(List<Object> key, ReverseParkingPlan plan, LinkEnd turnaroundEnd) {
            this.key = key;
            this.plan = plan;
            this.turnaroundEnd = turnaroundEnd;
            if (plan.road != null) watched.addAll(plan.road.chain);
            if (garage.getNode() != null) watched.add(garage.getNode());
            if (turnaroundEnd.getNode() != null) watched.add(turnaroundEnd.getNode());
            coords = new double[watched.size() * 3];
            for (int i = 0; i < watched.size(); i++) {
                MapNode n = watched.get(i);
                coords[3 * i] = n.x;
                coords[3 * i + 1] = n.y;
                coords[3 * i + 2] = n.z;
            }
        }

        boolean stillValid(List<Object> now) {
            if (!key.equals(now)) return false;
            for (int i = 0; i < watched.size(); i++) {
                MapNode n = watched.get(i);
                if (n.x != coords[3 * i] || n.y != coords[3 * i + 1] || n.z != coords[3 * i + 2]) return false;
            }
            return true;
        }
    }

    private static Cached cache;

    private static Cached cached(Point2D t, MapNode tNode) {
        ManoeuvreVehicle vehicle = ToolSettings.getManoeuvreVehicle();
        List<Object> key = java.util.Arrays.asList(garage.getX(), garage.getZ(), garage.getNode(), t.getX(), t.getY(), tNode,
                door, align, new java.util.EnumMap<>(joints), roadNode, secondaryRoads, vehicle, ToolSettings.getManoeuvreNodeType(), ToolSettings.getSpacing(),
                ToolSettings.getTargetSpeed(), EditorXML.overlapScanDistance, MapNode.getTopologyRevision(),
                RoadMap.networkNodesList == null ? 0 : RoadMap.networkNodesList.size(), markerName());
        if (cache != null && cache.stillValid(key)) return cache;
        // the turnaround end the paths start from: the picked one, or the pointer while it is being chosen
        LinkEnd tEnd = turnaround != null ? turnaround : tNode != null ? LinkEnd.at(tNode) : LinkEnd.newAt(t.getX(), t.getY());
        cache = new Cached(key, computePlan(t, tNode, vehicle), tEnd);
        return cache;
    }

    private static ReverseParkingPlan plan(Point2D t, MapNode tNode) { return cached(t, tNode).plan; }

    private static ReverseParkingPlan computePlan(Point2D t, MapNode tNode, ManoeuvreVehicle vehicle) {
        ReverseParkingPlanner.Input in = new ReverseParkingPlanner.Input();
        in.garage = new Point2D.Double(garage.getX(), garage.getZ());
        in.garageNode = garage.getNode();
        in.turnaround = t;
        in.turnaroundNode = tNode;
        in.door = door;
        in.align = align;
        in.joints = joints.isEmpty() ? null : new java.util.EnumMap<>(joints);
        in.roadNode = roadNode;
        in.secondaryRoads = secondaryRoads;
        in.radius = vehicle.radius;
        in.rigLength = vehicle.length;
        in.overlap = EditorXML.overlapScanDistance;
        in.network = RoadMap.networkNodesList;
        return ReverseParkingPlanner.plan(in);
    }

    /** The destination Apply creates on the garage, or null when the garage already has one. */
    public static String markerName() {
        if (garage == null || (garage.getNode() != null && garage.getNode().hasMapMarker())) return null;
        String name = destinationName == null ? "" : destinationName.trim();
        return name.isEmpty() ? defaultDestinationName() : name;
    }

    public static String defaultDestinationName() {
        return ReverseParkingWriter.uniqueMarkerName(getLocaleString("toolbar_manoeuvre_destination_default"), RoadMap.networkNodesList);
    }

    // the paths of a plan; the turnaround end is passed in, because the live preview runs before one is picked
    private static PendingPathSet paths(ReverseParkingPlan plan, LinkEnd turnaroundEnd) {
        return ReverseParkingWriter.paths(plan, garage, turnaroundEnd, LinkEnd.newAt(plan.door.getX(), plan.door.getY()),
                LinkEnd.newAt(plan.align.getX(), plan.align.getY()), markerName());
    }

    private static PendingPathSet.Settings settings() {
        // the type is unused: every path of a manoeuvre has its own
        return new PendingPathSet.Settings(LinkType.ONE_WAY, ToolSettings.getManoeuvreNodeType().flag(),
                ToolSettings.getSpacing(), EditorXML.overlapScanDistance);
    }

    /**
     * Writes the pending manoeuvre as one undo step.
     * @return true when it was written; false when nothing is pending or a rule fails
     */
    public static boolean applyPending() {
        ReverseParkingPlan plan = plan();
        if (plan == null) return false;
        if (!plan.isValid()) {
            TextPanel.showInTextArea(getLocaleString("toolbar_manoeuvre_invalid"), true, false);
            return false;
        }
        PendingPathSet set = paths(plan, turnaround);
        LinkEdit edit = set.apply(settings(), AutoDriveEditor.GUI.MapPanel::getYValueFromHeightMap);
        if (changeManager != null) changeManager.addChangeable(edit);
        if (editorSplitPane != null) for (MapNode n : edit.getCreatedNodes()) checkAreaForNodeOverlap(n);
        setStale(true);
        reset();
        showToolState(getLocaleString("toolbar_manoeuvre_applied"));
        String dropped = LinkButton.droppedMessage(set.droppedByLastApply());
        if (dropped != null) TextPanel.showInTextArea(dropped, false, false);
        changed();
        return true;
    }

    /** Drops the garage picked and the pending manoeuvre; nothing is written. */
    public static void cancelPending() {
        reset();
        changed();
    }

    private static void reset() {
        joints.clear();
        garage = null;
        turnaround = null;
        door = null;
        align = null;
        roadNode = null;
        secondaryRoads = false;
        destinationName = null;
        dragging = null;
        hovered = null;
        dragStartEnd = null;
        mergeCandidate = null;
        mergeRefused = false;
    }

    /** The Apply key: applies the pending manoeuvre while this tool is on. */
    public static boolean applyKey() {
        if (instance == null || buttonManager == null || buttonManager.getCurrentButton() != instance || !isPending()) return false;
        applyPending();
        return true;
    }

    /**
     * Esc: drops the garage picked, else cancels the pending manoeuvre.
     * @return true when it had something to do
     */
    public static boolean escape() {
        if (garage == null) return false;
        boolean wasPending = isPending();
        cancelPending();
        showToolState(getLocaleString(wasPending ? "toolbar_manoeuvre_cancelled" : "toolbar_manoeuvre_dropped"));
        return true;
    }

    /** Puts a new node back where a merged point is: the manoeuvre no longer uses that node. */
    public static void detach(Handle which) {
        LinkEnd end = which == Handle.GARAGE ? garage : turnaround;
        if (end == null || end.getNode() == null) return;
        LinkEnd free = LinkEnd.newAt(end.getX(), end.getZ());
        if (which == Handle.GARAGE) garage = free; else turnaround = free;
        changed();
    }

    @Override
    public void onButtonSelect() { showToolState(stateText()); }

    @Override
    public void onButtonDeselect() {
        super.onButtonDeselect();
        // another tool: a valid manoeuvre is applied, an invalid one cannot be written and is dropped
        if (isPending() && !applyPending()) {
            TextPanel.showInTextArea(getLocaleString("toolbar_manoeuvre_dropped_invalid"), true, false);
            cancelPending();
        } else if (garage != null) {
            cancelPending();
        }
    }

    //
    // mouse
    //

    private static double reach() { return nodeSizeScaledHalf + AddNodeBaseButton.NODE_HIT_MARGIN_PIXELS + 2; }

    /** The point of the pending manoeuvre under the pointer, or null. */
    public static Handle handleAt(int x, int y) {
        ReverseParkingPlan plan = plan();
        if (plan == null) return null;
        Handle[] order = {Handle.DOOR, Handle.ALIGN, Handle.GARAGE, Handle.TURNAROUND,
                Handle.IN_BEFORE, Handle.OUT_BEFORE, Handle.IN_AFTER, Handle.OUT_AFTER};
        // the nearest within reach: two joints of one side can sit a few pixels apart
        Handle best = null;
        double bestDistance = reach();
        for (Handle h : order) {
            Point2D w = position(plan, h);
            if (w == null) continue;
            Point p = worldPosToScreenPos(w.getX(), w.getY());
            double d = Math.hypot(p.x - x, p.y - y);
            if (d <= bestDistance) {
                best = h;
                bestDistance = d;
            }
        }
        return best;
    }

    private static Point2D position(ReverseParkingPlan plan, Handle h) {
        if (h.role != null) {
            ReverseParkingPlan.Joint j = plan.joint(h.role);
            return j == null ? null : j.position;
        }
        switch (h) {
            case GARAGE: return plan.garage;
            case DOOR: return plan.door;
            case ALIGN: return plan.align;
            default: return plan.turnaround;
        }
    }

    @Override
    public void mousePressed(MouseEvent e) {
        if (buttonManager.getCurrentButton() != this) return;
        if (e.getButton() == MouseEvent.BUTTON3) {
            rightClick();
            return;
        }
        if (e.getButton() != MouseEvent.BUTTON1 || !isPending()) return;
        Handle h = handleAt(e.getX(), e.getY());
        if (h == null) return;
        dragging = h;
        dragMoved = false;
        dragStartEnd = h == Handle.GARAGE ? garage : h == Handle.TURNAROUND ? turnaround : null;
    }

    private static void rightClick() {
        if (garage != null && turnaround == null) {
            cancelPending();
            showToolState(getLocaleString("toolbar_manoeuvre_dropped"));
        } else if (isPending()) {
            TextPanel.showInTextArea(pendingHint(), true, false);
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (dragging == null) return;
        dragMoved = true;
        dragTo(e);
        changed();
    }

    // the dragged point follows the pointer: G and T freely (a node under them is a merge), D and A on the axis
    private static void dragTo(MouseEvent e) {
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        // a joint slides on the road it has; the other points place the manoeuvre, Shift opens secondary roads
        if (dragging.role == null) followShift(e);
        if (dragging == Handle.DOOR) {
            door = world;
            return;
        }
        if (dragging == Handle.ALIGN) {
            align = world;
            return;
        }
        mergeCandidate = null;
        mergeRefused = false;
        if (dragging.role != null) {
            slideJoint(dragging.role, world, e.isAltDown() ? null : AddNodeBaseButton.nodeNear(e.getX(), e.getY()), e.isShiftDown());
            return;
        }
        LinkEnd other = dragging == Handle.GARAGE ? turnaround : garage;
        LinkEnd end;
        MapNode node = e.isAltDown() ? null : AddNodeBaseButton.nodeNear(e.getX(), e.getY());
        if (node != null && node.isMapNode() && node.isSelectable() && !other.is(node)) {
            mergeCandidate = node;
            mergeRefused = dragging == Handle.TURNAROUND && hasLinks(node);
            end = LinkEnd.at(node);
        } else {
            AddNodeBaseButton.Placement p = AddNodeBaseButton.placeNewNode(e.getX(), e.getY(), e.isAltDown(), e.isShiftDown());
            end = LinkEnd.newAt(p.world.getX(), p.world.getY());
        }
        if (dragging == Handle.GARAGE) garage = end; else turnaround = end;
    }

    // a road joint follows the pointer along the road; over a road node of its side it takes that
    // node, a secondary one only with Shift or on a secondary road (spec 16.8)
    private static void slideJoint(ReverseParkingPlan.Role role, Point2D world, MapNode under, boolean shift) {
        ReverseParkingPlan plan = plan();
        if (plan == null || plan.roadLine == null) return;
        boolean before = role.isBefore();
        double d = plan.roadLine.distanceOf(world, before);
        if (under != null && (shift || secondaryRoads || !MapNode.isSubprio(under.flag))) {
            double nd = plan.roadLine.distanceOfNode(under, before);
            if (!Double.isNaN(nd) && nd >= ReverseParkingPlanner.MIN_ROAD && nd <= plan.roadLine.limit(before)) {
                d = nd;
                mergeCandidate = under;
            }
        }
        joints.put(role, d);
    }

    /** For the tests: slides a road joint to a distance from the crossing, as a drag along the road would. */
    public static void slideJoint(ReverseParkingPlan.Role role, double distance) {
        joints.put(role, distance);
        changed();
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        if (buttonManager.getCurrentButton() != this) return;
        // the live preview before the turnaround is picked follows Shift
        if (garage != null && turnaround == null) followShift(e);
        Handle h = handleAt(e.getX(), e.getY());
        boolean repaint = h != hovered || (garage != null && turnaround == null);
        hovered = h;
        if (repaint && editorSplitPane != null) getMapPanel().repaint();
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (e.getButton() != MouseEvent.BUTTON1 || buttonManager.getCurrentButton() != this) return;
        if (dragging != null) {
            Handle h = dragging;
            if (dragMoved) dropDragged(h, e);
            dragging = null;
            mergeCandidate = null;
            mergeRefused = false;
            changed();
            return;
        }
        click(e);
    }

    private static void dropDragged(Handle h, MouseEvent e) {
        dragTo(e);
        if (mergeRefused) {
            // the turnaround must be a free node: back where the drag started
            turnaround = dragStartEnd;
            showToolState(getLocaleString("toolbar_manoeuvre_turnaround_not_free"));
        } else if (mergeCandidate != null) {
            showToolState(getLocaleString("toolbar_manoeuvre_merged").replace("{id}", String.valueOf(mergeCandidate.id)));
        }
        if (h.role == null) hintSecondaryRoad();
        if (garage != null && turnaround != null && garage.sameAs(turnaround)) {
            if (h == Handle.GARAGE) garage = dragStartEnd; else turnaround = dragStartEnd;
        }
    }

    private static void click(MouseEvent e) {
        MapNode node = AddNodeBaseButton.nodeNear(e.getX(), e.getY());
        boolean onNode = node != null && node.isMapNode() && node.isSelectable();
        if (garage == null) {
            garage = onNode ? LinkEnd.at(node) : freeEnd(e);
            showToolState(getLocaleString("toolbar_manoeuvre_state_pick_turnaround"));
        } else if (turnaround == null) {
            if (onNode && garage.is(node)) return;
            if (onNode && hasLinks(node)) {
                showToolState(getLocaleString("toolbar_manoeuvre_turnaround_not_free"));
                return;
            }
            turnaround = onNode ? LinkEnd.at(node) : freeEnd(e);
            followShift(e);
            showToolState("");
            hintSecondaryRoad();
        } else if (onNode && !garage.is(node) && !turnaround.is(node)) {
            pickRoad(node, e.isShiftDown());
        } else {
            TextPanel.showInTextArea(pendingHint(), true, false);
        }
        changed();
    }

    /** A click on a node of another road while pending: that road, when it crosses the axis. */
    public static boolean pickRoad(MapNode node) { return pickRoad(node, false); }

    /** The same with Shift held or not: a node of a secondary road needs Shift (spec 16.8). */
    public static boolean pickRoad(MapNode node, boolean shift) {
        if (MapNode.isSubprio(node.flag) && !shift) {
            TextPanel.showInTextArea(secondaryRoadHint(), true, false);
            return false;
        }
        MapNode before = roadNode;
        boolean beforeSecondary = secondaryRoads;
        roadNode = node;
        secondaryRoads = shift;
        java.util.Map<ReverseParkingPlan.Role, Double> slid = new java.util.EnumMap<>(joints);
        joints.clear();
        ReverseParkingPlan plan = plan();
        if (plan == null || plan.problems.contains(ReverseParkingPlan.Problem.NO_ROAD)) {
            roadNode = before;
            secondaryRoads = beforeSecondary;
            joints.putAll(slid);
            showToolState(getLocaleString("toolbar_manoeuvre_road_not_crossing"));
            changed();
            return false;
        }
        changed();
        return true;
    }

    // for the tests: picks the garage and the turnaround as two clicks would
    public static void pick(LinkEnd g, LinkEnd t) {
        reset();
        garage = g;
        turnaround = t;
        changed();
    }

    /** For the page and the tests: slides the door or Align to a world point (projected and clamped by the planner). */
    public static void slide(Handle h, Point2D world) {
        if (h == Handle.DOOR) door = world;
        else if (h == Handle.ALIGN) align = world;
        changed();
    }

    private static LinkEnd freeEnd(MouseEvent e) {
        AddNodeBaseButton.Placement p = AddNodeBaseButton.placeNewNode(e.getX(), e.getY(), e.isAltDown(), e.isShiftDown());
        return LinkEnd.newAt(p.world.getX(), p.world.getY());
    }

    // a link in either list, or a reverse link into it stored on its start only
    static boolean hasLinks(MapNode n) {
        if (!n.incoming.isEmpty() || !n.outgoing.isEmpty()) return true;
        for (MapNode o : RoadMap.networkNodesList) if (o.outgoing.contains(n)) return true;
        return false;
    }

    //
    // drawing (spec 16.1: P1a rings and labels, P2a road underlay, P3b axis while sliding, P4a merge label)
    //

    private static final Color MEASURE_OK = new Color(80, 200, 90), MEASURE_SHORT = new Color(240, 170, 40),
            MEASURE_BAD = new Color(230, 70, 60), LABEL_BG = new Color(30, 30, 30, 200);

    @Override
    public void drawToScreen(Graphics g) {
        if (buttonManager.getCurrentButton() != this || garage == null) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Cached c;
        if (turnaround == null) {
            // the axis follows the pointer, with the manoeuvre previewed once a road crosses it
            Point2D pointer = screenPosToWorldPos(AutoDriveEditor.Listeners.MouseListener.currentMouseX, AutoDriveEditor.Listeners.MouseListener.currentMouseY);
            if (pointer.distance(garage.getX(), garage.getZ()) < 1e-6) {
                drawPoint(g2, new Point2D.Double(garage.getX(), garage.getZ()), "toolbar_manoeuvre_point_garage", false, false);
                g2.dispose();
                return;
            }
            c = cached(pointer, null);
            dashed(g2, c.plan.garage, c.plan.turnaround, new Color(255, 255, 255, 150));
        } else {
            c = cached(new Point2D.Double(turnaround.getX(), turnaround.getZ()), turnaround.getNode());
        }
        ReverseParkingPlan plan = c.plan;
        if (plan.road != null) drawRoad(g2, plan);
        if (plan.problems.contains(ReverseParkingPlan.Problem.NO_ROAD)) dashed(g2, plan.garage, plan.turnaround, MEASURE_BAD);
        if (!plan.curves.isEmpty()) drawPaths(g2, c);
        if (dragging == Handle.DOOR || dragging == Handle.ALIGN) drawSlideRange(g2, plan, dragging);
        if (dragging != null && dragging.role != null && plan.roadLine != null) drawRoadRange(g2, plan.roadLine, dragging.role.isBefore());
        for (ReverseParkingPlan.Curve curve : plan.curves) drawJoint(g2, curve, Handle.of(curve.role));
        if (plan.crossing != null && !plan.curves.isEmpty()) drawMeasure(g2, plan);
        drawPoint(g2, plan.garage, "toolbar_manoeuvre_point_garage", hovered == Handle.GARAGE || dragging == Handle.GARAGE, false);
        if (plan.crossing != null) {
            drawPoint(g2, plan.door, "toolbar_manoeuvre_point_door", hovered == Handle.DOOR || dragging == Handle.DOOR, true);
            drawPoint(g2, plan.align, "toolbar_manoeuvre_point_align", hovered == Handle.ALIGN || dragging == Handle.ALIGN, true);
            drawRoadMark(g2, plan.crossing);
        }
        drawPoint(g2, plan.turnaround, "toolbar_manoeuvre_point_turnaround", hovered == Handle.TURNAROUND || dragging == Handle.TURNAROUND, false);
        if (mergeCandidate != null) drawMerge(g2, mergeCandidate, mergeRefused);
        g2.dispose();
    }

    private static void drawRoad(Graphics2D g2, ReverseParkingPlan plan) {
        Color accent = UIManager.getColor("Component.accentColor");
        if (accent == null) accent = new Color(38, 117, 191);
        Path2D line = new Path2D.Double();
        for (int i = 0; i < plan.road.chain.size(); i++) {
            MapNode n = plan.road.chain.get(i);
            Point p = worldPosToScreenPos(n.x, n.z);
            if (i == 0) line.moveTo(p.x, p.y); else line.lineTo(p.x, p.y);
        }
        g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 90));
        g2.setStroke(new BasicStroke((float) Math.max(10, nodeSizeScaled * 2.2), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(line);
    }

    // the world chains of the preview, built once per plan: {LinkType, List<Point2D>}
    private static List<Object[]> chains(Cached c) {
        if (c.chains != null) return c.chains;
        PendingPathSet set = paths(c.plan, c.turnaroundEnd);
        PendingPathSet.Settings settings = settings();
        Map<PendingPath, boolean[]> dropped = set.droppedIntermediates(settings, AutoDriveEditor.GUI.MapPanel::getYValueFromHeightMap);
        List<Object[]> chains = new ArrayList<>();
        for (PendingPath path : set.getLinks()) {
            List<Point2D> chain = new ArrayList<>();
            chain.add(new Point2D.Double(path.getStart().getX(), path.getStart().getZ()));
            List<Point2D> points = path.intermediates(settings.spacing);
            boolean[] drop = dropped.get(path);
            for (int i = 0; i < points.size(); i++) if (drop == null || i >= drop.length || !drop[i]) chain.add(points.get(i));
            chain.add(new Point2D.Double(path.getEnd().getX(), path.getEnd().getZ()));
            chains.add(new Object[]{path.getFixedType(), chain});
        }
        c.chains = chains;
        return chains;
    }

    @SuppressWarnings("unchecked")
    private static void drawPaths(Graphics2D g2, Cached c) {
        ReverseParkingPlan plan = c.plan;
        int flag = ToolSettings.getManoeuvreNodeType().flag();
        Graphics2D g = (Graphics2D) g2.create();
        g.setComposite(AlphaComposite.SrcOver.derive(0.7f));
        for (Object[] chain : chains(c)) {
            List<Point2D> screen = new ArrayList<>();
            for (Point2D w : (List<Point2D>) chain[1]) screen.add(worldPosToScreenPos(w.getX(), w.getY()));
            LinkButton.drawPreviewChain(g, screen, (LinkType) chain[0], flag);
        }
        g.dispose();
    }

    // a road joint: a small ring, and "In" or "Out" on the side of the road away from its curve
    private static void drawJoint(Graphics2D g2, ReverseParkingPlan.Curve curve, Handle h) {
        ReverseParkingPlan.Joint j = curve.joint;
        Point p = worldPosToScreenPos(j.position.getX(), j.position.getY());
        if (j.end.isNew()) {
            int d = (int) Math.max(4, nodeSizeScaled);
            g2.setColor(MapNode.isSubprio(j.flag) ? EditorXML.colourNodeSubprio : EditorXML.colourNodeRegular);
            g2.fillOval(p.x - d / 2, p.y - d / 2, d, d);
        }
        boolean active = hovered == h || dragging == h;
        double r = Math.max(5, nodeSizeScaledHalf + 2);
        g2.setColor(active ? AutoDriveEditor.Classes.Curves.CurveHandleDisplay.pointFill(true, EditorXML.colourNodeControl, UIManager.getColor("Component.accentColor"))
                : new Color(255, 255, 255, 200));
        g2.setStroke(new BasicStroke(active ? 2.2f : 1.6f));
        g2.draw(new Ellipse2D.Double(p.x - r, p.y - r, 2 * r, 2 * r));
        // the label sits across the road from the curve: along the road's normal, away from the curve
        double off = r + 14, lx = p.x + off, ly = p.y;
        Point2D along = j.towardsCrossing;
        double nx = -along.getY(), nz = along.getX();
        // the curve's far end tells its side (its control point can lie on the road itself)
        Point2D far = curve.role.isEntry() ? curve.to : curve.from;
        double side = Math.signum((far.getX() - j.position.getX()) * nx + (far.getY() - j.position.getY()) * nz);
        Point q = worldPosToScreenPos(j.position.getX() - side * nx, j.position.getY() - side * nz);
        double qx = q.x - p.x, qy = q.y - p.y, ql = Math.hypot(qx, qy);
        if (ql > 1e-6) {
            lx = p.x + qx / ql * off;
            ly = p.y + qy / ql * off;
        }
        tag(g2, lx, ly, getLocaleString(curve.role.isEntry() ? "toolbar_manoeuvre_joint_in" : "toolbar_manoeuvre_joint_out"), Color.WHITE, true);
    }

    // P3b for a road joint: the stretch of road it slides on, in bold
    private static void drawRoadRange(Graphics2D g2, ReverseParkingPlan.RoadLine line, boolean before) {
        double lo = ReverseParkingPlanner.MIN_ROAD, hi = line.limit(before);
        if (hi <= lo) return;
        Path2D range = new Path2D.Double();
        int steps = 48;
        for (int i = 0; i <= steps; i++) {
            Point2D w = line.pointAt(lo + (hi - lo) * i / steps, before);
            Point p = worldPosToScreenPos(w.getX(), w.getY());
            if (i == 0) range.moveTo(p.x, p.y); else range.lineTo(p.x, p.y);
        }
        g2.setColor(new Color(255, 255, 255, 230));
        g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(range);
    }

    // P3b: the axis, and the range the dragged point slides on, in bold
    private static void drawSlideRange(Graphics2D g2, ReverseParkingPlan plan, Handle h) {
        dashed(g2, plan.garage, plan.turnaround, new Color(255, 255, 255, 150));
        double ux = plan.turnaround.getX() - plan.garage.getX(), uz = plan.turnaround.getY() - plan.garage.getY();
        double l = Math.hypot(ux, uz);
        if (l < 1e-9 || plan.crossing == null) return;
        ux /= l;
        uz /= l;
        double sX = (plan.crossing.getX() - plan.garage.getX()) * ux + (plan.crossing.getY() - plan.garage.getY()) * uz;
        double lo, hi;
        if (h == Handle.DOOR) {
            lo = ReverseParkingPlanner.DOOR_MARGIN;
            hi = sX - ReverseParkingPlanner.DOOR_MARGIN;
        } else {
            lo = sX + ReverseParkingPlanner.ALIGN_CLEARANCE;
            hi = l - ReverseParkingPlanner.ALIGN_BEFORE_TURNAROUND;
        }
        if (hi <= lo) return;
        Point a = worldPosToScreenPos(plan.garage.getX() + lo * ux, plan.garage.getY() + lo * uz);
        Point b = worldPosToScreenPos(plan.garage.getX() + hi * ux, plan.garage.getY() + hi * uz);
        g2.setColor(new Color(255, 255, 255, 230));
        g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(a.x, a.y, b.x, b.y);
    }

    // the Align - Turnaround distance, beside the axis, green / amber / red against the rig length
    private static void drawMeasure(Graphics2D g2, ReverseParkingPlan plan) {
        Point a = worldPosToScreenPos(plan.align.getX(), plan.align.getY());
        Point t = worldPosToScreenPos(plan.turnaround.getX(), plan.turnaround.getY());
        double dx = t.x - a.x, dy = t.y - a.y, len = Math.hypot(dx, dy);
        if (len < 4) return;
        // offset to the right of the axis, away from the Door and Align labels
        double nx = -dy / len, ny = dx / len, off = 30 + nodeSizeScaledHalf;
        double ax = a.x + nx * off, ay = a.y + ny * off, tx = t.x + nx * off, ty = t.y + ny * off;
        Color colour = measureColour(plan.measure());
        g2.setColor(colour);
        g2.setStroke(new BasicStroke(1.6f));
        g2.draw(new Line2D.Double(ax, ay, tx, ty));
        g2.draw(new Line2D.Double(ax - nx * 5, ay - ny * 5, ax + nx * 5, ay + ny * 5));
        g2.draw(new Line2D.Double(tx - nx * 5, ty - ny * 5, tx + nx * 5, ty + ny * 5));
        String text = String.format(java.util.Locale.ROOT, "%.1f m", plan.alignSpan());
        tag(g2, (ax + tx) / 2, (ay + ty) / 2, text, colour, true);
    }

    public static Color measureColour(ReverseParkingPlan.Measure m) {
        switch (m) {
            case LONG_ENOUGH: return MEASURE_OK;
            case SHORT: return MEASURE_SHORT;
            default: return MEASURE_BAD;
        }
    }

    // P1a: a ring and a text label; the sliding points (Door, Align) label on the other side, so
    // two close points never cover each other's label
    private static void drawPoint(Graphics2D g2, Point2D w, String labelKey, boolean active, boolean above) {
        Point p = worldPosToScreenPos(w.getX(), w.getY());
        double r = Math.max(6, nodeSizeScaledHalf + 3);
        Ellipse2D ring = new Ellipse2D.Double(p.x - r, p.y - r, 2 * r, 2 * r);
        g2.setColor(AutoDriveEditor.Classes.Curves.CurveHandleDisplay.HANDLE_OUTLINE);
        g2.setStroke(new BasicStroke(4.5f));
        g2.draw(ring);
        g2.setColor(active ? AutoDriveEditor.Classes.Curves.CurveHandleDisplay.pointFill(true, EditorXML.colourNodeControl, UIManager.getColor("Component.accentColor"))
                : Color.WHITE);
        g2.setStroke(new BasicStroke(2.2f));
        g2.draw(ring);
        tag(g2, p.x, above ? p.y - r - 12 : p.y + r + 12, getLocaleString(labelKey), Color.WHITE, true);
    }

    private static void drawRoadMark(Graphics2D g2, Point2D w) {
        Point p = worldPosToScreenPos(w.getX(), w.getY());
        double r = Math.max(6, nodeSizeScaledHalf + 2);
        Path2D d = new Path2D.Double();
        d.moveTo(p.x, p.y - r);
        d.lineTo(p.x + r, p.y);
        d.lineTo(p.x, p.y + r);
        d.lineTo(p.x - r, p.y);
        d.closePath();
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(2f));
        g2.draw(d);
        tag(g2, p.x + r + 4, p.y - r - 8, getLocaleString("toolbar_manoeuvre_point_road"), Color.WHITE, false);
    }

    // P4a: the node a drop merges into, ringed, with "Merge" (or why it cannot)
    private static void drawMerge(Graphics2D g2, MapNode node, boolean refused) {
        String text = getLocaleString(refused ? "toolbar_manoeuvre_merge_refused" : "toolbar_manoeuvre_merge");
        AutoDriveEditor.GUI.MergeFeedback.draw(g2, node, text, refused);
    }

    private static void tag(Graphics2D g2, double x, double y, String text, Color ink, boolean centred) {
        g2.setFont(g2.getFont().deriveFont(Font.BOLD, 11f));
        FontMetrics fm = g2.getFontMetrics();
        double w = fm.stringWidth(text) + 10;
        double left = centred ? x - w / 2 : x;
        g2.setColor(LABEL_BG);
        g2.fill(new RoundRectangle2D.Double(left, y - 9, w, 17, 6, 6));
        g2.setColor(ink);
        g2.drawString(text, (float) (left + 5), (float) y + 4);
    }

    private static void dashed(Graphics2D g2, Point2D a, Point2D b, Color colour) {
        Point p = worldPosToScreenPos(a.getX(), a.getY()), q = worldPosToScreenPos(b.getX(), b.getY());
        g2.setColor(colour);
        g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[]{7, 5}, 0));
        g2.drawLine(p.x, p.y, q.x, q.y);
    }
}
