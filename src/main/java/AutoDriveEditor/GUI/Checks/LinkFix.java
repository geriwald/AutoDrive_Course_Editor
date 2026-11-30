package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.isStale;
import static AutoDriveEditor.GUI.MapPanel.setStale;

/**
 * Repairs the links found by {@link NetworkChecks#brokenLinks}: drops self links, repeated
 * entries and incoming entries with no matching outgoing link. Every change is unambiguous and
 * the whole repair is one undo step.
 */
public final class LinkFix implements ChangeManager.Changeable {

    private final Map<MapNode, List<MapNode>[]> before = new LinkedHashMap<>(), after = new LinkedHashMap<>();
    private boolean wasStale;

    @SuppressWarnings("unchecked")
    public LinkFix(Collection<MapNode> network) {
        Set<MapNode> members = Collections.newSetFromMap(new IdentityHashMap<>());
        members.addAll(network);
        for (MapNode n : network) {
            List<MapNode> out = new ArrayList<>(new LinkedHashSet<>(n.outgoing));
            out.remove(n);
            List<MapNode> in = new ArrayList<>();
            for (MapNode m : new LinkedHashSet<>(n.incoming)) {
                // an entry for a node outside the network is left to the editor's own handling
                if (m != n && (!members.contains(m) || m.outgoing.contains(n))) in.add(m);
            }
            if (out.equals(n.outgoing) && in.equals(n.incoming)) continue;
            before.put(n, new List[]{new ArrayList<>(n.incoming), new ArrayList<>(n.outgoing)});
            after.put(n, new List[]{in, out});
        }
    }

    public boolean isEmpty() { return after.isEmpty(); }

    public void apply() { set(after); }

    public void revert() { set(before); }

    private static void set(Map<MapNode, List<MapNode>[]> lists) {
        for (Map.Entry<MapNode, List<MapNode>[]> e : lists.entrySet()) {
            e.getKey().incoming.clear();
            e.getKey().incoming.addAll(e.getValue()[0]);
            e.getKey().outgoing.clear();
            e.getKey().outgoing.addAll(e.getValue()[1]);
        }
    }

    /** Applies the repair as a user action, remembering whether the config had unsaved changes. */
    public void applyAsAction() {
        wasStale = isStale();
        apply();
        setStale(true);
    }

    @Override
    public Collection<MapNode> getChangedNodes() { return new ArrayList<>(after.keySet()); }

    @Override
    public void undo() {
        revert();
        setStale(wasStale);
        getMapPanel().repaint();
    }

    @Override
    public void redo() {
        apply();
        setStale(true);
        getMapPanel().repaint();
    }
}
