package AutoDriveEditor.RoadNetwork;

import java.util.*;

/**
 * The path of a node or of a link: the chain of simple nodes around it, as the Select tool's
 * double-click selects it and the Link tool's double-click retypes it.
 * <p>
 * A simple node has exactly two distinct neighbours (links counted in either direction, reverse
 * links included), a way in and a way out. The walk goes through simple nodes and stops at:
 * <ul>
 *   <li>a junction (three or more neighbours): it is not part of the path, but the link that
 *       reaches it is;</li>
 *   <li>a dead end, a node with no way in, or a node with one neighbour: it ends the path and is
 *       part of it;</li>
 *   <li>the start again, for a loop.</li>
 * </ul>
 * The walk is linear in the path's length. A reverse link is stored on its start node only, so
 * the constructor indexes those once (linear in the network's links) to see them from both ends.
 */
public final class PathWalk {

    /** A path: its nodes, and the chain of nodes in order, with the junctions it stops at on its ends. */
    public static final class Path {
        /** The nodes of the path, the ones a double-click selects. */
        public final List<MapNode> nodes;
        /** Every node in order along the path, the junctions it stops at included; a loop ends where it started. */
        public final List<MapNode> chain;

        Path(List<MapNode> nodes, List<MapNode> chain) {
            this.nodes = Collections.unmodifiableList(nodes);
            this.chain = Collections.unmodifiableList(chain);
        }

        /** The links of the path, each once, as {node, next node} in the chain's order. */
        public List<MapNode[]> links() {
            List<MapNode[]> links = new ArrayList<>();
            Map<MapNode, Set<MapNode>> seen = new IdentityHashMap<>();
            for (int i = 0; i + 1 < chain.size(); i++) {
                MapNode u = chain.get(i), v = chain.get(i + 1);
                if (u == v || seen.computeIfAbsent(v, k -> new HashSet<>()).contains(u)
                        || !seen.computeIfAbsent(u, k -> new HashSet<>()).add(v)) continue;
                links.add(new MapNode[]{u, v});
            }
            return links;
        }
    }

    // links into a node that its own lists do not show: reverse links, stored on their start only
    private final Map<MapNode, List<MapNode>> unlistedIn = new HashMap<>();
    // the links the walk sees; the others do not exist for it
    private final java.util.function.BiPredicate<MapNode, MapNode> seen;

    public PathWalk(Collection<MapNode> network) {
        this(network, (a, b) -> true);
    }

    /** A walk that sees only the links the filter accepts, given as {node, neighbour}: a junction made by the others is a simple node. */
    public PathWalk(Collection<MapNode> network, java.util.function.BiPredicate<MapNode, MapNode> linkFilter) {
        seen = linkFilter;
        for (MapNode from : network) {
            for (MapNode to : from.outgoing) {
                if (to != from && !to.incoming.contains(from) && !to.outgoing.contains(from)) {
                    unlistedIn.computeIfAbsent(to, k -> new ArrayList<>(1)).add(from);
                }
            }
        }
    }

    /** The path through the node; a junction is a path of its own. */
    public Path fromNode(MapNode start) {
        Set<MapNode> visited = new LinkedHashSet<>();
        List<MapNode> around = neighbours(start);
        visited.add(start);
        List<MapNode> chain = new ArrayList<>();
        chain.add(start);
        if (around.size() <= 2 && !around.isEmpty()) {
            List<MapNode> one = ray(start, around.get(0), visited);
            chain.addAll(one);
            boolean loop = one.get(one.size() - 1) == start;
            if (!loop && around.size() == 2) {
                List<MapNode> other = ray(start, around.get(1), visited);
                Collections.reverse(other);
                chain.addAll(0, other);
            }
        }
        return new Path(new ArrayList<>(visited), chain);
    }

    /** The path through the link between the two nodes, the links to the junctions it stops at included. */
    public Path fromLink(MapNode a, MapNode b) {
        Set<MapNode> visited = new LinkedHashSet<>();
        List<MapNode> chain = ray(b, a, visited);
        Collections.reverse(chain);
        chain.addAll(ray(a, b, visited));
        return new Path(new ArrayList<>(visited), chain);
    }

    // from 'cur' on, away from 'from': the nodes met, in order, the stopping junction or the
    // revisited start last
    private List<MapNode> ray(MapNode from, MapNode cur, Set<MapNode> visited) {
        List<MapNode> out = new ArrayList<>();
        while (true) {
            out.add(cur);
            if (visited.contains(cur)) break;
            List<MapNode> around = neighbours(cur);
            if (around.size() >= 3) break;
            visited.add(cur);
            if (!isSimple(cur, around)) break;
            MapNode next = around.get(0) == from ? around.get(1) : around.get(0);
            from = cur;
            cur = next;
        }
        return out;
    }

    /** The distinct nodes linked to the node, in either direction, itself left out. */
    List<MapNode> neighbours(MapNode node) {
        List<MapNode> around = new ArrayList<>(2);
        addAll(around, node.outgoing, node);
        addAll(around, node.incoming, node);
        List<MapNode> unlisted = unlistedIn.get(node);
        if (unlisted != null) addAll(around, unlisted, node);
        return around;
    }

    private void addAll(List<MapNode> into, List<MapNode> from, MapNode self) {
        for (MapNode n : from) if (n != self && !into.contains(n) && seen.test(self, n)) into.add(n);
    }

    static boolean isSimple(MapNode node, List<MapNode> around) {
        if (around.size() != 2) return false;
        boolean in = false, out = false;
        for (MapNode n : around) {
            if (n.outgoing.contains(node)) in = true;
            if (node.outgoing.contains(n)) out = true;
        }
        return in && out;
    }
}
