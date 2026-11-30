package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;

/**
 * The nodes whose check badges are out of date after edits: the nodes a change reports as
 * changed or neighbouring, and every node linked to a changed one, in either direction, before
 * the change (from the last checks) or after it. A change
 * that reports no node, or a network change no undo step describes (a config load), makes every
 * badge stale. Read by the renderer, written on the EDT.
 */
public final class StaleNodes {

    private volatile boolean all;
    private volatile Set<MapNode> nodes = Collections.emptySet();
    // the links as the last checks saw them, so the former neighbours of a changed node are known
    private Map<MapNode, MapNode[]> baseline = Collections.emptyMap();

    /** Every node's linked nodes in either direction, from a snapshot; built off the EDT with each run. */
    public static Map<MapNode, MapNode[]> linksOf(NetworkSnapshot s) {
        List<List<Integer>> both = new ArrayList<>();
        for (int i = 0; i < s.size(); i++) both.add(new ArrayList<>());
        for (int i = 0; i < s.size(); i++) {
            for (int j : s.out[i]) { both.get(i).add(j); both.get(j).add(i); }
            for (int j : s.in[i]) { both.get(i).add(j); both.get(j).add(i); }
        }
        Map<MapNode, MapNode[]> map = new IdentityHashMap<>();
        for (int i = 0; i < s.size(); i++) {
            List<Integer> list = both.get(i);
            MapNode[] linked = new MapNode[list.size()];
            for (int k = 0; k < linked.length; k++) linked[k] = s.nodes[list.get(k)];
            map.put(s.nodes[i], linked);
        }
        return map;
    }

    /** The links of the network the shown checks describe. */
    public void setBaseline(Map<MapNode, MapNode[]> links) {
        baseline = links;
    }

    /** An undo step was added, undone or redone. */
    public void changed(Collection<MapNode> changed, Collection<MapNode> neighbours, Iterable<MapNode> network) {
        if (changed.isEmpty() && neighbours.isEmpty()) {
            all = true;
            return;
        }
        Set<MapNode> stale = Collections.newSetFromMap(new IdentityHashMap<>());
        stale.addAll(nodes);
        stale.addAll(neighbours);
        Set<MapNode> core = Collections.newSetFromMap(new IdentityHashMap<>());
        core.addAll(changed);
        stale.addAll(core);
        for (MapNode n : core) {
            stale.addAll(n.incoming);
            stale.addAll(n.outgoing);
            MapNode[] before = baseline.get(n);
            if (before != null) stale.addAll(Arrays.asList(before));
        }
        if (network != null) {
            for (MapNode n : network) {
                for (MapNode t : n.outgoing) if (core.contains(t)) { stale.add(n); break; }
            }
        }
        nodes = Collections.unmodifiableSet(stale);
    }

    /** The checks went out of date: with no change recorded since they were fresh, everything is stale. */
    public void staleWithoutChange() {
        if (nodes.isEmpty()) all = true;
    }

    /** The checks are up to date again. */
    public void clear() {
        all = false;
        nodes = Collections.emptySet();
    }

    public boolean isStale(MapNode node) {
        return all || nodes.contains(node);
    }
}
