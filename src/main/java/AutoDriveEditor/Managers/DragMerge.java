package AutoDriveEditor.Managers;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.geom.Point2D;
import java.util.*;

import static AutoDriveEditor.GUI.Buttons.AddNodeBaseButton.NODE_HIT_MARGIN_PIXELS;
import static AutoDriveEditor.GUI.MapPanel.nodeSizeScaledHalf;
import static AutoDriveEditor.GUI.MapPanel.worldPosToScreenPos;

/**
 * A single node dragged and dropped on another merges into it (spec tool-panel-redesign,
 * 2026-12-02). The rules are the Merge nodes tool's ({@link SelectionMerge}): the target keeps its
 * place and takes every link of the dragged node, links between the two disappear, and two
 * destinations are refused. When only the dragged node is a destination, it is the one kept, at
 * the target's place, so no destination is lost.
 */
public final class DragMerge {

    private DragMerge() {}

    /** @return the node the pointer is on, other than the dragged one, the nearest when several; null for none */
    public static MapNode targetNear(Collection<MapNode> network, MapNode dragged, int screenX, int screenY) {
        if (network == null) return null;
        double reach = nodeSizeScaledHalf + NODE_HIT_MARGIN_PIXELS;
        MapNode best = null;
        double bestDistance = reach;
        for (MapNode node : network) {
            if (node == dragged || !node.isMapNode() || !node.isSelectable()) continue;
            Point2D p = worldPosToScreenPos(node.x, node.z);
            double d = Math.hypot(p.getX() - screenX, p.getY() - screenY);
            if (d <= bestDistance) {
                best = node;
                bestDistance = d;
            }
        }
        return best;
    }

    /** @return why the drop cannot merge, a locale key, or null when it can */
    public static String refusalKey(MapNode dragged, MapNode target) {
        return dragged.hasMapMarker() && target.hasMapMarker() ? "drag_merge_refused_two_destinations" : null;
    }

    /**
     * Merges the dragged node, back at its start, into the target, as one undo step that the
     * caller records.
     *
     * @param start where the dragged node was before the drag (x, y, z)
     */
    public static Change merge(LinkedList<MapNode> network, MapNode dragged, double[] start, MapNode target) {
        boolean draggedKept = dragged.hasMapMarker() && !target.hasMapMarker();
        MapNode keeper = draggedKept ? dragged : target;
        double[] end = draggedKept ? new double[]{target.x, target.y, target.z} : start.clone();
        setPosition(dragged, start);
        // the network order decides nothing here: the keeper is fixed
        OverlapMerge overlap = OverlapMerge.into(network, Arrays.asList(target, dragged), keeper);
        Change change = new Change(dragged, start, end, overlap, keeper);
        change.apply();
        return change;
    }

    private static void setPosition(MapNode n, double[] p) {
        n.x = p[0];
        n.y = p[1];
        n.z = p[2];
    }

    /** The drop merge: the dragged node's place, then the merge, undone in the reverse order. */
    public static final class Change implements ChangeManager.Changeable {
        private final MapNode dragged, keeper;
        private final double[] start, end;
        private final OverlapMerge overlap;

        private Change(MapNode dragged, double[] start, double[] end, OverlapMerge overlap, MapNode keeper) {
            this.dragged = dragged;
            this.start = start;
            this.end = end;
            this.overlap = overlap;
            this.keeper = keeper;
        }

        public MapNode getKeeper() { return keeper; }

        private void apply() {
            setPosition(dragged, end);
            overlap.applyAsAction();
        }

        @Override
        public void undo() {
            overlap.undo();
            setPosition(dragged, start);
        }

        @Override
        public void redo() {
            setPosition(dragged, end);
            overlap.redo();
        }

        @Override
        public Collection<MapNode> getChangedNodes() {
            Set<MapNode> nodes = new LinkedHashSet<>(overlap.getChangedNodes());
            nodes.add(dragged);
            nodes.addAll(overlap.getKeptNodes());
            return nodes;
        }
    }
}
