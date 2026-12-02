package AutoDriveEditor.GameControls;

import AutoDriveEditor.Classes.Snapping.MapNodeSnapping;
import AutoDriveEditor.Classes.Snapping.NodeSnapper;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.changeManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.Util_Classes.MathUtils.limitDoubleToDecimalPlaces;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.Managers.MultiSelectManager.multiSelectList;
import static AutoDriveEditor.Managers.ScanManager.checkAreaForNodeOverlap;
import static AutoDriveEditor.RoadNetwork.RoadMap.networkNodesList;
import static AutoDriveEditor.XMLConfig.EditorXML.bGridSnapEnabled;
import static AutoDriveEditor.XMLConfig.EditorXML.bGridSnapSubs;
import static AutoDriveEditor.XMLConfig.EditorXML.bNodeSnapEnabled;

/**
 * {@link GameGraph} over the editor's road network: the right drag move of a node, or of the
 * selection it belongs to, recorded as one undo step.
 */
public class AdeGameGraph implements GameGraph<MapNode> {

    // the nodes of the current drag, the grabbed one first, and where they started (x, y, z)
    private List<MapNode> moveNodes = new ArrayList<>();
    private double[][] moveStart = new double[0][];

    // snap to nodes during a drag: built when the move starts, without the moving node
    private NodeSnapper<MapNode> nodeSnapper;
    private NodeSnapper.SnapResult<MapNode> nodeSnap;
    private boolean nodeSnapBypass;
    private boolean axisLock;

    /** Alt held during the drag: place freely. */
    public void setNodeSnapBypass(boolean bypass) { nodeSnapBypass = bypass; }

    /** The snap applied by the last move step, for the guides; null when none. */
    public NodeSnapper.SnapResult<MapNode> getNodeSnap() { return nodeSnapper != null ? nodeSnap : null; }

    @Override
    public boolean exists(MapNode node) {
        return networkNodesList != null && networkNodesList.contains(node);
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

    /** @return true when the drag under way moves one node alone, not a selection */
    public boolean movesOneNode() { return moveNodes.size() == 1; }

    /** @return where the grabbed node started (x, y, z) */
    public double[] grabbedStart() { return moveStart[0].clone(); }

    /** Puts the moving nodes back where the drag started: the release then records no move. */
    public void restoreStart() {
        for (int i = 0; i < moveNodes.size(); i++) {
            MapNode n = moveNodes.get(i);
            n.x = moveStart[i][0];
            n.y = moveStart[i][1];
            n.z = moveStart[i][2];
        }
    }

    /** Ctrl held during the drag: the move is locked to one axis (spec Q16 a). */
    public void setAxisLock(boolean lock) { axisLock = lock; }

    @Override
    public void moveNode(MapNode node, double worldX, double worldZ, boolean keepHeight) {
        double startX = moveStart[0][0], startZ = moveStart[0][2];
        boolean lockedToX = false, lockedToZ = false;
        if (axisLock) {
            double[] locked = MoveGroup.lockAxis(startX, startZ, worldX, worldZ);
            lockedToX = locked[1] == startZ;
            lockedToZ = !lockedToX;
            worldX = locked[0];
            worldZ = locked[1];
        }
        boolean snappedX = false, snappedZ = false;
        if (nodeSnapper != null) {
            if (axisLock) {
                // a move locked to one axis can only align on that axis
                nodeSnap = nodeSnapper.snapAxisOnly(worldX, worldZ, MapNodeSnapping.toleranceWorld(), nodeSnapBypass, lockedToX, lockedToZ);
            } else {
                MapNodeSnapping.track(nodeSnapper, worldX, worldZ, nodeSnapBypass);
                nodeSnap = nodeSnapper.snap(worldX, worldZ, MapNodeSnapping.toleranceWorld(), nodeSnapBypass, MapNodeSnapping.acquired());
            }
            if (MapNodeSnapping.isActive(nodeSnap)) {
                snappedX = nodeSnap.snappedX;
                snappedZ = nodeSnap.snappedZ;
                if (snappedX) worldX = nodeSnap.x;
                if (snappedZ) worldZ = nodeSnap.z;
            }
        }
        // the grid snaps the axes node snapping left free (spec Q16 b); a locked axis stays put
        if (bGridSnapEnabled && !nodeSnapBypass) {
            double gridX = bGridSnapSubs ? gridSpacingX / (gridSubDivisions + 1) : gridSpacingX;
            double gridZ = bGridSnapSubs ? gridSpacingY / (gridSubDivisions + 1) : gridSpacingY;
            double[] grid = MoveGroup.gridSnap(worldX, worldZ, gridX, gridZ);
            if (!snappedX && !lockedToZ) worldX = grid[0];
            if (!snappedZ && !lockedToX) worldZ = grid[1];
        }
        // no node of the group leaves the map
        double[][] starts = new double[moveNodes.size()][];
        for (int i = 0; i < starts.length; i++) starts[i] = new double[]{moveStart[i][0], moveStart[i][2]};
        double half = 1024 * mapScale;
        double[] offset = MoveGroup.clampOffset(starts, worldX - startX, worldZ - startZ, half, half);
        node.x = limitDoubleToDecimalPlaces(startX + offset[0], 3, RoundingMode.HALF_UP);
        node.z = limitDoubleToDecimalPlaces(startZ + offset[1], 3, RoundingMode.HALF_UP);
        if (!keepHeight && nodeSnap != null && nodeSnap.kind == NodeSnapper.Kind.NODE) {
            // superposed on another node: take its height
            node.y = nodeSnap.target.y;
        } else {
            node.y = heightAt(node, moveStart[0][1], keepHeight);
        }
        // the rest of the selection follows the grabbed node
        double dx = node.x - startX;
        double dz = node.z - startZ;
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
