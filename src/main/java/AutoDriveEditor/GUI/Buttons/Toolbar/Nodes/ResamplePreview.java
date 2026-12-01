package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.Classes.Links.NetworkEdit;
import AutoDriveEditor.GUI.Checks.CheckBadges;
import AutoDriveEditor.GUI.Checks.CurveTurns;
import AutoDriveEditor.GUI.Checks.NetworkChecks;
import AutoDriveEditor.GUI.MapImage;
import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.GUI.TextPanel;
import AutoDriveEditor.Classes.Curves.PreviewTurnBadges;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.PathResampler;
import AutoDriveEditor.RoadNetwork.ResamplePlan;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.ToolSettings;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.GUI.MapPanel.nodeSizeScaledHalf;
import static AutoDriveEditor.GUI.MapPanel.worldPosToScreenPos;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.ScanManager.checkAreaForNodeOverlap;

/**
 * Resample (Select tool, spec 2026-12-01-resample-path): the preview of the selected paths with
 * their new nodes, and its Apply and Cancel. Nothing changes in the network before Apply; Apply is
 * one undo step and clears the selection. While the preview is shown, a change of the selection or
 * of the Max node spacing rebuilds it, a right click keeps it (with a hint), Esc cancels it, Enter
 * applies it, and leaving the Select tool or saving applies it.
 */
public final class ResamplePreview {

    private static boolean active;
    private static ResamplePlan plan;
    private static boolean installed;
    private static final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    // the selection changes once per node during an area drag: the rebuild waits for the end of it
    private static final Timer rebuild = new Timer(150, e -> rebuildNow());

    static {
        rebuild.setRepeats(false);
    }

    private ResamplePreview() {}

    /** Hooks the preview to the selection, the spacing setting and the undo history; once. */
    public static void install() {
        if (installed) return;
        installed = true;
        MultiSelectManager.onSelectionChanged(() -> { if (active) rebuild.restart(); });
        ToolSettings.addListener(() -> { if (active) rebuild.restart(); });
        ChangeManager.addUndoBlocker(() -> active ? hint() : null);
    }

    /** The plan for a selection with the current settings; the network is not changed. */
    public static ResamplePlan planFor(Collection<MapNode> selection) {
        return PathResampler.plan(RoadMap.networkNodesList, selection, ToolSettings.getSpacing(), terrain(), ToolSettings.getMaxTurnDegrees());
    }

    private static PathResampler.Terrain terrain() {
        if (MapImage.heightMapImage == null || !NetworkChecks.isScalePlausible(MapImage.heightMapScale)) return null;
        return (x, z) -> {
            double y = MapPanel.getYValueFromHeightMap(x, z);
            return y < 0 ? Double.NaN : y;
        };
    }

    public static boolean isActive() { return active; }

    /** The plan shown, or null without a preview. */
    public static ResamplePlan plan() { return active ? plan : null; }

    /** Opens the preview for the current selection. */
    public static void start() {
        if (RoadMap.networkNodesList == null) return;
        active = true;
        rebuildNow();
        TextPanel.showToolState(hint());
    }

    /** Rebuilds the preview for the current selection now, without waiting for the end of an area drag. */
    public static void rebuildNow() {
        rebuild.stop();
        if (!active) return;
        plan = planFor(new ArrayList<>(MultiSelectManager.multiSelectList));
        changed();
    }

    /**
     * Writes the preview as one undo step and clears the selection.
     * @return true when there was a preview
     */
    public static boolean apply() {
        if (!active) return false;
        rebuildNow();
        ResamplePlan p = plan;
        active = false;
        plan = null;
        if (!p.isEmpty()) {
            NetworkEdit edit = NetworkEdit.resample(RoadMap.networkNodesList, p);
            changeManager.addChangeable(edit);
            for (MapNode n : edit.getCreatedNodes()) checkAreaForNodeOverlap(n);
            MultiSelectManager.clearMultiSelection();
            TextPanel.showToolState(appliedText(p));
        } else {
            TextPanel.showToolState("");
        }
        changed();
        return true;
    }

    /** The Apply key: applies the preview while the Select tool shows one. */
    public static boolean applyKey() {
        if (!active) return false;
        apply();
        return true;
    }

    /**
     * Drops the preview; nothing is written.
     * @return true when there was a preview
     */
    public static boolean cancel() {
        if (!active) return false;
        rebuild.stop();
        active = false;
        plan = null;
        TextPanel.showToolState(getLocaleString("toolbar_resample_cancelled"));
        changed();
        return true;
    }

    /** A right click with the preview shown: nothing is lost; the text panel says how to leave. */
    public static boolean rightClick() {
        if (!active) return false;
        TextPanel.showInTextArea(hint(), true, false);
        return true;
    }

    public static String hint() { return getLocaleString("toolbar_resample_hint"); }

    public static void addListener(Runnable listener) { listeners.add(listener); }

    public static void removeListener(Runnable listener) { listeners.remove(listener); }

    private static void changed() {
        mask(active ? plan : null);
        for (Runnable r : listeners) r.run();
        if (editorSplitPane != null) getMapPanel().repaint();
    }

    //
    // texts
    //

    /** "Resample (1 path)" or "Resample (N paths)". */
    public static String buttonText(int paths) {
        return paths == 1 ? getLocaleString("toolpanel_resample_one")
                : getLocaleString("toolpanel_resample_many").replace("{n}", String.valueOf(paths));
    }

    /** "3 paths: 412 → 186 nodes". */
    public static String summary(ResamplePlan p) {
        return getLocaleString(p.paths == 1 ? "toolpanel_resample_pending_one" : "toolpanel_resample_pending_many")
                .replace("{n}", String.valueOf(p.paths))
                .replace("{old}", String.valueOf(p.removedCount()))
                .replace("{new}", String.valueOf(p.createdCount()));
    }

    static String appliedText(ResamplePlan p) {
        String text = getLocaleString(p.paths == 1 ? "toolbar_resample_applied_one" : "toolbar_resample_applied_many")
                .replace("{n}", String.valueOf(p.paths))
                .replace("{old}", String.valueOf(p.removedCount()))
                .replace("{new}", String.valueOf(p.createdCount()));
        if (p.skipped > 0) {
            text += getLocaleString(p.skipped == 1 ? "toolbar_resample_skipped_one" : "toolbar_resample_skipped_many")
                    .replace("{n}", String.valueOf(p.skipped));
        }
        return text;
    }

    /** The slowest corner AutoDrive will drive on the new nodes, as the Link tool's line says it. */
    public static String slowestText(ResamplePlan p) {
        double speed = Double.MAX_VALUE, turn = 0;
        for (ResamplePlan.Span s : p.spans) {
            double[] turns = turns(s.chain());
            int i = CurveTurns.slowestIndex(turns);
            if (i < 0) continue;
            double v = CurveTurns.speeds(new double[]{turns[i]})[0];
            if (v < speed) {
                speed = v;
                turn = turns[i];
            }
        }
        return speed == Double.MAX_VALUE ? getLocaleString("panel_curve_slowest_none")
                : String.format(Locale.ROOT, getLocaleString("panel_curve_slowest"), speed, turn);
    }

    /**
     * The speed view's turn at every node of a span once resampled, its anchors included, in the
     * order of {@link ResamplePlan.Span#chain}: measured forwards, without the old nodes that go.
     */
    public static double[] speedTurns(ResamplePlan.Span s) {
        List<Point2D> chain = new ArrayList<>(s.chain());
        if (!s.forward) java.util.Collections.reverse(chain);
        java.util.Set<MapNode> gone = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        gone.addAll(s.removed);
        MapNode from = s.forward ? s.first : s.last, to = s.forward ? s.last : s.first;
        double[] turns = AutoDriveEditor.GUI.Speed.PreviewSpeeds.turns(chain, from, to, s.type, gone);
        if (!s.forward) {
            for (int i = 0, j = turns.length - 1; i < j; i++, j--) {
                double t = turns[i];
                turns[i] = turns[j];
                turns[j] = t;
            }
        }
        return turns;
    }

    // the turn at each new node of a span (the chain's inner points)
    static double[] turns(List<Point2D> chain) {
        if (chain.size() < 3) return new double[0];
        double[] turns = new double[chain.size() - 2];
        for (int i = 1; i + 1 < chain.size(); i++) turns[i - 1] = AdaptiveSpacing.turnDegrees(chain.get(i - 1), chain.get(i), chain.get(i + 1));
        return turns;
    }

    //
    // what the map leaves to the preview (read by the render threads)
    //

    private static volatile java.util.Set<MapNode> hiddenNodes = Collections.emptySet();
    private static volatile java.util.Map<MapNode, java.util.Set<MapNode>> hiddenLinks = Collections.emptyMap();
    private static volatile boolean hidesSelection;

    private static void mask(ResamplePlan p) {
        java.util.Set<MapNode> nodes = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.Map<MapNode, java.util.Set<MapNode>> links = new java.util.IdentityHashMap<>();
        if (p != null) {
            for (ResamplePlan.Span s : p.spans) {
                nodes.addAll(s.removed);
                List<MapNode> old = oldChain(s);
                for (int i = 0; i + 1 < old.size(); i++) {
                    links.computeIfAbsent(old.get(i), k -> Collections.newSetFromMap(new java.util.IdentityHashMap<>())).add(old.get(i + 1));
                    links.computeIfAbsent(old.get(i + 1), k -> Collections.newSetFromMap(new java.util.IdentityHashMap<>())).add(old.get(i));
                }
            }
        }
        hiddenNodes = nodes;
        hiddenLinks = links;
        hidesSelection = p != null;
    }

    private static List<MapNode> oldChain(ResamplePlan.Span s) {
        List<MapNode> old = new ArrayList<>(s.removed.size() + 2);
        old.add(s.first);
        old.addAll(s.removed);
        old.add(s.last);
        return old;
    }

    /** True for an old node the preview draws itself (dimmed): the map skips it. */
    public static boolean hidesNode(MapNode node) { return hiddenNodes.contains(node); }

    /** True for an old link the preview draws itself (dimmed), in either direction: the map skips it. */
    public static boolean hidesLink(MapNode a, MapNode b) {
        java.util.Set<MapNode> other = hiddenLinks.get(a);
        return other != null && other.contains(b);
    }

    /** True while the preview is shown: the selection rings would hide the old and the new nodes. */
    public static boolean hidesSelection() { return hidesSelection; }

    //
    // drawing (option P3, Géraud 2026-12-01)
    //

    /** A count label beside a path: its text and its screen box. */
    public static final class Label {
        public final String text;
        public final Rectangle bounds;

        Label(String text, Rectangle bounds) {
            this.text = text;
            this.bounds = bounds;
        }
    }

    /** Where the preview draws, in screen positions: computed apart from the painting so it can be tested. */
    public static final class Layout {
        /** The old paths, dimmed, one polyline per span from anchor to anchor. */
        public final List<List<Point2D>> oldPaths = new ArrayList<>();
        /** One grey dot per old node that goes. */
        public final List<Point2D> oldDots = new ArrayList<>();
        /** One accent tick across the path per new node, in order. */
        public final List<java.awt.geom.Line2D> ticks = new ArrayList<>();
        public final List<Label> labels = new ArrayList<>();
        /** Always 0: the old nodes are dimmed, no longer marked with a "-" badge. */
        public final int minusBadges = 0;
    }

    private static final Font LABEL_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 12);
    private static final int LABEL_PAD = 7, LABEL_H = 20;

    static double tickHalf() { return Math.max(5, MapPanel.nodeSizeScaled * 0.7); }

    /** The label text of one span: "18 → 39 nodes". */
    public static String spanLabel(ResamplePlan.Span s) {
        return getLocaleString("toolbar_resample_span_label")
                .replace("{old}", String.valueOf(s.removed.size()))
                .replace("{new}", String.valueOf(s.created.size()));
    }

    public static Layout layout(ResamplePlan p) {
        Layout layout = new Layout();
        if (p == null) return layout;
        FontMetrics fm = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics().getFontMetrics(LABEL_FONT);
        double half = tickHalf();
        for (ResamplePlan.Span s : p.spans) {
            List<Point2D> old = new ArrayList<>();
            for (MapNode m : oldChain(s)) old.add(worldPosToScreenPos(m.x, m.z));
            layout.oldPaths.add(old);
            for (int i = 1; i + 1 < old.size(); i++) layout.oldDots.add(old.get(i));
            List<Point2D> chain = new ArrayList<>();
            for (Point2D q : s.chain()) chain.add(worldPosToScreenPos(q.getX(), q.getY()));
            for (int i = 1; i + 1 < chain.size(); i++) {
                Point2D n = normal(chain.get(i - 1), chain.get(i + 1));
                Point2D at = chain.get(i);
                layout.ticks.add(new java.awt.geom.Line2D.Double(at.getX() + n.getX() * half, at.getY() + n.getY() * half,
                        at.getX() - n.getX() * half, at.getY() - n.getY() * half));
            }
            layout.labels.add(label(spanLabel(s), chain, old, fm, half));
        }
        return layout;
    }

    // the unit normal of the direction a -> b, or (0, -1) for a zero-length direction
    private static Point2D normal(Point2D a, Point2D b) {
        double dx = b.getX() - a.getX(), dy = b.getY() - a.getY(), len = Math.hypot(dx, dy);
        return len < 1e-9 ? new Point2D.Double(0, -1) : new Point2D.Double(-dy / len, dx / len);
    }

    // beside the middle of the new path, on the outside of its bend, pushed away until it covers no node
    private static Label label(String text, List<Point2D> chain, List<Point2D> old, FontMetrics fm, double half) {
        int w = fm.stringWidth(text) + 2 * LABEL_PAD;
        int mid = chain.size() / 2;
        Point2D at = chain.get(mid);
        Point2D n = normal(chain.get(Math.max(0, mid - 1)), chain.get(Math.min(chain.size() - 1, mid + 1)));
        // the outside of the bend: away from the middle of the chord
        Point2D a = chain.get(0), b = chain.get(chain.size() - 1);
        double cx = (a.getX() + b.getX()) / 2 - at.getX(), cy = (a.getY() + b.getY()) / 2 - at.getY();
        if (cx * n.getX() + cy * n.getY() > 0) n = new Point2D.Double(-n.getX(), -n.getY());
        List<Point2D> nodes = new ArrayList<>(chain);
        nodes.addAll(old);
        double nodeHalf = Math.max(6, MapPanel.nodeSizeScaledHalf + 2);
        Rectangle box = null;
        for (double d = half + 8; d < half + 400; d += 4) {
            double x = at.getX() + n.getX() * (d + w / 2.0 * Math.abs(n.getX())), y = at.getY() + n.getY() * (d + LABEL_H / 2.0 * Math.abs(n.getY()));
            box = new Rectangle((int) Math.round(x - w / 2.0), (int) Math.round(y - LABEL_H / 2.0), w, LABEL_H);
            boolean free = true;
            for (Point2D p : nodes) {
                if (box.intersects(p.getX() - nodeHalf, p.getY() - nodeHalf, 2 * nodeHalf, 2 * nodeHalf)) {
                    free = false;
                    break;
                }
            }
            if (free) break;
        }
        return new Label(text, box);
    }

    /**
     * The old path and its nodes dimmed grey, one accent tick across the path per new node, the
     * old dots on top, a count label beside each path, and the Speed badge where AutoDrive will
     * still brake. The end anchors stay normal nodes, drawn by the map.
     */
    public static void draw(Graphics g) {
        ResamplePlan p = plan();
        if (p == null) return;
        Layout layout = layout(p);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int ns = (int) Math.round(MapPanel.nodeSizeScaled);
        g2.setColor(new Color(70, 70, 70, 170));
        g2.setStroke(new BasicStroke(Math.max(2f, ns / 3f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (List<Point2D> old : layout.oldPaths) {
            for (int i = 0; i + 1 < old.size(); i++) g2.draw(new java.awt.geom.Line2D.Double(old.get(i), old.get(i + 1)));
        }
        Color accent = UIManager.getColor("Component.accentColor");
        if (accent == null) accent = new Color(0x3574f0);
        Stroke edge = new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Stroke core = new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        // the speed view marks the new nodes with their speed dots instead of ticks
        boolean speedView = AutoDriveEditor.GUI.Speed.SpeedView.isOn();
        for (java.awt.geom.Line2D tick : speedView ? java.util.Collections.<java.awt.geom.Line2D>emptyList() : layout.ticks) {
            g2.setStroke(edge);
            g2.setColor(new Color(20, 20, 20, 170));
            g2.draw(tick);
            g2.setStroke(core);
            g2.setColor(accent.brighter());
            g2.draw(tick);
        }
        int d = Math.max(4, (int) Math.round(ns * 0.75));
        for (Point2D q : layout.oldDots) {
            g2.setColor(new Color(60, 60, 60, 200));
            g2.fill(new java.awt.geom.Ellipse2D.Double(q.getX() - d / 2.0 - 1, q.getY() - d / 2.0 - 1, d + 2, d + 2));
            g2.setColor(new Color(170, 170, 170));
            g2.fill(new java.awt.geom.Ellipse2D.Double(q.getX() - d / 2.0, q.getY() - d / 2.0, d, d));
        }
        if (speedView) {
            for (ResamplePlan.Span s : p.spans) {
                double[] speedTurns = speedTurns(s);
                List<Point2D> chain = s.chain();
                for (int i = 0; i < chain.size(); i++) {
                    LinkButton.drawSpeedDot(g2, worldPosToScreenPos(chain.get(i).getX(), chain.get(i).getY()), speedTurns[i]);
                }
            }
        }
        for (ResamplePlan.Span s : p.spans) {
            List<Point2D> chain = s.chain();
            double[] turns = turns(chain);
            for (int i = 0; i < turns.length; i++) {
                CheckBadges.Badge badge = PreviewTurnBadges.badgeFor(turns[i]);
                if (badge == null) continue;
                Point at = worldPosToScreenPos(chain.get(i + 1).getX(), chain.get(i + 1).getY());
                CheckBadges.draw(g2, at.x, at.y, nodeSizeScaledHalf, badge.glyph, badge.severity, badge.count, false);
            }
        }
        // dark pill, white text: readable on any ground
        g2.setFont(LABEL_FONT);
        FontMetrics fm = g2.getFontMetrics();
        for (Label label : layout.labels) {
            Rectangle r = label.bounds;
            g2.setColor(new Color(30, 31, 34, 230));
            g2.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
            g2.setColor(Color.WHITE);
            g2.drawString(label.text, r.x + LABEL_PAD, r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent());
        }
        g2.dispose();
    }
}
