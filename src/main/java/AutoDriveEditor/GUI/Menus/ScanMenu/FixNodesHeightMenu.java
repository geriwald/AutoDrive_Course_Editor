package AutoDriveEditor.GUI.Menus.ScanMenu;

import AutoDriveEditor.GUI.Menus.JMenuItemBase;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import javax.swing.*;
import java.awt.event.ActionEvent;

import static AutoDriveEditor.AutoDriveEditor.editor;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapPanel.getYValueFromHeightMap;
import static AutoDriveEditor.GUI.MapPanel.roadMap;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

public class FixNodesHeightMenu extends JMenuItemBase {

    public static JMenuItem menu_FixNodesHeight;

    // A node more than this many metres under the heightmap is treated as invalid.
    // Nodes above the terrain, or less than this below it, are left alone so
    // that bridges, tunnels and underpasses keep their height.
    public static final double BELOW_TERRAIN_THRESHOLD = 2.0;

    public FixNodesHeightMenu() {
        menu_FixNodesHeight = makeMenuItem("menu_scan_fix_node_height", false);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        super.actionPerformed(e);
        if (roadMap != null) {
            int result = JOptionPane.showConfirmDialog(editor, getLocaleString("dialog_fix_node_height"), "AutoDrive Editor", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (result == JOptionPane.OK_OPTION) {
                int fixedNodes = 0;
                for (MapNode node : RoadMap.networkNodesList) {
                    double heightMapY = getYValueFromHeightMap(node.x, node.z);
                    if (isNodeHeightInvalid(node.y, heightMapY)) {
                        node.y = heightMapY;
                        fixedNodes++;
                    }
                }
                LOG.info("Fixed height of {} node(s)", fixedNodes);
            } else {
                LOG.info("Cancelled node fix");
            }
        }
    }

    public static boolean isNodeHeightInvalid(double nodeY, double heightMapY) {
        // getYValueFromHeightMap() returns -1 when there is no heightmap to fix against
        if (!Double.isFinite(heightMapY) || heightMapY < 0) return false;
        if (!Double.isFinite(nodeY) || nodeY <= 0) return true;
        return nodeY < heightMapY - BELOW_TERRAIN_THRESHOLD;
    }
}
