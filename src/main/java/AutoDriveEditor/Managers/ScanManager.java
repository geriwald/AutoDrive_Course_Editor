package AutoDriveEditor.Managers;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.KDTree.KDTree3D;
import AutoDriveEditor.Classes.Util_Classes.ProfileUtil;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import javax.swing.*;
import java.util.*;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.Util_Classes.FileUtils.removeExtension;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogMergeFunctionMenu.bDebugLogMerge;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogScanManagerInfoMenu.bDebugLogScanManagerInfo;
import static AutoDriveEditor.GUI.TextPanel.showInTextArea;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.RoadNetwork.MapNode.NodeWarning.NODE_WARNING_OVERLAP;
import static AutoDriveEditor.RoadNetwork.RoadMap.networkNodesList;
import static AutoDriveEditor.RoadNetwork.RoadMap.removeMapNode;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;
import static AutoDriveEditor.XMLConfig.EditorXML.overlapScanDistance;
import static AutoDriveEditor.XMLConfig.GameXML.saveGameConfig;
import static AutoDriveEditor.XMLConfig.GameXML.xmlConfigFile;
import static AutoDriveEditor.XMLConfig.RoutesXML.saveRouteManagerXML;


public class ScanManager {

    public static final double DEFAULT_OVERLAP_DISTANCE = 0.1;
    public static final double MIN_OVERLAP_DISTANCE = 0.01;
    public static final double MAX_OVERLAP_DISTANCE = 10;
    private static final ProfileUtil treeInsertTimer = new ProfileUtil();
    private static final ProfileUtil treeSearchTimer = new ProfileUtil();

    /** Keeps the distance in range, to the millimetre (it is stored as a float). */
    public static double clampOverlapDistance(double distance) {
        if (!(distance >= MIN_OVERLAP_DISTANCE)) return MIN_OVERLAP_DISTANCE;
        return Math.round(Math.min(distance, MAX_OVERLAP_DISTANCE) * 1000) / 1000.0;
    }

    public static void  scanNetworkForOverlapNodes() {
        scanNetworkForOverlapNodes(overlapScanDistance);
    }

    @SuppressWarnings("UnusedReturnValue")
    public static Integer scanNetworkForOverlapNodes(double distance) {

        showInTextArea("Starting scan for overlapping nodes, search distance " + distance + " meters", true, true);

        // start profile timers
        treeSearchTimer.resetTimer();
        treeSearchTimer.startTimer();
        int numOverlaps = markOverlappingNodes(RoadMap.networkNodesList, distance);
        treeSearchTimer.stopTimer();

        showInTextArea("Network scan completed, Checked " + networkNodesList.size() + " Roadmap nodes --- Found " + numOverlaps + " nodes overlapping --- Time Taken " + treeSearchTimer.getTime(2) + "ms", true, true);
        return numOverlaps;
    }

    /**
     * Gives every node that has other nodes within {@code distance} metres the overlap warning,
     * listing those nodes, and clears the warning of the others.
     *
     * @return the number of overlapping nodes
     */
    public static int markOverlappingNodes(Collection<MapNode> nodes, double distance) {
        // clear all previous warnings
        for (MapNode node : nodes) {
            node.clearWarningNodes();
            node.getWarningNodes().clear();
        }

        if (bDebugLogScanManagerInfo) treeInsertTimer.startTimer();

        // Create the KDTree and populate it with all the nodes from the network
        KDTree3D networkTree = new KDTree3D();

        for (MapNode node : nodes) {
            networkTree.insert(node);
        }

        if (bDebugLogScanManagerInfo) {
            treeInsertTimer.stopTimer();
            LOG.info("## ScanManager DEBUG ## Tree Creation Time = {}ms , Num Nodes Added = {}", treeInsertTimer.getTime(3), networkTree.size());
        }

        // start the network search
        List<MapNode> nodesWithinDistance;
        int numOverlaps = 0;
        StringBuilder list = new StringBuilder();
        for (MapNode mapNode : nodes) {
            nodesWithinDistance = networkTree.withinDistance(mapNode, distance);
            if (!nodesWithinDistance.isEmpty()) {
                numOverlaps++;
                for (MapNode overlapNode : nodesWithinDistance) {
                    if (!mapNode.getWarningNodes().contains(overlapNode)) {
                        mapNode.getWarningNodes().add(overlapNode);
                        mapNode.setHasWarning(true, NODE_WARNING_OVERLAP);
                    }
                    if (bDebugLogScanManagerInfo) list.append(overlapNode.id).append(",");
                }
            }
        }
        if (bDebugLogScanManagerInfo) { LOG.info("## ScanManager DEBUG ## KDTree matches {}", list); }
        return numOverlaps;
    }

    /**
     * Brings the overlap marks of this node up to date after it was added, moved or restored: it
     * leaves the nodes it overlapped before (each of them stays marked only while it still
     * overlaps another node), then takes as partners the nodes now within the overlap distance,
     * measured in 3D like the network scan and the checks, marking both sides.
     *
     * @return the number of nodes this node overlaps now
     */
    public static int checkAreaForNodeOverlap(MapNode node) {
        if (RoadMap.networkNodesList == null) return 0;
        double distance = overlapScanDistance;
        double d2 = distance * distance;
        for (MapNode n : RoadMap.networkNodesList) {
            // a former partner may list this node without being listed by it
            if (n != node && n.getWarningNodes().remove(node) && n.getWarningNodes().isEmpty()) n.clearWarningNodes();
        }
        node.clearWarningNodes();
        int result = 0;
        for (MapNode other : RoadMap.networkNodesList) {
            if (other == node) continue;
            double dx = node.x - other.x, dy = node.y - other.y, dz = node.z - other.z;
            if (dx * dx + dy * dy + dz * dz > d2) continue;
            result++;
            node.getWarningNodes().add(other);
            node.setHasWarning(true, NODE_WARNING_OVERLAP);
            if (!other.getWarningNodes().contains(node)) other.getWarningNodes().add(node);
            other.setHasWarning(true, NODE_WARNING_OVERLAP);
        }
        return result;
    }

    /** Same as {@link #checkAreaForNodeOverlap}, for the callers that move nodes step by step. */
    public static void checkNodeOverlap(MapNode node) {
        checkAreaForNodeOverlap(node);
    }

    @SuppressWarnings("LoggingSimilarMessage")
    /** Asks for confirmation, saves a backup, then merges the marked nodes as one undo step. */
    public static void  mergeOverlappingNodes() {
        int response = JOptionPane.showConfirmDialog(AutoDriveEditor.editor, getLocaleString("dialog_merge_confirm"), "AutoDrive Editor", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (response != JOptionPane.YES_OPTION) return;
        OverlapMerge merge = planMergeOfMarkedNodes();
        if (merge.isEmpty()) return;
        saveMergeBackupConfigFile();
        suspendAutoSaving();
        merge.applyAsAction();
        AutoDriveEditor.changeManager.addChangeable(merge);
        showInTextArea("Merging nodes completed - Removed " + merge.getRemovedNodes().size() + " nodes", true, true);
        getMapPanel().repaint();
        resumeAutoSaving();
    }

    /**
     * Plans the merge of the nodes marked by the last overlap scan: each group of nodes marked
     * as overlapping each other becomes one node.
     */
    public static OverlapMerge planMergeOfMarkedNodes() {
        List<List<MapNode>> groups = new ArrayList<>();
        Set<MapNode> seen = new HashSet<>();
        for (MapNode start : RoadMap.networkNodesList) {
            if (!start.hasWarning() || start.getWarningNodes().isEmpty() || !seen.add(start)) continue;
            List<MapNode> group = new ArrayList<>();
            Deque<MapNode> todo = new ArrayDeque<>(Collections.singletonList(start));
            while (!todo.isEmpty()) {
                MapNode n = todo.poll();
                group.add(n);
                for (MapNode o : n.getWarningNodes()) if (seen.add(o)) todo.add(o);
            }
            groups.add(group);
        }
        return new OverlapMerge(RoadMap.networkNodesList, groups);
    }

    /** Merges the nodes marked by the last overlap scan, without asking; returns the undo step. */
    public static OverlapMerge mergeMarkedNodes() {
        OverlapMerge merge = planMergeOfMarkedNodes();
        merge.apply();
        return merge;
    }

    public static void saveMergeBackupConfigFile() {
        LOG.info("Saving backup of config before merging nodes...");
        String filename = removeExtension(xmlConfigFile.getAbsolutePath()) + "_mergeBackup.xml";
        if (configType == CONFIG_SAVEGAME) {
            saveGameConfig(filename, false, true);
        } else if (configType == CONFIG_ROUTEMANAGER) {
            saveRouteManagerXML(filename, false, true);
        }


    }
}
