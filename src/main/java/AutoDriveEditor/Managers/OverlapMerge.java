package AutoDriveEditor.Managers;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;

/**
 * Merges groups of overlapping nodes, computed first and applied in one go, so it can be undone.
 * Each group keeps one node (the first with a map marker, else the first in network order); the
 * others are removed and every connection to or from them moves to the kept node. Connections
 * inside a group disappear, duplicates are dropped and list order is kept.
 */
public final class OverlapMerge implements ChangeManager.Changeable {

    private final LinkedList<MapNode> network;
    private final List<MapNode> before, after;
    private final int[] idsBefore, idsAfter;
    private final Map<MapNode, List<MapNode>[]> listsBefore = new LinkedHashMap<>(), listsAfter = new LinkedHashMap<>();
    private final List<MapNode> kept = new ArrayList<>(), removed = new ArrayList<>();
    private boolean wasStale;

    /** Plans the merge; nothing changes until {@link #apply()}. */
    public OverlapMerge(LinkedList<MapNode> network, Collection<? extends Collection<MapNode>> groups) {
        this(network, groups, null);
    }

    /** Plans the merge of one group into the node {@code keeper}, which must be one of them. */
    public static OverlapMerge into(LinkedList<MapNode> network, Collection<MapNode> group, MapNode keeper) {
        return new OverlapMerge(network, Collections.singletonList(group), keeper);
    }

    /** @param fixedKeeper the node to keep, or null for the default rule */
    @SuppressWarnings("unchecked")
    private OverlapMerge(LinkedList<MapNode> network, Collection<? extends Collection<MapNode>> groups, MapNode fixedKeeper) {
        this.network = network;
        Map<MapNode, Integer> order = new HashMap<>();
        int i = 0;
        for (MapNode n : network) order.put(n, i++);
        Map<MapNode, MapNode> keeperOf = new HashMap<>();
        for (Collection<MapNode> group : groups) {
            List<MapNode> members = new ArrayList<>();
            for (MapNode n : group) if (order.containsKey(n) && !keeperOf.containsKey(n)) members.add(n);
            if (members.size() < 2) continue;
            members.sort(Comparator.comparingInt(order::get));
            MapNode keeper = members.get(0);
            for (MapNode n : members) if (n.hasMapMarker()) { keeper = n; break; }
            if (fixedKeeper != null && members.contains(fixedKeeper)) keeper = fixedKeeper;
            kept.add(keeper);
            for (MapNode n : members) {
                keeperOf.put(n, keeper);
                if (n != keeper) removed.add(n);
            }
        }
        before = new ArrayList<>(network);
        idsBefore = ids(before);
        Set<MapNode> gone = new HashSet<>(removed);
        after = new ArrayList<>();
        for (MapNode n : before) if (!gone.contains(n)) after.add(n);
        // like RoadMap.removeMapNode(): every id above a removed one moves down by one
        int[] removedIds = new int[removed.size()];
        for (int k = 0; k < removedIds.length; k++) removedIds[k] = removed.get(k).id;
        Arrays.sort(removedIds);
        idsAfter = new int[after.size()];
        for (int k = 0; k < idsAfter.length; k++) {
            int id = after.get(k).id, below = 0;
            for (int r : removedIds) if (r < id) below++;
            idsAfter[k] = id - below;
        }

        // the nodes whose lists change: the kept ones, and every node pointing at a removed one
        Map<MapNode, List<MapNode>> members = new HashMap<>();
        for (Map.Entry<MapNode, MapNode> e : keeperOf.entrySet()) members.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
        for (MapNode n : after) {
            boolean affected = members.containsKey(n);
            if (!affected) for (MapNode t : n.outgoing) if (gone.contains(t)) { affected = true; break; }
            if (!affected) for (MapNode t : n.incoming) if (gone.contains(t)) { affected = true; break; }
            if (!affected) continue;
            List<MapNode> sources = members.containsKey(n) ? sortedBy(members.get(n), order) : Collections.singletonList(n);
            LinkedHashSet<MapNode> out = new LinkedHashSet<>(), in = new LinkedHashSet<>();
            for (MapNode s : sources) {
                for (MapNode t : s.outgoing) out.add(keeperOf.getOrDefault(t, t));
                for (MapNode t : s.incoming) in.add(keeperOf.getOrDefault(t, t));
            }
            out.remove(n);
            in.remove(n);
            listsBefore.put(n, new List[]{new ArrayList<>(n.incoming), new ArrayList<>(n.outgoing)});
            listsAfter.put(n, new List[]{new ArrayList<>(in), new ArrayList<>(out)});
        }
    }

    private static List<MapNode> sortedBy(List<MapNode> nodes, Map<MapNode, Integer> order) {
        List<MapNode> sorted = new ArrayList<>(nodes);
        sorted.sort(Comparator.comparingInt(order::get));
        return sorted;
    }

    private static int[] ids(List<MapNode> nodes) {
        int[] ids = new int[nodes.size()];
        for (int k = 0; k < ids.length; k++) ids[k] = nodes.get(k).id;
        return ids;
    }

    public boolean isEmpty() { return removed.isEmpty(); }

    public List<MapNode> getRemovedNodes() { return Collections.unmodifiableList(removed); }

    public List<MapNode> getKeptNodes() { return Collections.unmodifiableList(kept); }

    public void apply() { set(after, idsAfter, listsAfter); }

    public void revert() { set(before, idsBefore, listsBefore); }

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
        for (MapNode n : kept) n.clearWarningNodes();
        for (MapNode n : removed) n.clearWarningNodes();
    }

    @Override
    public Collection<MapNode> getChangedNodes() { return listsAfter.keySet(); }

    /** Applies the merge as a user action: remembers whether the config had unsaved changes. */
    public void applyAsAction() {
        wasStale = AutoDriveEditor.GUI.MapPanel.isStale();
        apply();
        AutoDriveEditor.GUI.MapPanel.setStale(true);
    }

    @Override
    public void undo() {
        revert();
        AutoDriveEditor.GUI.MapPanel.setStale(wasStale);
        AutoDriveEditor.AutoDriveEditor.getMapPanel().repaint();
    }

    @Override
    public void redo() {
        apply();
        AutoDriveEditor.GUI.MapPanel.setStale(true);
        AutoDriveEditor.AutoDriveEditor.getMapPanel().repaint();
    }
}
