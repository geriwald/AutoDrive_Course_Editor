package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.LaneMergePlan;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.ResamplePlan;

import java.util.*;

import static AutoDriveEditor.GUI.MapPanel.isStale;
import static AutoDriveEditor.GUI.MapPanel.setStale;

/**
 * One undo step for an edit that removes nodes, creates nodes, moves nodes, merges nodes and
 * changes links: the resample of paths, and the merge of two one-way lanes into a two-way path.
 * Like OverlapMerge it keeps the whole network list with its ids before and after, the link lists
 * of every node whose links changed and the positions of the moved nodes, so undo and redo put back
 * exactly the same node objects, in the same order, with the same ids, positions and lists. The
 * removal is one pass over the network, not one {@code RoadMap.removeMapNode} per node (each of
 * those walks the whole network).
 */
public final class NetworkEdit implements ChangeManager.Changeable {

    /** A run of new nodes between two kept nodes, linked with one type. */
    private static final class Chain {
        final MapNode first, last;
        final List<double[]> created;
        final int flag;
        final LinkType type;
        final boolean forward, unlinkEnds;

        Chain(MapNode first, MapNode last, List<double[]> created, int flag, LinkType type, boolean forward, boolean unlinkEnds) {
            this.first = first;
            this.last = last;
            this.created = created;
            this.flag = flag;
            this.type = type;
            this.forward = forward;
            this.unlinkEnds = unlinkEnds;
        }
    }

    private final LinkedList<MapNode> network;
    private final List<MapNode> before, after;
    private final int[] idsBefore, idsAfter;
    private final Map<MapNode, List<MapNode>[]> listsBefore = new LinkedHashMap<>(), listsAfter = new LinkedHashMap<>();
    private final Map<MapNode, double[]> positionsBefore = new LinkedHashMap<>(), positionsAfter = new LinkedHashMap<>();
    private final List<MapNode> removed = new ArrayList<>(), created = new ArrayList<>();
    private final boolean wasStale;

    private NetworkEdit(LinkedList<MapNode> network, Collection<MapNode> removedNodes, Map<MapNode, double[]> moves,
                        List<MapNode[]> merges, List<MapNode[]> unlinks, List<Chain> chains) {
        this.network = network;
        this.wasStale = isStaleSafe();
        before = new ArrayList<>(network);
        idsBefore = ids(before);
        if (removedNodes.isEmpty() && moves.isEmpty() && merges.isEmpty() && unlinks.isEmpty() && chains.isEmpty()) {
            after = before;
            idsAfter = idsBefore;
            return;
        }

        Map<MapNode, MapNode> keeperOf = new IdentityHashMap<>();
        for (MapNode[] m : merges) keeperOf.put(m[0], m[1]);
        Set<MapNode> stripped = Collections.newSetFromMap(new IdentityHashMap<>());
        stripped.addAll(removedNodes);
        Set<MapNode> gone = Collections.newSetFromMap(new IdentityHashMap<>());
        gone.addAll(stripped);
        gone.addAll(keeperOf.keySet());
        for (MapNode n : before) if (gone.contains(n)) removed.add(n);
        // the nodes whose lists change: chain ends, unlinked and merged nodes, and any node linked to a gone one
        Set<MapNode> touched = new LinkedHashSet<>();
        for (Chain c : chains) {
            touched.add(c.first);
            touched.add(c.last);
        }
        for (MapNode[] u : unlinks) Collections.addAll(touched, u);
        for (MapNode[] m : merges) Collections.addAll(touched, m);
        List<MapNode> kept = new ArrayList<>(before.size());
        for (MapNode n : before) {
            if (gone.contains(n)) continue;
            kept.add(n);
            if (linksTo(n.outgoing, gone) || linksTo(n.incoming, gone)) touched.add(n);
        }
        for (MapNode n : touched) listsBefore.put(n, lists(n));
        for (MapNode n : moves.keySet()) positionsBefore.put(n, new double[]{n.x, n.y, n.z});

        // apply: move, drop the lane links, carry the merged nodes' links over, drop the gone nodes in one pass, renumber, write
        for (Map.Entry<MapNode, double[]> e : moves.entrySet()) setPosition(e.getKey(), e.getValue());
        for (MapNode[] u : unlinks) unlink(u[0], u[1]);
        for (MapNode[] m : merges) {
            MapNode d = m[0], k = m[1];
            for (MapNode t : d.outgoing) if (!k.outgoing.contains(t)) k.outgoing.add(t);
            for (MapNode t : d.incoming) if (!k.incoming.contains(t)) k.incoming.add(t);
        }
        for (MapNode n : touched) {
            if (gone.contains(n)) continue;
            remap(n, n.outgoing, keeperOf, stripped);
            remap(n, n.incoming, keeperOf, stripped);
        }
        network.clear();
        network.addAll(kept);
        for (int i = 0; i < kept.size(); i++) kept.get(i).id = i + 1;
        for (MapNode n : kept) {
            if (n.getWarningNodes().removeIf(gone::contains) && n.getWarningNodes().isEmpty()) n.clearWarning();
        }
        for (Chain c : chains) write(c);

        after = new ArrayList<>(network);
        idsAfter = ids(after);
        for (MapNode n : touched) listsAfter.put(n, lists(n));
        for (MapNode n : created) listsAfter.put(n, lists(n));
        for (MapNode n : moves.keySet()) positionsAfter.put(n, new double[]{n.x, n.y, n.z});
    }

    /** Applies the plan to the network now, and returns the step that undoes it. */
    public static NetworkEdit resample(LinkedList<MapNode> network, ResamplePlan plan) {
        List<MapNode> gone = new ArrayList<>();
        List<Chain> chains = new ArrayList<>();
        for (ResamplePlan.Span s : plan.spans) {
            gone.addAll(s.removed);
            chains.add(new Chain(s.first, s.last, s.created, s.flag, s.type, s.forward, s.removed.isEmpty()));
        }
        return done(new NetworkEdit(network, gone, Collections.emptyMap(), Collections.emptyList(), Collections.emptyList(), chains));
    }

    /** Applies a "Merge into two-way" now, and returns the step that undoes it. */
    public static NetworkEdit mergeLanes(LinkedList<MapNode> network, LaneMergePlan plan) {
        if (plan.isRefused()) return done(new NetworkEdit(network, Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList()));
        List<Chain> chains = new ArrayList<>();
        for (LaneMergePlan.Span s : plan.spans) chains.add(new Chain(s.first, s.last, s.created, plan.flag, LinkType.TWO_WAY, true, false));
        return done(new NetworkEdit(network, plan.removed, plan.moves, plan.merges, plan.unlinks, chains));
    }

    private static NetworkEdit done(NetworkEdit edit) {
        if (!edit.isEmpty()) setStaleSafe(true);
        return edit;
    }

    private void write(Chain c) {
        if (c.unlinkEnds) unlink(c.first, c.last);
        List<MapNode> chain = new ArrayList<>(c.created.size() + 2);
        chain.add(c.first);
        for (double[] q : c.created) {
            MapNode n = MapNode.createMapNode(network.size() + 1, q[0], q[1], q[2], c.flag, false);
            network.add(n);
            created.add(n);
            chain.add(n);
        }
        chain.add(c.last);
        for (int i = 0; i + 1 < chain.size(); i++) {
            if (c.forward) LinkKinds.set(chain.get(i), chain.get(i + 1), c.type);
            else LinkKinds.set(chain.get(i + 1), chain.get(i), c.type);
        }
    }

    // a merged node's entries become its keeper; removed nodes, the node itself and repeats go
    private static void remap(MapNode n, List<MapNode> list, Map<MapNode, MapNode> keeperOf, Set<MapNode> stripped) {
        if (keeperOf.isEmpty()) {
            list.removeIf(stripped::contains);
            return;
        }
        List<MapNode> out = new ArrayList<>(list.size());
        for (MapNode t : list) {
            MapNode k = keeperOf.getOrDefault(t, t);
            if (stripped.contains(k) || k == n || out.contains(k)) continue;
            out.add(k);
        }
        list.clear();
        list.addAll(out);
    }

    private static void unlink(MapNode a, MapNode b) {
        a.outgoing.remove(b);
        a.incoming.remove(b);
        b.outgoing.remove(a);
        b.incoming.remove(a);
    }

    private static void setPosition(MapNode n, double[] p) {
        n.x = p[0];
        n.y = p[1];
        n.z = p[2];
    }

    private static boolean linksTo(List<MapNode> list, Set<MapNode> gone) {
        for (MapNode n : list) if (gone.contains(n)) return true;
        return false;
    }

    @SuppressWarnings("unchecked")
    private static List<MapNode>[] lists(MapNode node) {
        return new List[]{new ArrayList<>(node.incoming), new ArrayList<>(node.outgoing)};
    }

    private static int[] ids(List<MapNode> nodes) {
        int[] ids = new int[nodes.size()];
        for (int k = 0; k < ids.length; k++) ids[k] = nodes.get(k).id;
        return ids;
    }

    private void set(List<MapNode> nodes, int[] ids, Map<MapNode, List<MapNode>[]> lists, Map<MapNode, double[]> positions) {
        network.clear();
        network.addAll(nodes);
        for (int k = 0; k < ids.length; k++) nodes.get(k).id = ids[k];
        for (Map.Entry<MapNode, List<MapNode>[]> e : lists.entrySet()) {
            MapNode n = e.getKey();
            n.incoming.clear();
            n.incoming.addAll(e.getValue()[0]);
            n.outgoing.clear();
            n.outgoing.addAll(e.getValue()[1]);
        }
        for (Map.Entry<MapNode, double[]> e : positions.entrySet()) setPosition(e.getKey(), e.getValue());
    }

    public boolean isEmpty() { return removed.isEmpty() && created.isEmpty() && positionsBefore.isEmpty() && listsBefore.isEmpty(); }

    public List<MapNode> getCreatedNodes() { return Collections.unmodifiableList(created); }

    public List<MapNode> getRemovedNodes() { return Collections.unmodifiableList(removed); }

    /** The nodes that moved, in the order of the plan. */
    public List<MapNode> getMovedNodes() { return new ArrayList<>(positionsBefore.keySet()); }

    @Override
    public void undo() {
        set(before, idsBefore, listsBefore, positionsBefore);
        setStaleSafe(wasStale);
    }

    @Override
    public void redo() {
        set(after, idsAfter, listsAfter, positionsAfter);
        setStaleSafe(true);
    }

    /** The nodes whose links changed, the moved ones, the removed nodes and the created ones. */
    @Override
    public Collection<MapNode> getChangedNodes() {
        Set<MapNode> nodes = new LinkedHashSet<>(listsBefore.keySet());
        nodes.addAll(positionsBefore.keySet());
        nodes.addAll(removed);
        nodes.addAll(created);
        return nodes;
    }

    private static boolean isStaleSafe() {
        try {
            return isStale();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void setStaleSafe(boolean stale) {
        try {
            setStale(stale);
        } catch (RuntimeException ignored) {
            // no editor window (tests)
        }
    }
}
