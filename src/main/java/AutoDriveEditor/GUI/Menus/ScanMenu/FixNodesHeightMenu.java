package AutoDriveEditor.GUI.Menus.ScanMenu;

import AutoDriveEditor.GUI.Menus.JMenuItemBase;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.Managers.ChangeManager;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.ToDoubleBiFunction;

import static AutoDriveEditor.AutoDriveEditor.changeManager;
import static AutoDriveEditor.AutoDriveEditor.editor;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapPanel.getYValueFromHeightMap;
import static AutoDriveEditor.GUI.MapPanel.isStale;
import static AutoDriveEditor.GUI.MapPanel.roadMap;
import static AutoDriveEditor.GUI.MapPanel.setStale;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.MultiSelectManager.selectOnly;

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
                int fixedNodes = applyHeightFix(MapPanel::getYValueFromHeightMap);
                LOG.info("Fixed height of {} node(s)", fixedNodes);
            } else {
                LOG.info("Cancelled node fix");
            }
        }
    }

    /**
     * Fixes every invalid node of the network as one undo step and selects the fixed nodes,
     * so the user sees which ones moved.
     *
     * @return the number of fixed nodes
     */
    public static int applyHeightFix(ToDoubleBiFunction<Double, Double> heightLookup) {
        boolean wasStale = isStale();
        List<NodeHeightChange> changes = fixNodes(RoadMap.networkNodesList, heightLookup);
        if (!changes.isEmpty()) {
            HeightFixChanger changer = new HeightFixChanger(changes, wasStale);
            changeManager.addChangeable(changer);
            selectOnly(new ArrayList<>(changer.getChangedNodes()));
            setStale(true);
            getMapPanel().repaint();
        }
        return changes.size();
    }

    public static boolean isNodeHeightInvalid(double nodeY, double heightMapY) {
        // getYValueFromHeightMap() returns -1 when there is no heightmap to fix against
        if (!Double.isFinite(heightMapY) || heightMapY < 0) return false;
        if (!Double.isFinite(nodeY) || nodeY <= 0) return true;
        return nodeY < heightMapY - BELOW_TERRAIN_THRESHOLD;
    }

    public static List<NodeHeightChange> fixNodes(Iterable<MapNode> nodes, ToDoubleBiFunction<Double, Double> heightLookup) {
        List<NodeHeightChange> changes = new ArrayList<>();
        for (MapNode node : nodes) {
            double heightMapY = heightLookup.applyAsDouble(node.x, node.z);
            if (isNodeHeightInvalid(node.y, heightMapY)) {
                changes.add(new NodeHeightChange(node, node.y, heightMapY));
                node.y = heightMapY;
            }
        }
        return changes;
    }

    public static class NodeHeightChange {
        final MapNode node;
        final double oldY;
        final double newY;

        NodeHeightChange(MapNode node, double oldY, double newY) {
            this.node = node;
            this.oldY = oldY;
            this.newY = newY;
        }
    }

    // One undo entry covering every node fixed by a single run of the menu item.
    public static class HeightFixChanger implements ChangeManager.Changeable {
        private final List<NodeHeightChange> changes;
        private final boolean wasStale;

        public HeightFixChanger(List<NodeHeightChange> changes, boolean wasStale) {
            this.changes = changes;
            this.wasStale = wasStale;
        }

        @Override
        public Collection<MapNode> getChangedNodes() {
            List<MapNode> nodes = new ArrayList<>();
            for (NodeHeightChange c : changes) nodes.add(c.node);
            return nodes;
        }

        void applyOldHeights() { for (NodeHeightChange c : changes) c.node.y = c.oldY; }

        void applyNewHeights() { for (NodeHeightChange c : changes) c.node.y = c.newY; }

        @Override
        public void undo() {
            applyOldHeights();
            setStale(wasStale);
            getMapPanel().repaint();
        }

        @Override
        public void redo() {
            applyNewHeights();
            setStale(true);
            getMapPanel().repaint();
        }
    }
}
