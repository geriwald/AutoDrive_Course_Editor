package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.ResamplePlan;

import java.util.*;

import static AutoDriveEditor.GUI.MapPanel.isStale;
import static AutoDriveEditor.GUI.MapPanel.setStale;

/**
 * One undo step for an edit that removes nodes, creates nodes and changes links: the resample of
 * paths. Like OverlapMerge it keeps the whole network list with its ids before and after, and the
 * link lists of every node whose links changed, so undo and redo put back exactly the same node
 * objects, in the same order, with the same ids and lists. The removal is one pass over the
 * network, not one {@code RoadMap.removeMapNode} per node (each of those walks the whole network).
 */
public final class NetworkEdit implements ChangeManager.Changeable {

    private final LinkedList<MapNode> network;
    private final List<MapNode> before, after;
    private final int[] idsBefore, idsAfter;
    private final Map<MapNode, List<MapNode>[]> listsBefore = new LinkedHashMap<>(), listsAfter = new LinkedHashMap<>();
    private final List<MapNode> removed = new ArrayList<>(), created = new ArrayList<>();
    private final boolean wasStale;

    private NetworkEdit(LinkedList<MapNode> network, ResamplePlan plan) {
        this.network = network;
        this.wasStale = isStaleSafe();
        before = new ArrayList<>(network);
        idsBefore = ids(before);
        if (plan.isEmpty()) {
            after = before;
            idsAfter = idsBefore;
            return;
        }

        Set<MapNode> gone = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ResamplePlan.Span s : plan.spans) gone.addAll(s.removed);
        removed.addAll(gone);
        // the nodes whose lists change: the anchors, and any node linked to a removed one
        Set<MapNode> touched = new LinkedHashSet<>();
        for (ResamplePlan.Span s : plan.spans) {
            touched.add(s.first);
            touched.add(s.last);
        }
        List<MapNode> kept = new ArrayList<>(before.size());
        for (MapNode n : before) {
            if (gone.contains(n)) continue;
            kept.add(n);
            if (linksTo(n.outgoing, gone) || linksTo(n.incoming, gone)) touched.add(n);
        }
        for (MapNode n : touched) listsBefore.put(n, lists(n));

        // apply: drop the removed nodes in one pass, renumber, then write each span
        network.clear();
        network.addAll(kept);
        for (int i = 0; i < kept.size(); i++) kept.get(i).id = i + 1;
        for (MapNode n : touched) {
            n.outgoing.removeIf(gone::contains);
            n.incoming.removeIf(gone::contains);
        }
        for (MapNode n : kept) {
            if (n.getWarningNodes().removeIf(gone::contains) && n.getWarningNodes().isEmpty()) n.clearWarning();
        }
        for (ResamplePlan.Span s : plan.spans) write(s);

        after = new ArrayList<>(network);
        idsAfter = ids(after);
        for (MapNode n : touched) listsAfter.put(n, lists(n));
        for (MapNode n : created) listsAfter.put(n, lists(n));
    }

    /** Applies the plan to the network now, and returns the step that undoes it. */
    public static NetworkEdit resample(LinkedList<MapNode> network, ResamplePlan plan) {
        NetworkEdit edit = new NetworkEdit(network, plan);
        if (!edit.isEmpty()) setStaleSafe(true);
        return edit;
    }

    private void write(ResamplePlan.Span s) {
        if (s.removed.isEmpty()) unlink(s.first, s.last);
        List<MapNode> chain = new ArrayList<>(s.created.size() + 2);
        chain.add(s.first);
        for (double[] q : s.created) {
            MapNode n = MapNode.createMapNode(network.size() + 1, q[0], q[1], q[2], s.flag, false);
            network.add(n);
            created.add(n);
            chain.add(n);
        }
        chain.add(s.last);
        for (int i = 0; i + 1 < chain.size(); i++) {
            if (s.forward) LinkKinds.set(chain.get(i), chain.get(i + 1), s.type);
            else LinkKinds.set(chain.get(i + 1), chain.get(i), s.type);
        }
    }

    private static void unlink(MapNode a, MapNode b) {
        a.outgoing.remove(b);
        a.incoming.remove(b);
        b.outgoing.remove(a);
        b.incoming.remove(a);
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

    private void set(List<MapNode> nodes, int[] ids, Map<MapNode, List<MapNode>[]> lists) {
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
    }

    public boolean isEmpty() { return removed.isEmpty() && created.isEmpty(); }

    public List<MapNode> getCreatedNodes() { return Collections.unmodifiableList(created); }

    public List<MapNode> getRemovedNodes() { return Collections.unmodifiableList(removed); }

    @Override
    public void undo() {
        set(before, idsBefore, listsBefore);
        setStaleSafe(wasStale);
    }

    @Override
    public void redo() {
        set(after, idsAfter, listsAfter);
        setStaleSafe(true);
    }

    /** The anchors whose links changed, the removed nodes and the created ones. */
    @Override
    public Collection<MapNode> getChangedNodes() {
        Set<MapNode> nodes = new LinkedHashSet<>(listsBefore.keySet());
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
