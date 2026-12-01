package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.Classes.Links.NetworkEdit;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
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
        return PathResampler.plan(RoadMap.networkNodesList, selection, ToolSettings.getSpacing(), terrain());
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

    // the turn at each new node of a span (the chain's inner points)
    static double[] turns(List<Point2D> chain) {
        if (chain.size() < 3) return new double[0];
        double[] turns = new double[chain.size() - 2];
        for (int i = 1; i + 1 < chain.size(); i++) turns[i - 1] = AdaptiveSpacing.turnDegrees(chain.get(i - 1), chain.get(i), chain.get(i + 1));
        return turns;
    }

    //
    // drawing
    //

    /** The new paths translucent, a "-" on every node that goes, and a Speed badge where AutoDrive will still brake. */
    public static void draw(Graphics g) {
        ResamplePlan p = plan();
        if (p == null) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setComposite(AlphaComposite.SrcOver.derive(0.6f));
        for (ResamplePlan.Span s : p.spans) {
            List<Point2D> world = s.chain();
            if (!s.forward) Collections.reverse(world);
            List<Point2D> screen = new ArrayList<>(world.size());
            for (Point2D q : world) screen.add(worldPosToScreenPos(q.getX(), q.getY()));
            LinkButton.drawPreviewChain(g2, screen, s.type, s.flag);
        }
        g2.setComposite(AlphaComposite.SrcOver);
        for (ResamplePlan.Span s : p.spans) {
            for (MapNode n : s.removed) AddNodeBaseButton.drawRemoveIndicator(g2, n);
            List<Point2D> chain = s.chain();
            double[] turns = turns(chain);
            for (int i = 0; i < turns.length; i++) {
                CheckBadges.Badge badge = PreviewTurnBadges.badgeFor(turns[i]);
                if (badge == null) continue;
                Point at = worldPosToScreenPos(chain.get(i + 1).getX(), chain.get(i + 1).getY());
                CheckBadges.draw(g2, at.x, at.y, nodeSizeScaledHalf, badge.glyph, badge.severity, badge.count, false);
            }
        }
        g2.dispose();
    }
}
