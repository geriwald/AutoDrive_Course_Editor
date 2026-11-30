package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;

/**
 * Cuts links: everything between two nodes goes, whatever its type (one-way,
 * reverse, or both directions of a two-way link). The nodes stay.
 */
public final class ConnectionCutter {

    private ConnectionCutter() {}

    /** The node pairs of a selection, each once, in selection order (a two-way link shows up twice). */
    public static List<MapNode[]> pairs(List<Connection> selection) {
        List<MapNode[]> pairs = new ArrayList<>();
        for (Connection connection : selection) {
            MapNode start = connection.getStartNode(), end = connection.getEndNode();
            boolean seen = false;
            for (MapNode[] p : pairs) {
                if ((p[0] == start && p[1] == end) || (p[0] == end && p[1] == start)) { seen = true; break; }
            }
            if (!seen) pairs.add(new MapNode[]{start, end});
        }
        return pairs;
    }

    /**
     * Removes every link between the two nodes of each selected pair.
     * @return the nodes whose links changed
     */
    public static Set<MapNode> cut(List<Connection> selection) {
        Set<MapNode> changed = new LinkedHashSet<>();
        for (MapNode[] p : pairs(selection)) {
            MapNode a = p[0], b = p[1];
            a.outgoing.remove(b);
            a.incoming.remove(b);
            b.outgoing.remove(a);
            b.incoming.remove(a);
            changed.add(a);
            changed.add(b);
        }
        return changed;
    }

    /** The links of a set of nodes, in order, to put back for undo and redo. */
    public static class LinkSnapshot {
        private final Map<MapNode, List<MapNode>[]> links = new LinkedHashMap<>();

        @SuppressWarnings("unchecked")
        public LinkSnapshot(Collection<MapNode> nodes) {
            for (MapNode node : nodes) {
                links.put(node, new List[]{new ArrayList<>(node.incoming), new ArrayList<>(node.outgoing)});
            }
        }

        public Collection<MapNode> getNodes() { return links.keySet(); }

        public void restore() {
            for (Map.Entry<MapNode, List<MapNode>[]> entry : links.entrySet()) {
                MapNode node = entry.getKey();
                node.incoming.clear();
                node.incoming.addAll(entry.getValue()[0]);
                node.outgoing.clear();
                node.outgoing.addAll(entry.getValue()[1]);
            }
        }
    }
}
