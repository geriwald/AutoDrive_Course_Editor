package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.Classes.Util_Classes.ExceptionUtils;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.PathNodeRemover;
import AutoDriveEditor.XMLConfig.ToolSettings;
import AutoDriveEditor.XMLConfig.ToolSettings.NodeType;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static AutoDriveEditor.AutoDriveEditor.changeManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.isStale;
import static AutoDriveEditor.GUI.MapPanel.setStale;
import static AutoDriveEditor.GUI.TextPanel.showToolState;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.NEW_NODE_SHORTCUT;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_CONTROL_NODE;
import static AutoDriveEditor.RoadNetwork.RoadMap.showMismatchedIDError;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;

/**
 * The Node tool (replaces Add node and Toggle priority). The Tool panel's node type T, shared
 * with the Link tool, is what it works with: a click on the map makes a node of type T, a click
 * on a link inserts one, a click on a node gives it type T, an area gives every node in it type T.
 * N turns the tool on, and switches T while it is on. Ctrl + click on a node removes it from its
 * path, linking its two neighbours ({@link PathNodeRemover}).
 */
public class NodeButton extends AddNodeBaseButton {

    public NodeButton(JPanel panel) {
        // one fixed icon: a toolbar icon never follows the tool's settings (spec 3.1)
        ScaleAnimIcon icon = createScaleAnimIcon(BUTTON_ADD_NODE_REGULAR_ICON, false);
        button = createAnimToggleButton(icon, panel, null, null, false, false, this);
        // the tooltip names the type a click makes, whichever panel or key changed it
        ToolSettings.addListener(() -> SwingUtilities.invokeLater(this::updateTooltip));
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this::ctrlKey);
    }

    @Override
    public ToolControls controls() {
        return ToolControls.builder()
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_node_click"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_node_alt_click", "Alt"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "controls_node_ctrl_click", "Ctrl"))
                .row(new GestureRow(GestureRow.Mouse.LEFT_DRAG, "controls_node_drag"))
                .row(GestureRow.keys("controls_node_key", "N"))
                .row(ToolControls.moveRow())
                .row(new GestureRow(GestureRow.Mouse.RIGHT_CLICK, ToolControls.BACK_RIGHT_CLICK))
                .row(GestureRow.keys(ToolControls.BACK_ESC, "Esc"))
                .build();
    }

    @Override
    public String getButtonID() { return "NodeButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Nodes"; }

    @Override
    public Boolean useMultiSelection() { return true; }

    @Override
    public Boolean previewNodeSelectionChange() { return true; }

    @Override
    public Boolean addSelectedToMultiSelectList() { return false; }

    @Override
    public Boolean ignoreDeselect() { return true; }

    @Override
    protected int newNodeFlag() { return ToolSettings.getNodeType().flag(); }

    @Override
    protected void switchMode() {
        ToolSettings.setNodeType(ToolSettings.getNodeType() == NodeType.MAIN ? NodeType.SECONDARY : NodeType.MAIN);
        if (button.isSelected()) showToolState(stateText());
        getMapPanel().repaint();
    }

    @Override
    protected boolean actsOnNodes() { return true; }

    @Override
    protected boolean nodeClicked(MapNode node) {
        if (node.flag == NODE_FLAG_CONTROL_NODE || !node.isSelectable()) return false;
        List<MapNode> one = new ArrayList<>();
        one.add(node);
        if (retype(one).isEmpty()) {
            showToolState(getLocaleString("toolbar_nodes_node_already_infotext").replace("{type}", typeName()));
        }
        return true;
    }

    /** Ctrl + click on a node removes it from its path; off the nodes it does nothing. */
    @Override
    protected boolean ctrlClicked(MapNode node) {
        if (node == null || !node.isMapNode() || !node.isSelectable()) return true;
        PathNodeRemover.Check check = PathNodeRemover.check(node, LinkButton.pendingNodes());
        if (check.refusal != null) {
            showToolState(refusalText(check));
            return true;
        }
        suspendAutoSaving();
        PathNodeRemover.Removal removal = PathNodeRemover.remove(node, LinkButton.pendingNodes());
        changeManager.addChangeable(new RemoveFromPathChanger(removal));
        if (node == getMapPanel().hoveredNode) getMapPanel().hoveredNode = null;
        targetNode = null;
        setStale(true);
        resumeAutoSaving();
        showToolState(getLocaleString("toolbar_nodes_node_removed_infotext"));
        getMapPanel().repaint();
        return true;
    }

    /** True while Ctrl is held over a node: the click would remove it, so the tool previews that. */
    public boolean isRemovalPreview() {
        return ctrlDown && targetNode != null && buttonManager.getCurrentButton() == this;
    }

    /** The hover box would cover the "-" badge and hide what Ctrl + click does. */
    @Override
    public boolean hidesHoverBox() { return isRemovalPreview(); }

    /** With Ctrl held, a "-" beside a node that can be removed, and nothing beside one that cannot. */
    @Override
    protected boolean drawTargetPreview(Graphics g, MapNode target) {
        if (!isRemovalPreview()) return false;
        if (target.isMapNode() && target.isSelectable() && PathNodeRemover.check(target, LinkButton.pendingNodes()).refusal == null) {
            drawRemoveIndicator(g, target);
        }
        return true;
    }

    /**
     * Follows Ctrl pressed or released without a mouse move, so the preview starts and ends with
     * the key. Never consumes the event.
     */
    public boolean ctrlKey(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.VK_CONTROL || buttonManager.getCurrentButton() != this) return false;
        if (e.getID() != KeyEvent.KEY_PRESSED && e.getID() != KeyEvent.KEY_RELEASED) return false;
        boolean down = e.getID() == KeyEvent.KEY_PRESSED;
        if (down != ctrlDown) {
            ctrlDown = down;
            getMapPanel().repaint();
        }
        return false;
    }

    private static String refusalText(PathNodeRemover.Check check) {
        String reason;
        switch (check.refusal) {
            case NOT_TWO_NEIGHBOURS:
                reason = check.neighbours == 0 ? getLocaleString("toolbar_nodes_node_remove_no_links")
                        : check.neighbours == 1 ? getLocaleString("toolbar_nodes_node_remove_path_end")
                        : getLocaleString("toolbar_nodes_node_remove_junction").replace("{n}", String.valueOf(check.neighbours));
                break;
            case DIFFERENT_TYPES: reason = getLocaleString("toolbar_nodes_node_remove_different_types"); break;
            case OPPOSITE_DIRECTIONS: reason = getLocaleString("toolbar_nodes_node_remove_opposite_directions"); break;
            case NEIGHBOURS_LINKED: reason = getLocaleString("toolbar_nodes_node_remove_neighbours_linked"); break;
            case DESTINATION: reason = getLocaleString("toolbar_nodes_node_remove_destination"); break;
            default: reason = getLocaleString("toolbar_nodes_node_remove_pending"); break;
        }
        return getLocaleString("toolbar_nodes_node_remove_refused").replace("{reason}", reason);
    }

    @Override
    public void onMultiSelectOneTime(ArrayList<MapNode> nodeList) {
        // the area only picks the targets: the selection is left as it was
        retype(nodeList);
    }

    /**
     * Gives the nodes the panel's type as one undo step; nodes that have it already, control
     * nodes and hidden nodes are left alone. AutoDrive's other flag bits are kept.
     * @return the nodes that changed
     */
    public List<MapNode> retype(List<MapNode> nodes) {
        boolean secondary = ToolSettings.getNodeType() == NodeType.SECONDARY;
        ArrayList<MapNode> changing = new ArrayList<>();
        for (MapNode node : nodes) {
            if (node.flag == NODE_FLAG_CONTROL_NODE || !node.isSelectable()) continue;
            if (MapNode.isSubprio(node.flag) != secondary) changing.add(node);
        }
        if (changing.isEmpty()) return changing;
        suspendAutoSaving();
        changeManager.addChangeable(new NodePriorityChanger(changing));
        for (MapNode node : changing) node.flag = MapNode.toggleSubprio(node.flag);
        setStale(true);
        resumeAutoSaving();
        getMapPanel().repaint();
        return changing;
    }

    private static String typeName() {
        return getLocaleString(ToolSettings.getNodeType() == NodeType.SECONDARY ? "toolpanel_node_type_secondary" : "toolpanel_node_type_main");
    }

    @Override
    public String getInfoText() {
        return getLocaleString("toolbar_nodes_node_infotext").replace("{type}", typeName());
    }

    @Override
    public boolean usesNodeType() { return true; }

    @Override
    protected ShortcutManager.ShortcutID toolTipShortcut() { return ShortcutManager.ShortcutID.NEW_NODE_SHORTCUT; }

    /** Removes a node from its path (A-N-B becomes A-B); undo puts the node and both links back. */
    public static class RemoveFromPathChanger implements ChangeManager.Changeable {

        private final PathNodeRemover.Removal removal;
        private final boolean isStale;

        public RemoveFromPathChanger(PathNodeRemover.Removal removal) {
            this.removal = removal;
            this.isStale = isStale();
        }

        @Override
        public Collection<MapNode> getChangedNodes() { return Collections.singletonList(removal.getNode()); }

        @Override
        public Collection<MapNode> getNeighbourNodes() { return removal.getNeighbours(); }

        public void undo() {
            suspendAutoSaving();
            try {
                removal.undo();
            } catch (ExceptionUtils.MismatchedIdException e) {
                showMismatchedIDError("RemoveFromPathChanger.undo()", e);
            }
            setStale(this.isStale);
            resumeAutoSaving();
            getMapPanel().repaint();
        }

        public void redo() {
            suspendAutoSaving();
            removal.redo();
            setStale(true);
            resumeAutoSaving();
            getMapPanel().repaint();
        }
    }

    /** Swaps the main / secondary bit of the nodes; undo and redo swap it back and forth. */
    public static class NodePriorityChanger implements ChangeManager.Changeable {

        private final LinkedList<MapNode> nodesPriorityChanged;
        private final boolean isStale;

        public NodePriorityChanger(ArrayList<MapNode> mapNodesChanged) {
            this.nodesPriorityChanged = new LinkedList<>(mapNodesChanged);
            this.isStale = isStale();
        }

        public NodePriorityChanger(MapNode nodeToChange) {
            this.nodesPriorityChanged = new LinkedList<>();
            this.nodesPriorityChanged.add(nodeToChange);
            this.isStale = isStale();
        }

        @Override
        public Collection<MapNode> getChangedNodes() { return this.nodesPriorityChanged; }

        private void swap() {
            suspendAutoSaving();
            for (MapNode mapNode : nodesPriorityChanged) mapNode.flag = MapNode.toggleSubprio(mapNode.flag);
            resumeAutoSaving();
            getMapPanel().repaint();
        }

        public void undo() {
            swap();
            setStale(this.isStale);
        }

        public void redo() {
            swap();
            setStale(true);
        }
    }
}
