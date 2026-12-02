package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.Classes.Links.NetworkEdit;
import AutoDriveEditor.GUI.Checks.CurveTurns;
import AutoDriveEditor.GUI.Checks.NetworkChecks;
import AutoDriveEditor.GUI.MapImage;
import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.GUI.TextPanel;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.RoadNetwork.LaneMergePlan;
import AutoDriveEditor.RoadNetwork.LaneMerger;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.PathResampler;
import AutoDriveEditor.RoadNetwork.ResamplePlan;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.ToolSettings;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.ScanManager.checkAreaForNodeOverlap;

/**
 * The Select tool's Smart tools, Resample (spec 2026-12-01-resample-path) and Merge into two-way
 * (spec 2026-12-01-merge-parallel-one-ways): applied at once on the selection as one undo step,
 * Undo being the cancel (revised 2026-12-02). The selection is cleared and the text panel says
 * what changed.
 */
public final class SmartTools {

    private SmartTools() {}

    /** The resample of a selection with the current settings; the network is not changed. */
    public static ResamplePlan planFor(Collection<MapNode> selection) {
        return PathResampler.plan(RoadMap.networkNodesList, selection, ToolSettings.getSpacing(), terrain(), ToolSettings.getMaxTurnDegrees());
    }

    /** The merge of the selection's two lanes with the current settings, or why it is refused; the network is not changed. */
    public static LaneMergePlan mergePlanFor(Collection<MapNode> selection) {
        return LaneMerger.plan(RoadMap.networkNodesList, selection, ToolSettings.getSpacing(), terrain(), ToolSettings.getMaxTurnDegrees());
    }

    /** The heightmap as the resample reads it, or null without a plausible one. */
    public static PathResampler.Terrain terrain() {
        if (MapImage.heightMapImage == null || !NetworkChecks.isScalePlausible(MapImage.heightMapScale)) return null;
        return (x, z) -> {
            double y = MapPanel.getYValueFromHeightMap(x, z);
            return y < 0 ? Double.NaN : y;
        };
    }

    /** Resamples the selected paths now, as one undo step; nothing happens when the selection holds no path. */
    public static void resample() {
        if (RoadMap.networkNodesList == null) return;
        ResamplePlan p = planFor(new ArrayList<>(MultiSelectManager.multiSelectList));
        if (p.isEmpty()) return;
        NetworkEdit edit = NetworkEdit.resample(RoadMap.networkNodesList, p);
        changeManager.addChangeable(edit);
        for (MapNode n : edit.getCreatedNodes()) checkAreaForNodeOverlap(n);
        MultiSelectManager.clearMultiSelection();
        TextPanel.showInTextArea(appliedText(p), true, false);
        if (editorSplitPane != null) getMapPanel().repaint();
    }

    /** Merges the two selected lanes now, as one undo step; a refused selection changes nothing and the text panel says why. */
    public static void mergeLanes() {
        if (RoadMap.networkNodesList == null) return;
        LaneMergePlan p = mergePlanFor(new ArrayList<>(MultiSelectManager.multiSelectList));
        if (p.isRefused()) {
            TextPanel.showInTextArea(refusalText(p), true, false);
            return;
        }
        NetworkEdit edit = NetworkEdit.mergeLanes(RoadMap.networkNodesList, p);
        changeManager.addChangeable(edit);
        for (MapNode n : edit.getCreatedNodes()) checkAreaForNodeOverlap(n);
        for (MapNode n : edit.getMovedNodes()) checkAreaForNodeOverlap(n);
        MultiSelectManager.clearMultiSelection();
        TextPanel.showInTextArea(mergeAppliedText(p), true, false);
        if (editorSplitPane != null) getMapPanel().repaint();
    }

    //
    // texts
    //

    /** "Resample (1 path)" or "Resample (N paths)", the card's tooltip title. */
    public static String buttonText(int paths) {
        return paths == 1 ? getLocaleString("toolpanel_resample_one")
                : getLocaleString("toolpanel_resample_many").replace("{n}", String.valueOf(paths));
    }

    /** The refusal message with its measured values, for the card's tooltip and the text panel. */
    public static String refusalText(LaneMergePlan p) {
        String text = getLocaleString(p.refusalKey);
        for (Map.Entry<String, String> e : p.refusalArgs.entrySet()) text = text.replace(e.getKey(), e.getValue());
        return text;
    }

    /** "Resampled 2 paths: 22 → 33 nodes, slowest 57 km/h", and the skipped nodes if any. */
    static String appliedText(ResamplePlan p) {
        String text = getLocaleString(p.paths == 1 ? "toolbar_resample_applied_one" : "toolbar_resample_applied_many")
                .replace("{n}", String.valueOf(p.paths))
                .replace("{old}", String.valueOf(p.removedCount()))
                .replace("{new}", String.valueOf(p.createdCount()));
        List<List<Point2D>> chains = new ArrayList<>();
        for (ResamplePlan.Span s : p.spans) chains.add(s.chain());
        text += slowestText(chains);
        if (p.skipped > 0) {
            text += getLocaleString(p.skipped == 1 ? "toolbar_resample_skipped_one" : "toolbar_resample_skipped_many")
                    .replace("{n}", String.valueOf(p.skipped));
        }
        return text;
    }

    /** "Merged 2 lanes: 22 → 14 nodes, 3 junctions or destinations kept, slowest 57 km/h". */
    static String mergeAppliedText(LaneMergePlan p) {
        String text = getLocaleString("toolbar_merge_lanes_applied")
                .replace("{old}", String.valueOf(p.oldCount()))
                .replace("{new}", String.valueOf(p.createdCount()));
        if (p.anchors > 0) text += getLocaleString(p.anchors == 1 ? "toolbar_merge_lanes_anchor_one" : "toolbar_merge_lanes_anchor_many")
                .replace("{n}", String.valueOf(p.anchors));
        if (p.endsMerged > 0) text += getLocaleString(p.endsMerged == 1 ? "toolbar_merge_lanes_end_one" : "toolbar_merge_lanes_end_many")
                .replace("{n}", String.valueOf(p.endsMerged));
        List<List<Point2D>> chains = new ArrayList<>();
        for (LaneMergePlan.Span s : p.spans) chains.add(s.chain());
        return text + slowestText(chains);
    }

    // ", slowest 57 km/h" for the slowest corner AutoDrive will drive on the new nodes, or ", no slow-down"
    private static String slowestText(List<List<Point2D>> chains) {
        double speed = Double.MAX_VALUE;
        for (List<Point2D> chain : chains) {
            double[] turns = ResamplePreview.turns(chain);
            int i = CurveTurns.slowestIndex(turns);
            if (i < 0) continue;
            speed = Math.min(speed, CurveTurns.speeds(new double[]{turns[i]})[0]);
        }
        return speed == Double.MAX_VALUE ? getLocaleString("toolbar_smart_no_slowdown")
                : String.format(Locale.ROOT, getLocaleString("toolbar_smart_slowest"), speed);
    }
}
