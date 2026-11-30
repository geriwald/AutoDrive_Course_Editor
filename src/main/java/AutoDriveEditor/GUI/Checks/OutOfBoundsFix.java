package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeleteNodeButton;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import javax.swing.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapImage.pdaImage;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.MultiSelectManager.clearMultiSelection;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;

/**
 * Nodes that lie beyond the map edge: X or Z outside ±(map image half size × map scale) metres.
 * They can be deleted with their connections, as one undo step.
 */
public final class OutOfBoundsFix {

    private OutOfBoundsFix() {}

    /** Half the map size in metres along X, the out-of-bounds limit. */
    public static int halfExtentX() { return (pdaImage.getWidth() / 2) * mapScale; }

    /** Half the map size in metres along Z. */
    public static int halfExtentZ() { return (pdaImage.getHeight() / 2) * mapScale; }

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
}
