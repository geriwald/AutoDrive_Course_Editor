package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.Classes.Curves.PreviewTurnBadges;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.Links.DeformEdit;
import AutoDriveEditor.Classes.Links.DeformSession;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Checks.CheckBadges;
import AutoDriveEditor.GUI.Checks.CurveTurns;
import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.GUI.TextPanel;
import AutoDriveEditor.Listeners.MouseGestures;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.*;
import AutoDriveEditor.XMLConfig.ToolSettings;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.*;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.BUTTON_DEFORM_PATH_ICON;
import static AutoDriveEditor.Managers.IconManager.createAnimToggleButton;
import static AutoDriveEditor.Managers.IconManager.createScaleAnimIcon;
import static AutoDriveEditor.Managers.ScanManager.checkAreaForNodeOverlap;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.DEFORM_PATH_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;

/**
 * The Deform tool (spec 2026-12-01-path-deform-tool): a left drag on a node bends its path like
 * proportional editing. The nodes of the same path follow with a falloff along the path, up to the
 * junctions, path ends and destinations, which stay. The wheel changes the radius during the drag;
 * Esc or a right press cancels it. On release the deformed span is resampled (setting
 * DeformResample) as one undo step, and nothing is selected. A right drag keeps moving one node,
 * as in every tool.
 */
public final class DeformPathButton extends BaseButton {

    public static final String STATE_IDLE = "idle", STATE_DRAGGING = "dragging";

    private static DeformSession session;
    // the press, until the pointer passes the drag threshold
    private static Point pressPoint;
    private static boolean dragging;
    private static ResamplePlan preview;
    private static final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    // the live resample is rebuilt at most once per event burst
    private static final javax.swing.Timer replan = new javax.swing.Timer(15, e -> rebuildPreviewNow());
    private static boolean installed;

    // the hovered node's influence, before a press
    private MapNode hovered;
    private PathDeform hoverDeform;

    static {
        replan.setRepeats(false);
    }

    public DeformPathButton(JPanel panel) {
        ScaleAnimIcon icon = createScaleAnimIcon(BUTTON_DEFORM_PATH_ICON, false);
        button = createAnimToggleButton(icon, panel, null, null, false, false, this);
        install();
        Shortcut shortcut = getUserShortcutByID(DEFORM_PATH_SHORTCUT);
        if (shortcut != null) {
            // no default key: the Keybinds tab can bind one later
            registerShortcut(this, shortcut, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (shortcut.getKeyCode() == 0) return;
                    if (button.isEnabled() && !button.isSelected()) buttonManager.makeCurrent(buttonNode);
                    else buttonManager.deSelectAll();
                }
            }, getMapPanel());
        }
    }

    private static void install() {
        if (installed) return;
        installed = true;
        ChangeManager.addUndoBlocker(() -> isDragging() ? getLocaleString("toolbar_deform_hint") : null);
    }

    @Override
    public String getButtonID() { return "DeformPathButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Links"; }

    @Override
    public String getInfoText() { return getLocaleString("help_tool_DeformPathButton_what"); }

    @Override
    public Boolean showHoverNodeSelect() { return true; }

    @Override
    public JComponent createToolOptions() { return new AutoDriveEditor.GUI.ToolPanel.DeformOptionsPage(); }

    @Override
    protected ShortcutManager.ShortcutID toolTipShortcut() { return DEFORM_PATH_SHORTCUT; }

    @Override
    public String stateText() {
        if (session == null) return "";
        return getLocaleString("toolbar_deform_dragging").replace("{n}", String.valueOf(session.moved().size()));
    }

    @Override
    public ToolControls controls() {
        String move = ToolControls.moveRow().meaningKey;
        return ToolControls.builder()
                .row(new GestureRow(GestureRow.Mouse.LEFT_DRAG, "controls_deform_drag"))
                .row(new GestureRow(GestureRow.Mouse.WHEEL, "help_mouse_wheel_zoom"))
                .row(new GestureRow(GestureRow.Mouse.WHEEL, "controls_deform_wheel"))
                .row(new GestureRow(GestureRow.Mouse.RIGHT_CLICK, "controls_deform_right_click"))
                .row(GestureRow.keys("controls_deform_esc", "Esc"))
                .row(ToolControls.moveRow())
                .row(new GestureRow(GestureRow.Mouse.RIGHT_CLICK, ToolControls.BACK_RIGHT_CLICK))
                .row(GestureRow.keys(ToolControls.BACK_ESC, "Esc"))
                .state(STATE_IDLE, "controls_deform_drag", "help_mouse_wheel_zoom", move, ToolControls.BACK_RIGHT_CLICK, ToolControls.BACK_ESC)
                .state(STATE_DRAGGING, "controls_deform_wheel", "controls_deform_right_click", "controls_deform_esc")
                .stateFrom(() -> isDragging() ? STATE_DRAGGING : STATE_IDLE)
                .build();
    }

    //
    // the drag
    //

    /** True from the press on a node to the release or the cancel. */
    public static boolean isDragging() { return session != null; }

    /** The drag under way, or null. */
    public static DeformSession session() { return session; }

    /** The live resample of the drag, or null (Resample on release off, or no drag). */
    public static ResamplePlan preview() { return preview; }

    public static void addListener(Runnable l) { listeners.add(l); }

    public static void removeListener(Runnable l) { listeners.remove(l); }

    private static void changed() {
        for (Runnable l : listeners) l.run();
        if (editorSplitPane != null) getMapPanel().repaint();
    }

    /**
     * Cancels the drag under way: every node goes back to its press position, nothing enters the
     * undo history. Esc, a right press, a tool switch and a save come here.
     *
     * @return true when there was a drag
     */
    public static boolean cancelDrag() {
        if (session == null) return false;
        session.cancel();
        endDrag();
        TextPanel.showToolState(getLocaleString("toolbar_deform_cancelled"));
        changed();
        return true;
    }

    private static void endDrag() {
        session = null;
        pressPoint = null;
        dragging = false;
        replan.stop();
        preview = null;
        ResamplePreview.maskExternal(null);
    }

    /** Starts a drag on a node at a world position. */
    public static void startDrag(MapNode node, double worldX, double worldZ) {
        if (session != null || RoadMap.networkNodesList == null) return;
        session = new DeformSession(RoadMap.networkNodesList, node, worldX, worldZ, ResamplePreview.terrain(),
                ToolSettings.getDeformRadius(), ToolSettings.getDeformFalloff());
        dragging = false;
        TextPanel.showToolState(stateTextOf(session));
        changed();
    }

    /** The pointer moved to a world position during the drag. */
    public static void dragTo(double worldX, double worldZ) {
        if (session == null) return;
        dragging = true;
        session.dragTo(worldX, worldZ);
        previewLater();
        changed();
    }

    /** Wheel notches during the drag: the radius, kept as the setting. */
    public static void wheel(int notches) {
        if (session == null || notches == 0) return;
        session.wheel(notches);
        ToolSettings.setDeformRadius(session.radius());
        previewLater();
        TextPanel.showToolState(stateTextOf(session));
        changed();
    }

    /** A setting changed during the drag (the page's falloff or radius). */
    private static void followSettings() {
        if (session == null) return;
        if (session.falloff() != ToolSettings.getDeformFalloff()) session.setFalloff(ToolSettings.getDeformFalloff());
        if (Math.abs(session.radius() - ToolSettings.getDeformRadius()) > 1e-9) session.setRadius(ToolSettings.getDeformRadius());
        previewLater();
    }

    /**
     * Ends the drag: one undo step (none when the node is back where it was), the deformed span
     * resampled when the setting is on, nothing selected.
     */
    public static DeformEdit releaseDrag() {
        if (session == null) return null;
        DeformSession s = session;
        endDrag();
        DeformEdit edit = s.release(ToolSettings.isDeformResample(), ToolSettings.getSpacing(), ToolSettings.getMaxTurnDegrees());
        if (edit == null) {
            TextPanel.showToolState("");
            changed();
            return null;
        }
        changeManager.addChangeable(edit);
        MultiSelectManager.clearMultiSelection();
        if (edit.getResample() != null) {
            for (MapNode n : edit.getResample().getCreatedNodes()) checkAreaForNodeOverlap(n);
            TextPanel.showToolState(getLocaleString("toolbar_deform_applied")
                    .replace("{old}", String.valueOf(edit.getResample().getRemovedNodes().size()))
                    .replace("{new}", String.valueOf(edit.getResample().getCreatedNodes().size())));
        } else {
            for (MapNode n : edit.getMovedNodes()) if (RoadMap.networkNodesList.contains(n)) checkAreaForNodeOverlap(n);
            TextPanel.showToolState(getLocaleString("toolbar_deform_moved").replace("{n}", String.valueOf(edit.getMovedNodes().size())));
        }
        changed();
        return edit;
    }

    private static String stateTextOf(DeformSession s) {
        return getLocaleString("toolbar_deform_dragging").replace("{n}", String.valueOf(s.moved().size()));
    }

    private static void previewLater() {
        if (!ToolSettings.isDeformResample()) {
            preview = null;
            ResamplePreview.maskExternal(null);
            return;
        }
        if (editorSplitPane == null || GraphicsEnvironment.isHeadless()) rebuildPreviewNow();
        else if (!replan.isRunning()) replan.restart();
    }

    /** Rebuilds the live resample now (the timer does it after a burst of events). */
    public static void rebuildPreviewNow() {
        replan.stop();
        if (session == null || !ToolSettings.isDeformResample() || !session.hasMoved()) {
            preview = null;
        } else {
            preview = session.plan(ToolSettings.getSpacing(), ToolSettings.getMaxTurnDegrees());
        }
        ResamplePreview.maskExternal(preview);
        changed();
    }

    /** The slowest corner of what the release will give: the resampled span, or the moved nodes. */
    public static NodeSpeed slowest() {
        if (session == null) return null;
        double worst = -1;
        for (List<Point2D> chain : previewChains()) {
            double[] turns = ResamplePreview.turns(chain);
            int i = CurveTurns.slowestIndex(turns);
            if (i >= 0 && turns[i] > worst) worst = turns[i];
        }
        return worst < 0 ? null : new NodeSpeed(worst);
    }

    // the chains whose turns AutoDrive will drive: the planned spans, or the moved nodes in path order
    private static List<List<Point2D>> previewChains() {
        List<List<Point2D>> chains = new ArrayList<>();
        if (session == null) return chains;
        if (preview != null) {
            for (ResamplePlan.Span s : preview.spans) chains.add(s.chain());
            return chains;
        }
        Map<MapNode, Double> w = session.weights();
        List<List<Point2D>> rays = new ArrayList<>();
        for (PathDeform.Ray ray : PathDeform.of(new PathWalk(RoadMap.networkNodesList), session.grabbed()).rays()) {
            List<Point2D> pts = new ArrayList<>();
            for (MapNode n : ray.nodes) {
                pts.add(new Point2D.Double(n.x, n.z));
                if (!w.containsKey(n)) break;
            }
            rays.add(pts);
        }
        Point2D g = new Point2D.Double(session.grabbed().x, session.grabbed().z);
        if (rays.size() == 2) {
            List<Point2D> chain = new ArrayList<>(rays.get(0));
            Collections.reverse(chain);
            chain.add(g);
            chain.addAll(rays.get(1));
            chains.add(chain);
        } else {
            for (List<Point2D> r : rays) {
                List<Point2D> chain = new ArrayList<>();
                chain.add(g);
                chain.addAll(r);
                chains.add(chain);
            }
        }
        return chains;
    }

    //
    // mouse
    //

    @Override
    public void mousePressed(MouseEvent e) {
        if (e.getButton() != MouseEvent.BUTTON1 || session != null) return;
        MapNode node = getNodeAtScreenPosition(e.getX(), e.getY());
        if (node == null || !node.isMapNode() || !node.isSelectable()) return;
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        pressPoint = e.getPoint();
        startDrag(node, world.getX(), world.getY());
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (session == null || pressPoint == null) return;
        if (!dragging && !MouseGestures.isPastDragThreshold(pressPoint.x, pressPoint.y, e.getX(), e.getY())) return;
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        dragTo(world.getX(), world.getY());
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (e.getButton() != MouseEvent.BUTTON1 || session == null) return;
        releaseDrag();
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        if (session == null) return;
        wheel(Integer.signum(e.getWheelRotation()));
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        if (session != null) return;
        MapNode node = getNodeAtScreenPosition(e.getX(), e.getY());
        if (node != null && (!node.isMapNode() || !node.isSelectable())) node = null;
        if (node == hovered) return;
        hovered = node;
        hoverDeform = node == null || RoadMap.networkNodesList == null ? null : PathDeform.of(new PathWalk(RoadMap.networkNodesList), node);
        getMapPanel().repaint();
    }

    @Override
    public void onButtonSelect() {
        ToolSettings.addListener(SETTINGS);
    }

    @Override
    public void onButtonDeselect() {
        cancelDrag();
        hovered = null;
        hoverDeform = null;
        ToolSettings.removeListener(SETTINGS);
    }

    private static final Runnable SETTINGS = DeformPathButton::followSettings;

    //
    // drawing
    //

    private static Color accent() {
        Color accent = UIManager.getColor("Component.accentColor");
        return accent != null ? accent : new Color(0x3574f0);
    }

    @Override
    public void drawToScreen(Graphics g) {
        if (!button.isSelected()) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if (session != null) {
            ResamplePreview.drawPlan(g2, preview);
            double[] at = session.grabbedPress();
            // with the resample preview shown, its ticks are the result: the rings would hide them
            drawInfluence(g2, session.grabbed(), preview == null ? session.weights() : Collections.emptyMap(), at[0], at[1], session.radius(), preview == null);
            if (preview == null) drawBadges(g2);
            drawRadiusLabel(g2, session.radius());
        } else if (hoverDeform != null) {
            double r = ToolSettings.getDeformRadius();
            drawInfluence(g2, hovered, hoverDeform.weights(r, ToolSettings.getDeformFalloff()), hovered.x, hovered.z, r, true);
        }
        g2.dispose();
    }

    // the span's links in the accent colour, a ring per moved node (opacity = weight), the dashed radius circle
    private static void drawInfluence(Graphics2D g2, MapNode grabbed, Map<MapNode, Double> weights, double cx, double cz, double radius, boolean links) {
        Color accent = accent();
        if (links) {
            g2.setStroke(new BasicStroke(Math.max(2f, (float) nodeSizeScaled / 3f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 150));
            for (MapNode n : weights.keySet()) {
                for (MapNode o : n.outgoing) {
                    if (!weights.containsKey(o) && o != grabbed && !isNeighbourEnd(o, weights)) continue;
                    Point2D a = worldPosToScreenPos(n.x, n.z), b = worldPosToScreenPos(o.x, o.z);
                    g2.draw(new Line2D.Double(a, b));
                }
            }
        }
        double ring = Math.max(6, nodeSizeScaledHalf + 3);
        g2.setStroke(new BasicStroke(2.2f));
        for (Map.Entry<MapNode, Double> e : weights.entrySet()) {
            MapNode n = e.getKey();
            Point2D p = worldPosToScreenPos(n.x, n.z);
            int alpha = (int) Math.round(60 + 195 * e.getValue());
            g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), alpha));
            g2.draw(new Ellipse2D.Double(p.getX() - ring, p.getY() - ring, 2 * ring, 2 * ring));
        }
        Point2D c = worldPosToScreenPos(cx, cz), edge = worldPosToScreenPos(cx + radius, cz);
        double rr = c.distance(edge);
        g2.setColor(new Color(255, 255, 255, 150));
        g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[]{6f, 5f}, 0f));
        g2.draw(new Ellipse2D.Double(c.getX() - rr, c.getY() - rr, 2 * rr, 2 * rr));
        g2.setColor(new Color(0, 0, 0, 110));
        g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[]{6f, 5f}, 5.5f));
        g2.draw(new Ellipse2D.Double(c.getX() - rr, c.getY() - rr, 2 * rr, 2 * rr));
    }

    // a fixed end of the span: a node outside the weights linked to a moved one
    private static boolean isNeighbourEnd(MapNode o, Map<MapNode, Double> weights) {
        for (MapNode m : o.incoming) if (weights.containsKey(m)) return true;
        for (MapNode m : o.outgoing) if (weights.containsKey(m)) return true;
        return false;
    }

    private static void drawBadges(Graphics2D g2) {
        for (List<Point2D> chain : previewChains()) {
            double[] turns = ResamplePreview.turns(chain);
            for (int i = 0; i < turns.length; i++) {
                CheckBadges.Badge badge = PreviewTurnBadges.badgeFor(turns[i]);
                if (badge == null) continue;
                Point2D at = worldPosToScreenPos(chain.get(i + 1).getX(), chain.get(i + 1).getY());
                CheckBadges.draw(g2, (int) at.getX(), (int) at.getY(), nodeSizeScaledHalf, badge.glyph, badge.severity, badge.count, false);
            }
        }
    }

    private static final Font LABEL_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 12);

    // "R 25 m" beside the pointer, a dark pill as the resample labels
    private static void drawRadiusLabel(Graphics2D g2, double radius) {
        String text = radiusLabel(radius);
        g2.setFont(LABEL_FONT);
        FontMetrics fm = g2.getFontMetrics();
        int x = AutoDriveEditor.Listeners.MouseListener.currentMouseX + 16, y = AutoDriveEditor.Listeners.MouseListener.currentMouseY + 14;
        int w = fm.stringWidth(text) + 14, h = 20;
        g2.setColor(new Color(30, 31, 34, 230));
        g2.fillRoundRect(x, y, w, h, 10, 10);
        g2.setColor(Color.WHITE);
        g2.drawString(text, x + 7, y + (h - fm.getHeight()) / 2 + fm.getAscent());
    }

    /** "R 25 m". */
    public static String radiusLabel(double radius) {
        return getLocaleString("toolbar_deform_radius_label").replace("{r}", String.valueOf(Math.round(radius)));
    }
}
