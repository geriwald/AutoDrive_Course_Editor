package AutoDriveEditor.GameControls;

import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.Classes.Snapping.MapNodeSnapping;
import AutoDriveEditor.Classes.Snapping.NodeSnapper;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton.AddNodeChanger;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton.InsertNodeChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeleteNodeButton.DeleteNodeChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SwapNodePriorityButton.NodePriorityChanger;
import AutoDriveEditor.Managers.ButtonManager;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static AutoDriveEditor.AutoDriveEditor.changeManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.Util_Classes.MathUtils.limitDoubleToDecimalPlaces;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.Managers.ScanManager.checkAreaForNodeOverlap;
import static AutoDriveEditor.RoadNetwork.MapNode.*;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;
import static AutoDriveEditor.XMLConfig.EditorXML.bNodeSnapEnabled;

/**
 * {@link GameGraph} over the editor's road network. Every change records one
 * undo step, reusing the editor's own changers where they exist.
 */
public class AdeGameGraph implements GameGraph<MapNode> {

    private double moveStartX, moveStartY, moveStartZ;

    // snap to nodes during a drag: built when the move starts, without the moving node
    private NodeSnapper<MapNode> nodeSnapper;
    private NodeSnapper.SnapResult<MapNode> nodeSnap;
    private boolean nodeSnapBypass;

    /** Alt held during the drag: place freely. */
    public void setNodeSnapBypass(boolean bypass) { nodeSnapBypass = bypass; }

    /** The snap applied by the last move step, for the guides; null when none. */
    public NodeSnapper.SnapResult<MapNode> getNodeSnap() { return nodeSnapper != null ? nodeSnap : null; }

    @Override
    public List<MapNode> outgoing(MapNode node) { return node.outgoing; }

    @Override
    public List<MapNode> incoming(MapNode node) { return node.incoming; }

    @Override
    public boolean exists(MapNode node) {
        return RoadMap.networkNodesList != null && RoadMap.networkNodesList.contains(node);
    }

    @Override
    public boolean isSubprio(MapNode node) { return node.flag == NODE_FLAG_SUBPRIO; }

    @Override
    public void toggleConnection(MapNode start, MapNode end, boolean reverse, boolean dual) {
        ConnectionStateChanger changer = new ConnectionStateChanger(List.of(start, end));
        GameConnections.toggle(this, start, end, reverse, dual);
        changer.captureAfter();
        commit(changer);
    }

    @Override
    public MapNode createNode(double worldX, double worldZ, boolean subprio, MapNode connectFrom, boolean reverse, boolean dual) {
        if (roadMap == null) return null;
        suspendAutoSaving();
        // editor addition: on a connection, the node is inserted on it and splits it
        ConnectionSplitter.Hit hit = AddNodeBaseButton.connectionHitAt(worldX, worldZ);
        if (hit != null) {
            worldX = hit.x;
            worldZ = hit.z;
        }
        double y = limitDoubleToDecimalPlaces(hit != null ? hit.y() : getYValueFromHeightMap(worldX, worldZ), 3, RoundingMode.HALF_UP);
        MapNode newNode = createNewNetworkNode(worldX, y, worldZ, subprio ? NODE_FLAG_SUBPRIO : NODE_FLAG_REGULAR, false);
        AddNodeChanger addNode = new AddNodeChanger(newNode);
        ChangeManager.Changeable changer = hit != null
                ? new InsertNodeChanger(addNode, ConnectionSplitter.split(hit.start, hit.end, newNode))
                : addNode;
        // the split already links the new node to the chain start when the click was on one of its connections
        boolean linkedBySplit = connectFrom != null && (connectFrom.outgoing.contains(newNode) || newNode.outgoing.contains(connectFrom));
        if (connectFrom != null && !linkedBySplit) {
            ConnectionStateChanger connection = new ConnectionStateChanger(List.of(connectFrom, newNode));
            GameConnections.toggle(this, connectFrom, newNode, reverse, dual);
            connection.captureAfter();
            changer = new CompositeChanger(changer, connection);
        }
        checkAreaForNodeOverlap(newNode);
        resumeAutoSaving();
        commit(changer);
        return newNode;
    }

    @Override
    public void deleteNodes(List<MapNode> nodes) {
        ArrayList<MapNode> deletable = new ArrayList<>();
        for (MapNode node : nodes) if (node.canDelete()) deletable.add(node);
        if (deletable.isEmpty()) return;
        suspendAutoSaving();
        SnapShot snapShot = new SnapShot(deletable);
        changeManager.addChangeable(new DeleteNodeChanger(snapShot));
        snapShot.removeOriginalNodes();
        if (deletable.contains(getMapPanel().hoveredNode)) getMapPanel().hoveredNode = null;
        setStale(true);
        resumeAutoSaving();
        getMapPanel().repaint();
    }

    @Override
    public void toggleSubprio(MapNode node) {
        if (!node.isMapNode()) return;
        node.flag = 1 - node.flag;
        commit(new NodePriorityChanger(node));
    }

    @Override
    public void setSubprio(List<MapNode> nodes, boolean subprio) {
        ArrayList<MapNode> changed = new ArrayList<>();
        int wanted = subprio ? NODE_FLAG_SUBPRIO : NODE_FLAG_REGULAR;
        for (MapNode node : nodes) {
            if (node.isMapNode() && node.flag != wanted) {
                node.flag = wanted;
                changed.add(node);
            }
        }
        if (!changed.isEmpty()) commit(new NodePriorityChanger(changed));
    }

    @Override
    public void setSectionDirection(List<MapNode> section, int direction) {
        ConnectionStateChanger changer = new ConnectionStateChanger(section);
        for (int i = 0; i < section.size() - 1; i++) {
            GameConnections.setDirection(this, section.get(i), section.get(i + 1), direction);
        }
        changer.captureAfter();
        commit(changer);
    }

    @Override
    public void addOrEditMarker(MapNode node) {
        clickMarkerButton(node.hasMapMarker() ? "EditMarkerButton" : "AddMarkerButton", node);
    }

    @Override
    public void deleteMarker(MapNode node) {
        if (node.hasMapMarker()) clickMarkerButton("DeleteMarkerButton", node);
    }

    // The marker tools act on a left click on the node: replay one, so the
    // dialogs and undo steps stay exactly the tools' own.
    private void clickMarkerButton(String buttonID, MapNode node) {
        for (ButtonManager.ButtonInterface button : buttonManager.getPanelGroup("Markers")) {
            if (button.getButtonID().equals(buttonID)) {
                Point p = worldPosToScreenPos(node.x, node.z);
                button.mouseClicked(new MouseEvent(getMapPanel(), MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(),
                        0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
                getMapPanel().repaint();
                return;
            }
        }
    }

    @Override
    public void startMove(MapNode node) {
        moveStartX = node.x;
        moveStartY = node.y;
        moveStartZ = node.z;
        nodeSnap = null;
        nodeSnapper = bNodeSnapEnabled ? MapNodeSnapping.build(List.of(node)) : null;
    }

    @Override
    public void moveNode(MapNode node, double worldX, double worldZ, boolean keepHeight) {
        if (nodeSnapper != null) {
            nodeSnap = nodeSnapper.snap(worldX, worldZ, MapNodeSnapping.toleranceWorld(), nodeSnapBypass);
            worldX = nodeSnap.x;
            worldZ = nodeSnap.z;
        }
        node.x = limitDoubleToDecimalPlaces(worldX, 3, RoundingMode.HALF_UP);
        node.z = limitDoubleToDecimalPlaces(worldZ, 3, RoundingMode.HALF_UP);
        if (!keepHeight && nodeSnap != null && nodeSnap.kind == NodeSnapper.Kind.NODE) {
            // superposed on another node: take its height
            node.y = nodeSnap.target.y;
        } else {
            double terrainY = getYValueFromHeightMap(node.x, node.z);
            // without a heightmap the editor returns -1: keep the height then
            node.y = (keepHeight || terrainY == -1) ? moveStartY : limitDoubleToDecimalPlaces(terrainY, 3, RoundingMode.HALF_UP);
        }
        getMapPanel().repaint();
    }

    @Override
    public void finishMove(MapNode node) {
        nodeSnapper = null;
        nodeSnap = null;
        if (node.x == moveStartX && node.y == moveStartY && node.z == moveStartZ) return;
        checkAreaForNodeOverlap(node);
        commit(new MoveChanger(node, moveStartX, moveStartY, moveStartZ));
    }

    private void commit(ChangeManager.Changeable changer) {
        changeManager.addChangeable(changer);
        setStale(true);
        getMapPanel().repaint();
    }

    //
    // Undo steps
    //

    /** Restores the connection lists of a few nodes, as they were before and after a change. */
    static class ConnectionStateChanger implements ChangeManager.Changeable {
        private final Map<MapNode, List<MapNode>[]> before = new LinkedHashMap<>();
        private final Map<MapNode, List<MapNode>[]> after = new LinkedHashMap<>();
        private final boolean isStale;

        ConnectionStateChanger(List<MapNode> nodes) {
            for (MapNode node : nodes) before.put(node, copy(node));
            this.isStale = isStale();
        }

        @Override
        public Collection<MapNode> getChangedNodes() { return before.keySet(); }

        void captureAfter() {
            for (MapNode node : before.keySet()) after.put(node, copy(node));
        }

        @SuppressWarnings("unchecked")
        private static List<MapNode>[] copy(MapNode node) {
            return new List[]{new ArrayList<>(node.incoming), new ArrayList<>(node.outgoing)};
        }

        private static void apply(Map<MapNode, List<MapNode>[]> state) {
            for (Map.Entry<MapNode, List<MapNode>[]> entry : state.entrySet()) {
                MapNode node = entry.getKey();
                node.incoming.clear();
                node.incoming.addAll(entry.getValue()[0]);
                node.outgoing.clear();
                node.outgoing.addAll(entry.getValue()[1]);
            }
        }

        public void undo() {
            apply(before);
            setStale(isStale);
            getMapPanel().repaint();
        }

        public void redo() {
            apply(after);
            setStale(true);
            getMapPanel().repaint();
        }
    }

    /** Several changes undone and redone as one step. */
    static class CompositeChanger implements ChangeManager.Changeable {
        private final ChangeManager.Changeable[] steps;

        CompositeChanger(ChangeManager.Changeable... steps) { this.steps = steps; }

        public void undo() { for (int i = steps.length - 1; i >= 0; i--) steps[i].undo(); }

        public void redo() { for (ChangeManager.Changeable step : steps) step.redo(); }

        @Override
        public Collection<MapNode> getChangedNodes() {
            Set<MapNode> nodes = new LinkedHashSet<>();
            for (ChangeManager.Changeable step : steps) nodes.addAll(step.getChangedNodes());
            return nodes;
        }

        @Override
        public Collection<MapNode> getNeighbourNodes() {
            Set<MapNode> nodes = new LinkedHashSet<>();
            for (ChangeManager.Changeable step : steps) nodes.addAll(step.getNeighbourNodes());
            return nodes;
        }
    }

    static class MoveChanger implements ChangeManager.Changeable {
        private final MapNode node;
        private final double oldX, oldY, oldZ, newX, newY, newZ;
        private final boolean isStale;

        MoveChanger(MapNode node, double oldX, double oldY, double oldZ) {
            this.node = node;
            this.oldX = oldX;
            this.oldY = oldY;
            this.oldZ = oldZ;
            this.newX = node.x;
            this.newY = node.y;
            this.newZ = node.z;
            this.isStale = isStale();
        }

        @Override
        public Collection<MapNode> getChangedNodes() { return List.of(node); }

        private void set(double x, double y, double z) {
            node.x = x;
            node.y = y;
            node.z = z;
            checkAreaForNodeOverlap(node);
            getMapPanel().repaint();
        }

        public void undo() {
            set(oldX, oldY, oldZ);
            setStale(isStale);
        }

        public void redo() {
            set(newX, newY, newZ);
            setStale(true);
        }
    }
}
