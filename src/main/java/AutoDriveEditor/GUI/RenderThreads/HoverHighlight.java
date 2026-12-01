package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the pointer is over on the map besides a node: the link under it, when no node is.
 * A hovered node rings the nodes it is linked to (either way, reverse links included) with
 * a ring thinner than its own; a hovered link marks itself like a hovered node's links and
 * rings its two ends the same way.
 */
public final class HoverHighlight {

    private HoverHighlight() {}

    /** The pair of nodes of the hovered link; both halves of a two-way link are hovered together. */
    public static final class HoveredLink {
        public final MapNode a, b;

        public HoveredLink(MapNode a, MapNode b) {
            this.a = a;
            this.b = b;
        }

        public boolean joins(MapNode start, MapNode end) {
            return (a == start && b == end) || (a == end && b == start);
        }

        public boolean hasEnd(MapNode node) { return a == node || b == node; }

        @Override
        public boolean equals(Object o) {
            return o instanceof HoveredLink && joins(((HoveredLink) o).a, ((HoveredLink) o).b);
        }

        @Override
        public int hashCode() { return System.identityHashCode(a) ^ System.identityHashCode(b); }
    }

    /**
     * The link under the pointer (world position), picked as the link tools pick theirs; none
     * while a node is under the pointer, since the node wins.
     */
    public static HoveredLink linkUnderPointer(MapNode hoveredNode, Collection<MapNode> nodes, double x, double z) {
        if (hoveredNode != null || nodes == null) return null;
        List<Connection> hits = ConnectionSelectBaseButton.closestConnectionsNear(nodes, x, z, ConnectionSelectBaseButton.LINK_PICK_TOLERANCE);
        return hits.isEmpty() ? null : new HoveredLink(hits.get(0).getStartNode(), hits.get(0).getEndNode());
    }

    /** Whether node gets the neighbour ring. Nothing hovered costs one comparison. */
    public static boolean isNeighbour(MapNode node, MapNode hoveredNode, HoveredLink hoveredLink) {
        if (hoveredNode != null) {
            // a reverse link into the hovered node is only in the other node's outgoing list
            return node != hoveredNode && (hoveredNode.outgoing.contains(node) || hoveredNode.incoming.contains(node) || node.outgoing.contains(hoveredNode));
        }
        return hoveredLink != null && hoveredLink.hasEnd(node);
    }

    public static Set<MapNode> neighboursOf(MapNode hoveredNode, HoveredLink hoveredLink, Collection<MapNode> nodes) {
        Set<MapNode> neighbours = new HashSet<>();
        if (hoveredNode == null && hoveredLink == null) return neighbours;
        for (MapNode node : nodes) {
            if (isNeighbour(node, hoveredNode, hoveredLink)) neighbours.add(node);
        }
        return neighbours;
    }

    /** Half the hovered node's ring, never under a pixel. */
    public static double neighbourRingStroke(double nodeSize) {
        return Math.max(1, SelectionHighlight.ringStroke(nodeSize) / 2);
    }
}
