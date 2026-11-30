package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;

import static AutoDriveEditor.RoadNetwork.RoadMap.*;

/**
 * Cycles the type of node-to-node links: single, then dual, then reverse,
 * then single again. Node flags (regular or secondary) are never touched.
 */
public class ConnectionTypeCycler {

    public enum Kind { SINGLE_LINK, DUAL_LINK, REVERSE_LINK }

    // A dual link has no direction of its own. This remembers the direction a
    // link had before this cycler made it dual, so it turns reverse the same way.
    private final Map<Pair, MapNode> dualOrigins = new HashMap<>();

    public static Kind next(Kind kind) {
        switch (kind) {
            case SINGLE_LINK: return Kind.DUAL_LINK;
            case DUAL_LINK: return Kind.REVERSE_LINK;
            default: return Kind.SINGLE_LINK;
        }
    }

    /** The kind of the link from start to end, or null when it is none of the three (no link, or a crossed pair). */
    public static Kind kindOf(MapNode start, MapNode end) {
        if (isDual(start, end)) return Kind.DUAL_LINK;
        if (isRegular(start, end)) return Kind.SINGLE_LINK;
        if (isReverse(start, end)) return Kind.REVERSE_LINK;
        return null;
    }

    /** Makes the link from start to end the given kind. Links already there keep their place in the lists. */
    public static void setKind(MapNode start, MapNode end, Kind kind) {
        boolean back = kind == Kind.DUAL_LINK;
        set(start.outgoing, end, true);
        set(end.incoming, start, kind != Kind.REVERSE_LINK);
        set(end.outgoing, start, back);
        set(start.incoming, end, back);
    }

    private static void set(List<MapNode> list, MapNode node, boolean present) {
        if (present && !list.contains(node)) list.add(node);
        if (!present) list.remove(node);
    }

    /** One planned change: the link from start to end becomes the next kind. */
    public static final class Step {
        public final MapNode start;
        public final MapNode end;
        public final Kind next;

        Step(MapNode start, MapNode end, Kind next) {
            this.start = start;
            this.end = end;
            this.next = next;
        }
    }

    /**
     * What a cycle of the selection would do, without doing it: one step per
     * node pair, whatever the number of its connections in the selection
     * (a dual pair shows up twice). Crossed pairs get no step.
     */
    public List<Step> plan(List<Connection> selection) {
        List<Step> steps = new ArrayList<>();
        Set<Pair> done = new HashSet<>();
        for (Connection connection : selection) {
            MapNode start = connection.getStartNode();
            MapNode end = connection.getEndNode();
            if (!done.add(new Pair(start, end))) continue;
            Kind kind = kindOf(start, end);
            if (kind == null) continue;
            if (kind == Kind.DUAL_LINK && dualOrigins.get(new Pair(start, end)) == end) {
                MapNode origin = end;
                end = start;
                start = origin;
            }
            steps.add(new Step(start, end, next(kind)));
        }
        return steps;
    }

    /**
     * Cycles every node pair of the selection once, see plan().
     * @return the nodes whose links changed
     */
    public Set<MapNode> cycle(List<Connection> selection) {
        Set<MapNode> changed = new LinkedHashSet<>();
        for (Step step : plan(selection)) {
            Pair pair = new Pair(step.start, step.end);
            setKind(step.start, step.end, step.next);
            if (step.next == Kind.DUAL_LINK) {
                dualOrigins.put(pair, step.start);
            } else {
                dualOrigins.remove(pair);
            }
            changed.add(step.start);
            changed.add(step.end);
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

    /** Two nodes, in either order. */
    private static final class Pair {
        private final MapNode first;
        private final MapNode second;

        Pair(MapNode a, MapNode b) {
            first = a;
            second = b;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Pair)) return false;
            Pair p = (Pair) o;
            return (first == p.first && second == p.second) || (first == p.second && second == p.first);
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(first) + System.identityHashCode(second);
        }
    }
}
