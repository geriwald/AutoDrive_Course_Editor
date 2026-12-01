package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.Links.LinkEdit;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.LinkRetype;
import AutoDriveEditor.Classes.Links.PendingLink;
import AutoDriveEditor.Classes.Links.PendingLinkSet;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.GUI.ToolPanel.LinkOptionsPage;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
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
import static AutoDriveEditor.GUI.TextPanel.showInTextArea;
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
 * link is pending: nothing is written until Apply (Enter), which writes every pending link as one
 * undo step; Cancel (Esc) drops them. Right click drops the link being drawn and never the
 * pending ones.
 */
public class LinkButton extends ConnectionSelectBaseButton {

    private static LinkButton instance;
    private static final PendingLinkSet pending = new PendingLinkSet();
    private static final List<Runnable> pendingListeners = new CopyOnWriteArrayList<>();
    // the start of the link being drawn, null when none is
    private static LinkEnd drawStart;
    // where the end of the link being drawn would go now, for the preview
    private static LinkEnd pointerEnd;
    private static boolean keysInstalled;
    // the handle of a pending curve being dragged, and its link
    private static MapNode grabbedHandle;
    private static PendingLink grabbedLink;
    private static double grabOffsetX, grabOffsetZ;

    private final ScaleAnimIcon icon;

    public LinkButton(JPanel panel) {
        icon = createScaleAnimIcon(BUTTON_ADD_NORMAL_CONNECTION_ICON, false);
        button = createAnimToggleButton(icon, panel, null, null, false, false, this);
        instance = this;
        // the icon shows the type a link gets, whichever panel or key changed it
        ToolSettings.addListener(() -> SwingUtilities.invokeLater(this::showType));
        // the shape is shared by every pending link
        ToolSettings.addListener(LinkButton::followShape);
        followShape();
        // while links are pending, undo would change the network under them: Apply or Cancel first
        AutoDriveEditor.Managers.ChangeManager.setUndoBlocker(() -> pending.isEmpty() ? null
                : getLocaleString("toolbar_link_pending_hint").replace("{n}", String.valueOf(pending.size())));
        installKeys();
    }

    private static void followShape() {
        boolean curved = ToolSettings.getShape() == ToolSettings.Shape.CURVE;
        int before = curvedCount();
        pending.setCurves(curved, curveControlPointDefault);
        if (before != curvedCount()) pendingChanged();
    }

    private static int curvedCount() {
        int n = 0;
        for (PendingLink link : pending.getLinks()) if (link.isCurve()) n++;
        return n;
    }

    /** The number of handles of every pending curve, remembered for the next curves. */
    public static void setControlPoints(int count) {
        curveControlPointDefault = count;
        pending.setControlPoints(count);
        pendingChanged();
    }

    /** Reverses every pending link (Reverse direction of the Tool panel). */
    public static void reversePending() {
        pending.reverseAll();
        pendingChanged();
    }

    public static List<PendingLink> pendingLinks() { return pending.getLinks(); }

    private void showType() {
        String name;
        boolean curve = ToolSettings.getShape() == ToolSettings.Shape.CURVE;
        switch (ToolSettings.getLinkType()) {
            case TWO_WAY: name = curve ? BUTTON_ADD_DUAL_CURVE_ICON : BUTTON_ADD_DUAL_CONNECTION_ICON; break;
            case REVERSE:
            case REVERSE_PLUS_ONE_WAY: name = curve ? BUTTON_ADD_REVERSE_CURVE_ICON : BUTTON_ADD_REVERSE_CONNECTION_ICON; break;
            default: name = curve ? BUTTON_ADD_REGULAR_CURVE_ICON : BUTTON_ADD_NORMAL_CONNECTION_ICON;
        }
        com.formdev.flatlaf.extras.FlatSVGIcon svg = getSVGIcon(name);
        if (svg != null) icon.setIcon(svg);
        updateTooltip();
        button.repaint();
    }

    @Override
    public String getButtonID() { return "LinkButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Links"; }

    // an area selects links only while no link is being drawn, and not from a curve handle
    @Override
    public Boolean useMultiSelection() {
        return drawStart == null && grabbedHandle == null
                && handleAt(AutoDriveEditor.Listeners.MouseListener.currentMouseX, AutoDriveEditor.Listeners.MouseListener.currentMouseY) == null;
    }

    // the handle of a pending curve under the pointer, or null; its link is in grabbedLink's place
    private static Object[] handleAt(int x, int y) {
        List<PendingLink> links = pending.getLinks();
        for (int i = links.size() - 1; i >= 0; i--) {
            PendingLink link = links.get(i);
            if (!link.isCurve()) continue;
            MapNode node = link.getCurve().getControlPointAtScreenPosition(x, y);
            if (node != null) return new Object[]{link, node};
        }
        return null;
    }

    @Override
    public void onButtonCreation() {
        shapeKey(NEW_LINEAR_LINE_SHORTCUT, ToolSettings.Shape.STRAIGHT);
        shapeKey(BEZIER_CURVE_SHORTCUT, ToolSettings.Shape.CURVE);
    }

    // L (straight) and B (curve) turn the tool on in their shape; the key of the current shape cycles the link types
    private void shapeKey(AutoDriveEditor.Managers.ShortcutManager.ShortcutID id, ToolSettings.Shape shape) {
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
                showInTextArea(getInfoText(), true, false);
            }
        };
        registerShortcut(this, key, action, getMapPanel());
    }

    // Enter applies and Esc cancels, while this tool is on and the key is not typed in a text field
    private static void installKeys() {
        if (keysInstalled) return;
        keysInstalled = true;
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getID() != KeyEvent.KEY_PRESSED || instance == null || buttonManager == null) return false;
            if (buttonManager.getCurrentButton() != instance) return false;
            if (e.getComponent() instanceof javax.swing.text.JTextComponent) return false;
            if (editor == null || e.getComponent() == null || SwingUtilities.getWindowAncestor(e.getComponent()) != editor) return false;
            if (e.getKeyCode() == KeyEvent.VK_ENTER && !pending.isEmpty()) {
                applyPending();
                return true;
            }
            return e.getKeyCode() == KeyEvent.VK_ESCAPE && escape();
        });
    }

    //
    // state, for the other parts of the editor and the tests
    //

    public static boolean isDrawing() { return drawStart != null; }

    public static int pendingCount() { return pending.size(); }

    public static boolean hasPendingLinks() { return !pending.isEmpty(); }

    /** A link being drawn or links pending: a right click has something to keep the tool for. */
    public static boolean hasWorkInProgress() { return isDrawing() || hasPendingLinks(); }

    public static void addPendingListener(Runnable listener) { pendingListeners.add(listener); }

    public static void removePendingListener(Runnable listener) { pendingListeners.remove(listener); }

    private static void pendingChanged() {
        for (Runnable r : pendingListeners) r.run();
        if (editorSplitPane != null) getMapPanel().repaint();
    }

    /** Writes every pending link, with the Tool panel's settings, as one undo step. */
    public static void applyPending() {
        if (pending.isEmpty()) return;
        PendingLinkSet.Settings settings = new PendingLinkSet.Settings(ToolSettings.getLinkType(),
                ToolSettings.getNodeType().flag(), ToolSettings.getSpacing());
        LinkEdit edit = pending.apply(settings, AutoDriveEditor.GUI.MapPanel::getYValueFromHeightMap);
        changeManager.addChangeable(edit);
        for (MapNode n : edit.getCreatedNodes()) checkAreaForNodeOverlap(n);
        setStale(true);
        showInTextArea(getLocaleString("toolbar_link_applied_infotext"), true, false);
        pendingChanged();
    }

    /** Drops the link being drawn and every pending link; nothing is written. */
    public static void cancelPending() {
        drawStart = null;
        pointerEnd = null;
        pending.cancel();
        pendingChanged();
    }

    /**
     * Esc: drops the link being drawn, else cancels the pending links.
     * @return true when it had something to do
     */
    public static boolean escape() {
        if (drawStart != null) {
            dropDrawing();
            return true;
        }
        if (!pending.isEmpty()) {
            cancelPending();
            showInTextArea(getLocaleString("toolbar_link_cancelled_infotext"), true, false);
            return true;
        }
        return false;
    }

    private static void dropDrawing() {
        drawStart = null;
        pointerEnd = null;
        showInTextArea(getLocaleString("toolbar_link_dropped_infotext"), true, false);
        pendingChanged();
    }

    //
    // mouse
    //

    @Override
    public void onButtonSelect() {
        showInTextArea(getInfoText(), true, false);
    }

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
        if (grabbedHandle != null) {
            Point2D world = screenPosToWorldPos(e.getX(), e.getY());
            grabbedLink.getCurve().dragControlPoint(grabbedHandle, world.getX() + grabOffsetX - grabbedHandle.x,
                    world.getY() + grabOffsetZ - grabbedHandle.z, e.getX(), e.getY());
            if (editorSplitPane != null) getMapPanel().repaint();
            return;
        }
        if (drawStart == null) super.mouseDragged(e);
    }

    @Override
    public void mousePressed(MouseEvent e) {
        if (e.getButton() == MouseEvent.BUTTON3) rightClick();
        if (e.getButton() == MouseEvent.BUTTON1 && drawStart == null) {
            Object[] hit = handleAt(e.getX(), e.getY());
            if (hit != null) {
                grabbedLink = (PendingLink) hit[0];
                grabbedHandle = (MapNode) hit[1];
                Point2D world = screenPosToWorldPos(e.getX(), e.getY());
                grabOffsetX = grabbedHandle.x - world.getX();
                grabOffsetZ = grabbedHandle.z - world.getY();
            }
        }
    }

    private void rightClick() {
        if (drawStart != null) {
            dropDrawing();
        } else if (!pending.isEmpty()) {
            showInTextArea(getLocaleString("toolbar_link_pending_hint").replace("{n}", String.valueOf(pending.size())), true, false);
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (e.getButton() != MouseEvent.BUTTON1 || buttonManager.getCurrentButton() != this) return;
        if (grabbedHandle != null) {
            // a handle was pressed: a drag moved it, a click does nothing else
            grabbedHandle = null;
            grabbedLink = null;
            pendingChanged();
            return;
        }
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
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
                    List<Connection> one = new ArrayList<>();
                    one.add(new Connection(hit.start, hit.end, AutoDriveEditor.RoadNetwork.RoadMap.getConnection(hit.start, hit.end)));
                    retype(one, world.getX(), world.getY());
                    return;
                }
                // a click on the empty map starts the link from a new node, created with the link
                start = freeEndAt(e);
            }
            drawStart = start;
            pointerEnd = null;
            showInTextArea(getLocaleString("toolbar_link_pick_end_infotext"), true, false);
            pendingChanged();
        } else {
            LinkEnd end = endAt(e);
            if (end.sameAs(drawStart)) {
                dropDrawing();
                return;
            }
            pending.add(new PendingLink(drawStart, end));
            drawStart = bContinuousConnections ? end : null;
            pointerEnd = null;
            showInTextArea(getLocaleString("toolbar_link_pending_infotext").replace("{n}", String.valueOf(pending.size())), true, false);
            pendingChanged();
        }
    }

    // a node, or the new end of a pending link, under the pointer
    private static LinkEnd existingEndAt(MouseEvent e) {
        MapNode node = AddNodeBaseButton.nodeNear(e.getX(), e.getY());
        if (node != null && node.isMapNode() && node.isSelectable()) return LinkEnd.at(node);
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        double reach = (nodeSizeScaledHalf + AddNodeBaseButton.NODE_HIT_MARGIN_PIXELS) * mapScale / zoomLevel;
        return pending.newEndNear(world.getX(), world.getY(), reach);
    }

    // a new node at the pointer, placed with grid and node snapping
    private static LinkEnd freeEndAt(MouseEvent e) {
        AddNodeBaseButton.Placement p = AddNodeBaseButton.placeNewNode(e.getX(), e.getY(), e.isAltDown(), e.isShiftDown());
        return LinkEnd.newAt(p.world.getX(), p.world.getY());
    }

    // where a click ends the link: a node, a pending new end, a new node on a link, or a new node at the pointer
    private static LinkEnd endAt(MouseEvent e) {
        LinkEnd existing = existingEndAt(e);
        if (existing != null) return existing;
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        ConnectionSplitter.Hit hit = AddNodeBaseButton.connectionHitAt(world.getX(), world.getY());
        if (hit != null) return LinkEnd.onLink(hit);
        return freeEndAt(e);
    }

    /** Gives every link of the list the Tool panel's type, as one undo step; see {@link LinkRetype}. */
    public void retype(List<Connection> links, double clickX, double clickZ) {
        LinkType type = ToolSettings.getLinkType();
        LinkEdit.Builder edit = new LinkEdit.Builder();
        Set<String> done = new HashSet<>();
        for (Connection c : links) {
            MapNode s = c.getStartNode(), t = c.getEndNode();
            String key = Math.min(s.id, t.id) + ":" + Math.max(s.id, t.id);
            if (!done.add(key) || !s.isSelectable() || !t.isSelectable()) continue;
            edit.touch(s).touch(t);
            LinkRetype.apply(s, t, type, clickX, clickZ);
        }
        LinkEdit result = edit.finish();
        if (result.isEmpty()) {
            showInTextArea(getLocaleString("toolbar_link_same_type_infotext"), true, false);
            return;
        }
        changeManager.addChangeable(result);
        setStale(true);
        if (editorSplitPane != null) getMapPanel().repaint();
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
        for (PendingLink link : pending.getLinks()) drawLink(g2, link, spacing);
        if (drawStart != null) {
            LinkEnd end = pointerEnd;
            if (end == null) {
                Point2D world = screenPosToWorldPos(AutoDriveEditor.Listeners.MouseListener.currentMouseX, AutoDriveEditor.Listeners.MouseListener.currentMouseY);
                end = LinkEnd.newAt(world.getX(), world.getY());
            }
            if (!end.sameAs(drawStart)) drawLink(g2, new PendingLink(drawStart, end), spacing);
            else drawNewNode(g2, drawStart);
        }
        g2.dispose();
    }

    private static void drawLink(Graphics2D g2, PendingLink link, double spacing) {
        LinkType type = ToolSettings.getLinkType();
        int flag = ToolSettings.getNodeType().flag();
        List<Point2D> chain = new ArrayList<>();
        chain.add(worldPosToScreenPos(link.getStart().getX(), link.getStart().getZ()));
        for (Point2D p : link.intermediates(spacing)) chain.add(worldPosToScreenPos(p.getX(), p.getY()));
        chain.add(worldPosToScreenPos(link.getEnd().getX(), link.getEnd().getZ()));
        Color forward = forwardColour(type, flag);
        for (int i = 0; i + 1 < chain.size(); i++) {
            drawArrowBetween(g2, chain.get(i), chain.get(i + 1), type == LinkType.TWO_WAY, forward);
            if (type == LinkType.REVERSE_PLUS_ONE_WAY) drawArrowBetween(g2, chain.get(i + 1), chain.get(i), false, Connection.ConnectionType.REVERSE.getColor(flag));
        }
        for (int i = 1; i + 1 < chain.size(); i++) drawDot(g2, chain.get(i), flag);
        if (link.getStart().isNew()) drawNewNode(g2, link.getStart());
        if (link.getEnd().isNew()) drawNewNode(g2, link.getEnd());
        if (link.isCurve()) {
            Graphics2D aids = (Graphics2D) g2.create();
            aids.setComposite(AlphaComposite.SrcOver);
            link.getCurve().drawEditAids(aids);
            aids.dispose();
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
    public String buildToolTip() {
        String tooltip = getLocaleString("toolbar_link_tooltip").replace("{type}", typeName());
        Shortcut s = ShortcutManager.getUserShortcutByID(NEW_LINEAR_LINE_SHORTCUT);
        return s != null ? tooltip + "\n\n( Shortcut: " + s.getShortcutString() + " )" : tooltip;
    }
}
