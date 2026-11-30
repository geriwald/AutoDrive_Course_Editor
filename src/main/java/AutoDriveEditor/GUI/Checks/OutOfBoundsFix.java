package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeleteNodeButton;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import javax.swing.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedList;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapImage.pdaImage;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.MultiSelectManager.clearMultiSelection;
import static AutoDriveEditor.Managers.MultiSelectManager.selectOnly;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;

//
// Feature Commit by @rheational ( https://github.com/rhaetional )
// Fixes issue #57 ( https://github.com/KillBait/AutoDrive_Course_Editor/issues/57 )
//

/**
 * Brings back nodes that lie beyond the map edge: every node whose X or Z is outside
 * ±(map image half size × map scale) metres moves to the map centre (X 0, Z 0), keeping its
 * height, as one undo step.
 */
public final class OutOfBoundsFix {

    private OutOfBoundsFix() {}

    /** Half the map size in metres along X, the out-of-bounds limit. */
    public static int halfExtentX() { return (pdaImage.getWidth() / 2) * mapScale; }

    /** Half the map size in metres along Z. */
    public static int halfExtentZ() { return (pdaImage.getHeight() / 2) * mapScale; }

    /** Asks for confirmation with the bounds, then moves the nodes, selects them and centres the view on them. */
    public static void confirmAndCentre() {
        if (roadMap == null || pdaImage == null) return;
        int halfX = halfExtentX(), halfZ = halfExtentZ();
        String bounds = String.format("\n    X: %d to %d\n    Z: %d to %d", -halfX, halfX, -halfZ, halfZ);
        int result = JOptionPane.showConfirmDialog(editor, getLocaleString("dialog_fix_out-of-bound_nodes") + bounds, "AutoDrive Editor", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            LOG.info("Cancelled out-of-bound node fix.");
            return;
        }
        ChangeManager.Changeable change = moveToCentre(RoadMap.networkNodesList, halfX, halfZ);
        if (change == null) return;
        changeManager.addChangeable(change);
        List<MapNode> moved = new ArrayList<>(change.getChangedNodes());
        LOG.info("Moved {} out-of-bounds node(s) to the map centre", moved.size());
        setStale(true);
        selectOnly(moved);
        getMapPanel().centreNodeInMapPanel(moved.get(0));
    }

    /** The nodes Delete removes: every out-of-bounds network node, hidden ones included. */
    public static List<MapNode> nodesToDelete(Collection<MapNode> nodes, int halfX, int halfZ) {
        return NetworkChecks.outOfBounds(NetworkSnapshot.of(nodes), halfX, halfZ).nodes;
    }

    /** Asks for confirmation, then deletes the out-of-bounds nodes and their connections, in one undo step. */
    public static void confirmAndDelete() {
        if (roadMap == null || pdaImage == null) return;
        ArrayList<MapNode> doomed = new ArrayList<>(nodesToDelete(RoadMap.networkNodesList, halfExtentX(), halfExtentZ()));
        if (doomed.isEmpty()) return;
        String message = String.format(getLocaleString(doomed.size() == 1 ? "dialog_delete_out-of-bound_nodes_one" : "dialog_delete_out-of-bound_nodes"), doomed.size());
        int result = JOptionPane.showConfirmDialog(editor, message, "AutoDrive Editor", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;
        clearMultiSelection();
        SnapShot snapShot = new SnapShot(doomed);
        changeManager.addChangeable(new DeleteNodeButton.DeleteNodeChanger(snapShot));
        suspendAutoSaving();
        snapShot.removeOriginalNodes();
        getMapPanel().hoveredNode = null;
        setStale(true);
        resumeAutoSaving();
        LOG.info("Deleted {} out-of-bounds node(s)", doomed.size());
        getMapPanel().repaint();
    }

    /**
     * Moves the nodes beyond ±halfX / ±halfZ (the rule of {@link NetworkChecks#outOfBounds}) to
     * X 0, Z 0.
     *
     * @return the undo step, or null when no node was out of bounds
     */
    public static ChangeManager.Changeable moveToCentre(Collection<MapNode> nodes, int halfX, int halfZ) {
        List<MapNode> outside = NetworkChecks.outOfBounds(NetworkSnapshot.of(nodes), halfX, halfZ).nodes;
        if (outside.isEmpty()) return null;
        CoordinateChanger coordChanger = new CoordinateChanger();
        for (MapNode node : outside) {
            if (EXPERIMENTAL) LOG.info("## fixOutOfBoundsNodes() ## found out-of-bounds node: ID={}, X={}, Y={}, Z={}", node.id, node.x, node.y, node.z);
            coordChanger.addCoordinateChange(node, 0, node.y, 0);
            node.x = 0.0;
            node.z = 0.0;
        }
        return coordChanger;
    }

    /**
     * Coordinate changer is a generic class to incrementally store arbitrary changes to the coordinates of
     * multiple nodes.
     */
    private static class CoordinateChanger  implements ChangeManager.Changeable {
        private final Boolean isStale;
        private final LinkedList<Coordinates> nodeList;

        public CoordinateChanger(){
            super();
            this.isStale = isStale();
            this.nodeList = new LinkedList<>();
        }

        public void addCoordinateChange(MapNode node, double newX, double newY, double newZ) {
            this.nodeList.add(new Coordinates(node, newX, newY, newZ));
        }

        @Override
        public Collection<MapNode> getChangedNodes() {
            List<MapNode> nodes = new ArrayList<>();
            for (Coordinates stored : nodeList) nodes.add(stored.mapNode);
            return nodes;
        }

        public void undo() {
            suspendAutoSaving();
            for (Coordinates storedNode : nodeList) {
                storedNode.mapNode.x -= storedNode.diffX;
                storedNode.mapNode.y -= storedNode.diffY;
                storedNode.mapNode.z -= storedNode.diffZ;
            }
            setStale(this.isStale);
            resumeAutoSaving();
            getMapPanel().repaint();
        }

        public void redo() {
            suspendAutoSaving();
            for (Coordinates storedNode : nodeList) {
                storedNode.mapNode.x += storedNode.diffX;
                storedNode.mapNode.y += storedNode.diffY;
                storedNode.mapNode.z += storedNode.diffZ;
            }
            setStale(true);
            resumeAutoSaving();
            getMapPanel().repaint();
        }

        private static class Coordinates {
            private final MapNode mapNode;
            private final double diffX;
            private final double diffY;
            private final double diffZ;

            public Coordinates(MapNode node, double newX, double newY, double newZ) {
                // Reference to node
                this.mapNode = node;
                // store difference in coordinates
                this.diffX = newX - node.x;
                this.diffY = newY - node.y;
                this.diffZ = newZ - node.z;
            }
        }
    }
}
