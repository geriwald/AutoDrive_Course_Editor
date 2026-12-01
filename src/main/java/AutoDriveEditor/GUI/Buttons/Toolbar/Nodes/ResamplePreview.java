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
import AutoDriveEditor.RoadNetwork.LaneMergePlan;
import AutoDriveEditor.RoadNetwork.LaneMerger;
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
 * <p>
 * The same preview shows a "Merge into two-way" (spec 2026-12-01-merge-parallel-one-ways): two
 * one-way lanes replaced by one two-way path on their midline. One preview is shown at a time;
 * starting one applies the other first.
 */
public final class ResamplePreview {

    /** What the preview shows: a resample of paths, or two lanes merged into a two-way path. */
    public enum Mode { RESAMPLE, MERGE_LANES }

    private static boolean active;
    private static Mode mode = Mode.RESAMPLE;
    private static ResamplePlan plan;
    private static LaneMergePlan mergePlan;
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

    /** The merge of the selection's two lanes with the current settings, or why it is refused; the network is not changed. */
    public static LaneMergePlan mergePlanFor(Collection<MapNode> selection) {
        return LaneMerger.plan(RoadMap.networkNodesList, selection, ToolSettings.getSpacing(), terrain(), ToolSettings.getMaxTurnDegrees());
    }

    /** The heightmap as the resample reads it, or null without a plausible one. */
    static PathResampler.Terrain terrain() {
        if (MapImage.heightMapImage == null || !NetworkChecks.isScalePlausible(MapImage.heightMapScale)) return null;
        return (x, z) -> {
            double y = MapPanel.getYValueFromHeightMap(x, z);
            return y < 0 ? Double.NaN : y;
        };
    }

    public static boolean isActive() { return active; }

    /** True while a merge preview is shown. */
    public static boolean isMerging() { return active && mode == Mode.MERGE_LANES; }

    /** The resample plan shown, or null without a resample preview. */
    public static ResamplePlan plan() { return active && mode == Mode.RESAMPLE ? plan : null; }

    /** The merge plan shown (possibly refused), or null without a merge preview. */
    public static LaneMergePlan mergePlan() { return isMerging() ? mergePlan : null; }

    /** Opens the resample preview for the current selection; a merge preview is applied first. */
    public static void start() { start(Mode.RESAMPLE); }

    /** Opens the merge preview for the current selection; a resample preview is applied first. */
    public static void startMerge() { start(Mode.MERGE_LANES); }

    private static void start(Mode m) {
        if (RoadMap.networkNodesList == null) return;
        if (active && mode != m) apply();
        mode = m;
        active = true;
        rebuildNow();
        // the Tool panel shows Cancel and Apply: no hint line there, only in the text panel
        TextPanel.showToolState("");
        TextPanel.showInTextArea(hint(), true, false);
    }

    /** Rebuilds the preview for the current selection now, without waiting for the end of an area drag. */
    public static void rebuildNow() {
        rebuild.stop();
        if (!active) return;
        List<MapNode> selection = new ArrayList<>(MultiSelectManager.multiSelectList);
        if (mode == Mode.MERGE_LANES) mergePlan = mergePlanFor(selection);
        else plan = planFor(selection);
        changed();
    }

    /**
     * Writes the preview as one undo step and clears the selection.
     * @return true when there was a preview
     */
    public static boolean apply() {
        if (!active) return false;
        rebuildNow();
        if (mode == Mode.MERGE_LANES) return applyMerge();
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

    private static boolean applyMerge() {
        LaneMergePlan p = mergePlan;
        active = false;
        mergePlan = null;
        mode = Mode.RESAMPLE;
        if (p != null && !p.isRefused()) {
            NetworkEdit edit = NetworkEdit.mergeLanes(RoadMap.networkNodesList, p);
            changeManager.addChangeable(edit);
            for (MapNode n : edit.getCreatedNodes()) checkAreaForNodeOverlap(n);
            for (MapNode n : edit.getMovedNodes()) checkAreaForNodeOverlap(n);
            MultiSelectManager.clearMultiSelection();
            TextPanel.showToolState(mergeAppliedText(p));
        } else {
            TextPanel.showToolState(p == null ? "" : refusalText(p));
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
        mergePlan = null;
        TextPanel.showToolState(getLocaleString(mode == Mode.MERGE_LANES ? "toolbar_merge_lanes_cancelled" : "toolbar_resample_cancelled"));
        mode = Mode.RESAMPLE;
        changed();
        return true;
    }

    /** A right click with the preview shown: nothing is lost; the text panel says how to leave. */
    public static boolean rightClick() {
        if (!active) return false;
        TextPanel.showInTextArea(hint(), true, false);
        return true;
    }

    public static String hint() { return getLocaleString(mode == Mode.MERGE_LANES ? "toolbar_merge_lanes_hint" : "toolbar_resample_hint"); }

    public static void addListener(Runnable listener) { listeners.add(listener); }

    public static void removeListener(Runnable listener) { listeners.remove(listener); }

    private static void changed() {
        if (active && mode == Mode.MERGE_LANES) maskMerge(mergePlan);
        else mask(active ? plan : null);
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

    /** "Merge into two-way", the button's text. */
    public static String mergeButtonText() { return getLocaleString("toolpanel_merge_lanes"); }

    /** The refusal message with its measured values, for the button's tooltip and the Pending section. */
    public static String refusalText(LaneMergePlan p) {
        String text = getLocaleString(p.refusalKey);
        for (java.util.Map.Entry<String, String> e : p.refusalArgs.entrySet()) text = text.replace(e.getKey(), e.getValue());
        return text;
    }

    /** "2 lanes: 312 → 74 nodes, 3 junctions kept, 1 end merged". */
    public static String mergeSummary(LaneMergePlan p) {
        String text = getLocaleString("toolpanel_merge_lanes_pending")
                .replace("{old}", String.valueOf(p.oldCount()))
                .replace("{new}", String.valueOf(p.createdCount()));
        if (p.anchors > 0) text += getLocaleString(p.anchors == 1 ? "toolpanel_merge_lanes_anchor_one" : "toolpanel_merge_lanes_anchor_many")
                .replace("{n}", String.valueOf(p.anchors));
        if (p.endsMerged > 0) text += getLocaleString(p.endsMerged == 1 ? "toolpanel_merge_lanes_end_one" : "toolpanel_merge_lanes_end_many")
                .replace("{n}", String.valueOf(p.endsMerged));
        return text;
    }

    static String mergeAppliedText(LaneMergePlan p) {
        return getLocaleString("toolbar_merge_lanes_applied")
                .replace("{old}", String.valueOf(p.oldCount()))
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
        List<List<Point2D>> chains = new ArrayList<>();
        for (ResamplePlan.Span s : p.spans) chains.add(s.chain());
        return slowestText(chains);
    }

    /** The slowest corner AutoDrive will drive on the new nodes of the merged path. */
    public static String slowestText(LaneMergePlan p) {
        List<List<Point2D>> chains = new ArrayList<>();
        for (LaneMergePlan.Span s : p.spans) chains.add(s.chain());
        return slowestText(chains);
    }

    private static String slowestText(List<List<Point2D>> chains) {
        double speed = Double.MAX_VALUE, turn = 0;
        for (List<Point2D> chain : chains) {
            double[] turns = turns(chain);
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

    /**
     * The speed view's turn at every node of a span of the merged path, its anchors included, in the
     * order of {@link LaneMergePlan.Span#chain}: measured as {@code NodeSpeeds} will once the merge
     * is applied, with the lane links gone, the merged nodes' roads on their keeper, and the merged
     * path going on through the anchor into the next span.
     */
    public static double[] speedTurns(LaneMergePlan p, int index) {
        LaneMergePlan.Span s = p.spans.get(index);
        java.util.Set<MapNode> gone = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        gone.addAll(p.removed);
        for (MapNode[] m : p.merges) gone.add(m[0]);
        Point2D before = index > 0 ? beforeLast(p.spans.get(index - 1).chain()) : null;
        Point2D after = index + 1 < p.spans.size() ? p.spans.get(index + 1).chain().get(1) : null;
        return AutoDriveEditor.GUI.Speed.PreviewSpeeds.turns(s.chain(), mergedJunction(p, s.first, gone, before),
                mergedJunction(p, s.last, gone, after), AutoDriveEditor.RoadNetwork.LinkType.TWO_WAY);
    }

    private static Point2D beforeLast(List<Point2D> chain) { return chain.get(chain.size() - 2); }

    // an anchor's links after the merge: its own and its merged nodes', without the lane links
    private static AutoDriveEditor.GUI.Speed.PreviewSpeeds.Junction mergedJunction(LaneMergePlan p, MapNode node,
                                                                                java.util.Set<MapNode> gone, Point2D beyond) {
        List<MapNode> nodes = new ArrayList<>();
        nodes.add(node);
        for (MapNode[] m : p.merges) if (m[1] == node) nodes.add(m[0]);
        List<AutoDriveEditor.GUI.Speed.PreviewSpeeds.Junction> parts = new ArrayList<>();
        for (MapNode n : nodes) {
            java.util.Set<MapNode> ignore = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            ignore.addAll(gone);
            ignore.addAll(nodes);
            for (MapNode[] u : p.unlinks) {
                if (u[0] == n) ignore.add(u[1]);
                if (u[1] == n) ignore.add(u[0]);
            }
            parts.add(AutoDriveEditor.GUI.Speed.PreviewSpeeds.of(n, ignore));
        }
        return AutoDriveEditor.GUI.Speed.PreviewSpeeds.merged(parts,
                beyond == null ? java.util.Collections.<Point2D>emptyList() : java.util.Collections.singletonList(beyond));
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

    private static void maskMerge(LaneMergePlan p) {
        java.util.Set<MapNode> nodes = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.Map<MapNode, java.util.Set<MapNode>> links = new java.util.IdentityHashMap<>();
        if (p != null && !p.isRefused()) {
            nodes.addAll(p.removed);
            for (MapNode[] m : p.merges) nodes.add(m[0]);
            for (MapNode[] u : p.unlinks) {
                links.computeIfAbsent(u[0], k -> Collections.newSetFromMap(new java.util.IdentityHashMap<>())).add(u[1]);
                links.computeIfAbsent(u[1], k -> Collections.newSetFromMap(new java.util.IdentityHashMap<>())).add(u[0]);
            }
        }
        hiddenNodes = nodes;
        hiddenLinks = links;
        hidesSelection = true;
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
        if (isMerging()) {
            drawMerge(g, mergePlan);
            return;
        }
        drawPlan(g, plan());
    }

    /**
     * Another tool's plan (the Deform tool's live resample): the map leaves its old nodes and
     * links to {@link #drawPlan}; null hands them back. The Select tool's own preview wins.
     */
    static void maskExternal(ResamplePlan p) {
        if (!active) mask(p);
    }

    /** Draws a plan as the preview does; nothing for null. */
    static void drawPlan(Graphics g, ResamplePlan p) {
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

    //
    // the merge preview
    //

    /** Where the merge preview draws, in screen positions. */
    public static final class MergeLayout {
        /** The two lanes as they are, dimmed. */
        public final List<List<Point2D>> oldPaths = new ArrayList<>();
        /** One grey dot per lane node that goes (removed, or merged into another node). */
        public final List<Point2D> oldDots = new ArrayList<>();
        /** The merged path, one polyline per span. */
        public final List<List<Point2D>> newPaths = new ArrayList<>();
        /** One tick across the merged path per new node. */
        public final List<java.awt.geom.Line2D> ticks = new ArrayList<>();
        /** From each moved anchor's position to its new one. */
        public final List<java.awt.geom.Line2D> moves = new ArrayList<>();
        /** From each merged node to the node it merges into. */
        public final List<java.awt.geom.Line2D> merges = new ArrayList<>();
        public Label label;
    }

    public static MergeLayout mergeLayout(LaneMergePlan p) {
        MergeLayout layout = new MergeLayout();
        if (p == null || p.isRefused()) return layout;
        double half = tickHalf();
        List<Point2D> olds = new ArrayList<>();
        for (List<MapNode> lane : p.lanes) {
            List<Point2D> old = new ArrayList<>();
            for (MapNode m : lane) old.add(worldPosToScreenPos(m.x, m.z));
            layout.oldPaths.add(old);
            olds.addAll(old);
        }
        for (MapNode m : p.removed) layout.oldDots.add(worldPosToScreenPos(m.x, m.z));
        for (MapNode[] m : p.merges) {
            layout.oldDots.add(worldPosToScreenPos(m[0].x, m[0].z));
            double[] to = p.moves.get(m[1]);
            layout.merges.add(new java.awt.geom.Line2D.Double(worldPosToScreenPos(m[0].x, m[0].z),
                    to != null ? worldPosToScreenPos(to[0], to[2]) : worldPosToScreenPos(m[1].x, m[1].z)));
        }
        for (java.util.Map.Entry<MapNode, double[]> e : p.moves.entrySet()) {
            layout.moves.add(new java.awt.geom.Line2D.Double(worldPosToScreenPos(e.getKey().x, e.getKey().z),
                    worldPosToScreenPos(e.getValue()[0], e.getValue()[2])));
        }
        List<Point2D> all = new ArrayList<>();
        for (LaneMergePlan.Span s : p.spans) {
            List<Point2D> chain = new ArrayList<>();
            for (Point2D q : s.chain()) chain.add(worldPosToScreenPos(q.getX(), q.getY()));
            layout.newPaths.add(chain);
            for (int i = 1; i + 1 < chain.size(); i++) {
                Point2D n = normal(chain.get(i - 1), chain.get(i + 1));
                Point2D at = chain.get(i);
                layout.ticks.add(new java.awt.geom.Line2D.Double(at.getX() + n.getX() * half, at.getY() + n.getY() * half,
                        at.getX() - n.getX() * half, at.getY() - n.getY() * half));
            }
            if (!all.isEmpty()) chain = chain.subList(1, chain.size());
            all.addAll(chain);
        }
        if (all.size() >= 2) {
            FontMetrics fm = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics().getFontMetrics(LABEL_FONT);
            String text = getLocaleString("toolbar_resample_span_label")
                    .replace("{old}", String.valueOf(p.oldCount()))
                    .replace("{new}", String.valueOf(p.createdCount()));
            layout.label = label(text, all, olds, fm, half);
        }
        return layout;
    }

    /**
     * The lanes and their nodes dimmed grey, the merged path in the accent colour with one tick per
     * new node, a dashed line from each moved anchor to its new place and from each merged node to
     * the node it joins, the Speed badges, and a count label.
     */
    static void drawMerge(Graphics g, LaneMergePlan p) {
        if (p == null || p.isRefused()) return;
        MergeLayout layout = mergeLayout(p);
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
        for (List<Point2D> path : layout.newPaths) {
            for (int i = 0; i + 1 < path.size(); i++) {
                java.awt.geom.Line2D l = new java.awt.geom.Line2D.Double(path.get(i), path.get(i + 1));
                g2.setStroke(edge);
                g2.setColor(new Color(20, 20, 20, 170));
                g2.draw(l);
                g2.setStroke(core);
                g2.setColor(accent);
                g2.draw(l);
            }
        }
        // the speed view marks the new nodes with their speed dots instead of ticks, as Resample does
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
            for (int k = 0; k < p.spans.size(); k++) {
                double[] speedTurns = speedTurns(p, k);
                List<Point2D> chain = p.spans.get(k).chain();
                for (int i = 0; i < chain.size(); i++) {
                    LinkButton.drawSpeedDot(g2, worldPosToScreenPos(chain.get(i).getX(), chain.get(i).getY()), speedTurns[i]);
                }
            }
        }
        Stroke dashed = new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{5f, 4f}, 0f);
        double r = Math.max(6, MapPanel.nodeSizeScaledHalf + 3);
        for (java.awt.geom.Line2D l : layout.moves) {
            g2.setStroke(dashed);
            g2.setColor(Color.WHITE);
            g2.draw(l);
            g2.setStroke(core);
            g2.setColor(accent.brighter());
            g2.draw(new java.awt.geom.Ellipse2D.Double(l.getX2() - r, l.getY2() - r, 2 * r, 2 * r));
        }
        Color merge = new Color(0xF0A030);
        for (java.awt.geom.Line2D l : layout.merges) {
            g2.setStroke(dashed);
            g2.setColor(merge);
            g2.draw(l);
            g2.setStroke(core);
            g2.draw(new java.awt.geom.Ellipse2D.Double(l.getX2() - r, l.getY2() - r, 2 * r, 2 * r));
        }
        for (LaneMergePlan.Span s : p.spans) {
            List<Point2D> chain = s.chain();
            double[] turns = turns(chain);
            for (int i = 0; i < turns.length; i++) {
                CheckBadges.Badge badge = PreviewTurnBadges.badgeFor(turns[i]);
                if (badge == null) continue;
                Point at = worldPosToScreenPos(chain.get(i + 1).getX(), chain.get(i + 1).getY());
                CheckBadges.draw(g2, at.x, at.y, nodeSizeScaledHalf, badge.glyph, badge.severity, badge.count, false);
            }
        }
        if (layout.label != null) {
            g2.setFont(LABEL_FONT);
            FontMetrics fm = g2.getFontMetrics();
            Rectangle box = layout.label.bounds;
            g2.setColor(new Color(30, 31, 34, 230));
            g2.fillRoundRect(box.x, box.y, box.width, box.height, 10, 10);
            g2.setColor(Color.WHITE);
            g2.drawString(layout.label.text, box.x + LABEL_PAD, box.y + (box.height - fm.getHeight()) / 2 + fm.getAscent());
        }
        g2.dispose();
    }
}
