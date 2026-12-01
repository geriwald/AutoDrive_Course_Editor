package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.Classes.Util_Classes.ExceptionUtils;

import java.util.*;

/**
 * Removes a node from its path: A–N–B becomes A–B. Only a node of a simple path qualifies: exactly
 * two neighbours, and two links of the same type that run on in the same direction. The new link
 * gets that type and direction, as one straight link. Node types and heights do not change.
 */
public final class PathNodeRemover {

    private PathNodeRemover() {}

    public enum Refusal { NOT_TWO_NEIGHBOURS, DIFFERENT_TYPES, OPPOSITE_DIRECTIONS, NEIGHBOURS_LINKED, DESTINATION, PENDING }

    /** Whether a node can be removed from its path, and if so the link that replaces it. */
    public static final class Check {
        /** Null when the node can be removed. */
        public final Refusal refusal;
        /** The number of distinct nodes linked to the node, in either direction. */
        public final int neighbours;
        final MapNode from, to;
        final LinkType type;

        private Check(Refusal refusal, int neighbours, MapNode from, MapNode to, LinkType type) {
            this.refusal = refusal;
            this.neighbours = neighbours;
            this.from = from;
            this.to = to;
            this.type = type;
        }

        private static Check refused(Refusal refusal, int neighbours) { return new Check(refusal, neighbours, null, null, null); }
    }

    /** The distinct nodes linked to the node; a reverse link into it is only in its start's out list. */
    static Set<MapNode> neighbours(MapNode node) {
        Set<MapNode> found = new LinkedHashSet<>(node.outgoing);
        found.addAll(node.incoming);
        for (MapNode other : RoadMap.networkNodesList) if (other.outgoing.contains(node)) found.add(other);
        found.remove(node);
        return found;
    }

    /**
     * @param pendingNodes the nodes pending paths start or end on; such a node is never removed
     */
    public static Check check(MapNode node, Collection<MapNode> pendingNodes) {
        Set<MapNode> around = neighbours(node);
        if (node.hasMapMarker()) return Check.refused(Refusal.DESTINATION, around.size());
        if (pendingNodes.contains(node)) return Check.refused(Refusal.PENDING, around.size());
        if (around.size() != 2) return Check.refused(Refusal.NOT_TWO_NEIGHBOURS, around.size());
        Iterator<MapNode> it = around.iterator();
        MapNode a = it.next(), b = it.next();
        MapNode[] first = LinkKinds.oriented(a, node), second = LinkKinds.oriented(node, b);
        LinkType firstType = first == null ? null : LinkKinds.kindOf(first[0], first[1]);
        LinkType secondType = second == null ? null : LinkKinds.kindOf(second[0], second[1]);
        if (firstType == null || firstType != secondType) return Check.refused(Refusal.DIFFERENT_TYPES, 2);
        MapNode from, to;
        if (firstType == LinkType.TWO_WAY || (first[0] == a && second[1] == b)) {
            from = a;
            to = b;
        } else if (first[1] == a && second[0] == b) {
            from = b;
            to = a;
        } else {
            return Check.refused(Refusal.OPPOSITE_DIRECTIONS, 2);
        }
        if (a.outgoing.contains(b) || b.outgoing.contains(a)) return Check.refused(Refusal.NEIGHBOURS_LINKED, 2);
        return new Check(null, 2, from, to, firstType);
    }

    /**
     * Removes the node from its path when {@link #check} allows it.
     * @return the removal, to undo or redo it; null when refused (nothing changes)
     */
    public static Removal remove(MapNode node, Collection<MapNode> pendingNodes) {
        Check check = check(node, pendingNodes);
        if (check.refusal != null) return null;
        Removal removal = new Removal(node, check.from, check.to);
        removal.snapShot.removeOriginalNodes();
        LinkKinds.set(check.from, check.to, check.type);
        removal.captureAfter();
        return removal;
    }

    /** The removed node and the link lists of the three nodes, before and after. */
    public static final class Removal {
        private final MapNode node;
        private final SnapShot snapShot;
        private final Map<MapNode, List<MapNode>[]> before = new LinkedHashMap<>();
        private final Map<MapNode, List<MapNode>[]> after = new LinkedHashMap<>();

        private Removal(MapNode node, MapNode from, MapNode to) {
            this.node = node;
            for (MapNode m : List.of(from, to, node)) before.put(m, copy(m));
            this.snapShot = new SnapShot(node);
        }

        private void captureAfter() {
            for (MapNode m : before.keySet()) if (m != node) after.put(m, copy(m));
        }

        @SuppressWarnings("unchecked")
        private static List<MapNode>[] copy(MapNode m) {
            return new List[]{new ArrayList<>(m.incoming), new ArrayList<>(m.outgoing)};
        }

        private static void apply(Map<MapNode, List<MapNode>[]> state) {
            for (Map.Entry<MapNode, List<MapNode>[]> e : state.entrySet()) {
                MapNode m = e.getKey();
                m.incoming.clear();
                m.incoming.addAll(e.getValue()[0]);
                m.outgoing.clear();
                m.outgoing.addAll(e.getValue()[1]);
            }
        }

        public MapNode getNode() { return node; }

        /** The two neighbours, now linked to each other. */
        public List<MapNode> getNeighbours() { return new ArrayList<>(after.keySet()); }

        /** Puts the node back at its id with both links, every list entry in its old place. */
        public void undo() throws ExceptionUtils.MismatchedIdException {
            snapShot.restoreOriginalNodes();
            apply(before);
        }

        public void redo() {
            snapShot.removeOriginalNodes();
            apply(after);
        }
    }
}
