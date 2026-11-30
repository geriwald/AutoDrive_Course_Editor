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

    public static int checkAreaForNodeOverlap(MapNode node) {

        int result = 0;

        if (roadMap != null) {
            double searchDistance = overlapScanDistance;
            double searchAreaHalf = searchDistance / 2;

            double worldStartX = node.x - searchAreaHalf;
            double worldStartY = node.y - searchAreaHalf;
            double worldStartZ = node.z - searchAreaHalf;

            double areaX = (node.x + searchAreaHalf) - worldStartX;
            double areaY = (node.y + searchAreaHalf) - worldStartY;
            double areaZ = (node.z + searchAreaHalf) - worldStartZ;

            node.clearWarningNodes();

            for (MapNode mapNode : RoadMap.networkNodesList) {
                if (mapNode != node) {
                    if (worldStartX < mapNode.x + searchDistance && (worldStartX + areaX) > mapNode.x - searchDistance &&
                            worldStartY < mapNode.y + searchDistance && (worldStartY + areaY) > mapNode.y - searchDistance &&
                            worldStartZ < mapNode.z + searchDistance && (worldStartZ + areaZ) > mapNode.z - searchDistance) {

                        result += 1;

                        if (!mapNode.getWarningNodes().contains(node)) {
                            mapNode.getWarningNodes().add(node);
                            mapNode.setHasWarning(true, NODE_WARNING_OVERLAP);
                        }
                        if (!node.getWarningNodes().contains(mapNode)) {
                            node.getWarningNodes().add(mapNode);
                            node.setHasWarning(true, NODE_WARNING_OVERLAP);
                        }
                    }
                }
            }
        }
        return result;
    }

    //
    //  TODO:
    //   Replace this with a more efficient method, looping over a large number of nodes
    //   for overlap is horribly inefficient, and will cause enormous amounts of lag
    //   in the editor. Use the KDTree3D class to do this more efficiently?

    public static void checkNodeOverlap(MapNode node) {
        if (node.hasWarning()) {
            for (MapNode warningNode : node.getWarningNodes()) {
                checkAreaForNodeOverlap(warningNode);
            }
        }
        if (checkAreaForNodeOverlap(node) == 0 ) {
            for (MapNode mapNode : node.getWarningNodes()) {
                mapNode.getWarningNodes().remove(node);
                if (!mapNode.getWarningNodes().isEmpty()) {
                    mapNode.setHasWarning(true, NODE_WARNING_OVERLAP);
                } else {
                    mapNode.clearWarningNodes();
                }
            }

            node.clearWarningNodes();
            node.getWarningNodes().clear();
            getMapPanel().repaint();
        }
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
