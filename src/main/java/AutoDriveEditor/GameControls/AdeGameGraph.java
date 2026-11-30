package AutoDriveEditor.GameControls;

import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.Classes.Snapping.MapNodeSnapping;
import AutoDriveEditor.Classes.Snapping.NodeSnapper;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton.AddNodeChanger;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton.InsertNodeChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeleteNodeButton.DeleteNodeChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Markers.AddMarkerButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Markers.DeleteMarkerButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Markers.EditMarkerButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;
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
import static AutoDriveEditor.GUI.Menus.EditorMenu.updateEditMenu;
import static AutoDriveEditor.Managers.MultiSelectManager.addToMultiSelectList;
import static AutoDriveEditor.Managers.MultiSelectManager.multiSelectList;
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

    // the nodes of the current drag, the grabbed one first, and where they started (x, y, z)
    private List<MapNode> moveNodes = new ArrayList<>();
    private double[][] moveStart = new double[0][];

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
    public void selectNodes(List<MapNode> nodes) {
        for (ButtonManager.ButtonInterface b : buttonManager.getPanelGroup("Nodes")) {
            if (b instanceof MultiSelectButton) {
                if (buttonManager.getCurrentButton() != b) buttonManager.makeCurrent(((MultiSelectButton) b).buttonNode);
                break;
            }
        }
        for (MapNode node : nodes) if (node.isSelectable()) addToMultiSelectList(node);
        updateEditMenu();
        getMapPanel().repaint();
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
        if (node.hasMapMarker()) {
            EditMarkerButton.editMarker(node);
        } else {
            AddMarkerButton add = markerTool(AddMarkerButton.class);
            if (add != null) add.showNewMarkerDialog(node);
        }
        getMapPanel().repaint();
    }

    @Override
    public void deleteMarker(MapNode node) {
        if (!node.hasMapMarker()) return;
        DeleteMarkerButton delete = markerTool(DeleteMarkerButton.class);
        if (delete != null) delete.removeMarkerFromNode(node);
    }

    // Act on this very node through the marker tools, so the dialogs and undo steps stay the
    // tools' own. A replayed click would hit-test again and could land on an overlapping node.
    private static <T> T markerTool(Class<T> type) {
        for (ButtonManager.ButtonInterface button : buttonManager.getPanelGroup("Markers")) {
            if (type.isInstance(button)) return type.cast(button);
        }
        return null;
    }

    @Override
    public void startMove(MapNode node) {
        List<MapNode> selection = new ArrayList<>();
        for (MapNode n : multiSelectList) if (n.isMapNode()) selection.add(n);
        moveNodes = MoveGroup.nodesToMove(node, selection);
        moveStart = new double[moveNodes.size()][];
        for (int i = 0; i < moveNodes.size(); i++) {
            MapNode n = moveNodes.get(i);
            moveStart[i] = new double[]{n.x, n.y, n.z};
        }
        nodeSnap = null;
        nodeSnapper = bNodeSnapEnabled ? MapNodeSnapping.build(moveNodes).setMovingNode(node) : null;
    }

    @Override
    public void moveNode(MapNode node, double worldX, double worldZ, boolean keepHeight) {
        if (nodeSnapper != null) {
            MapNodeSnapping.track(nodeSnapper, worldX, worldZ, nodeSnapBypass);
            nodeSnap = nodeSnapper.snap(worldX, worldZ, MapNodeSnapping.toleranceWorld(), nodeSnapBypass, MapNodeSnapping.acquired());
            worldX = nodeSnap.x;
            worldZ = nodeSnap.z;
        }
        node.x = limitDoubleToDecimalPlaces(worldX, 3, RoundingMode.HALF_UP);
        node.z = limitDoubleToDecimalPlaces(worldZ, 3, RoundingMode.HALF_UP);
        if (!keepHeight && nodeSnap != null && nodeSnap.kind == NodeSnapper.Kind.NODE) {
            // superposed on another node: take its height
            node.y = nodeSnap.target.y;
        } else {
            node.y = heightAt(node, moveStart[0][1], keepHeight);
        }
        // the rest of the selection follows the grabbed node
        double dx = node.x - moveStart[0][0];
        double dz = node.z - moveStart[0][2];
        for (int i = 1; i < moveNodes.size(); i++) {
            MapNode n = moveNodes.get(i);
            n.x = limitDoubleToDecimalPlaces(moveStart[i][0] + dx, 3, RoundingMode.HALF_UP);
            n.z = limitDoubleToDecimalPlaces(moveStart[i][2] + dz, 3, RoundingMode.HALF_UP);
            n.y = heightAt(n, moveStart[i][1], keepHeight);
        }
        getMapPanel().repaint();
    }

    private static double heightAt(MapNode node, double startY, boolean keepHeight) {
        double terrainY = getYValueFromHeightMap(node.x, node.z);
        // without a heightmap the editor returns -1: keep the height then
        return (keepHeight || terrainY == -1) ? startY : limitDoubleToDecimalPlaces(terrainY, 3, RoundingMode.HALF_UP);
    }

    @Override
    public void finishMove(MapNode node) {
        nodeSnapper = null;
        nodeSnap = null;
        MapNodeSnapping.endGesture();
        boolean moved = false;
        for (int i = 0; i < moveNodes.size(); i++) {
            MapNode n = moveNodes.get(i);
            if (n.x != moveStart[i][0] || n.y != moveStart[i][1] || n.z != moveStart[i][2]) moved = true;
        }
        if (!moved) return;
        for (MapNode n : moveNodes) checkAreaForNodeOverlap(n);
        commit(new MoveChanger(moveNodes, moveStart));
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

    /** Moves a group of nodes back and forth as one undo step. */
    static class MoveChanger implements ChangeManager.Changeable {
        private final List<MapNode> nodes;
        private final double[][] before;
        private final double[][] after;
        private final boolean isStale;

        MoveChanger(List<MapNode> nodes, double[][] before) {
            this.nodes = new ArrayList<>(nodes);
            this.before = before;
            this.after = new double[nodes.size()][];
            for (int i = 0; i < nodes.size(); i++) {
                MapNode n = nodes.get(i);
                after[i] = new double[]{n.x, n.y, n.z};
            }
            this.isStale = isStale();
        }

        @Override
        public Collection<MapNode> getChangedNodes() { return nodes; }

        private void set(double[][] positions) {
            for (int i = 0; i < nodes.size(); i++) {
                MapNode n = nodes.get(i);
                n.x = positions[i][0];
                n.y = positions[i][1];
                n.z = positions[i][2];
                checkAreaForNodeOverlap(n);
            }
            getMapPanel().repaint();
        }

        public void undo() {
            set(before);
            setStale(isStale);
        }

        public void redo() {
            set(after);
            setStale(true);
        }
    }
}
