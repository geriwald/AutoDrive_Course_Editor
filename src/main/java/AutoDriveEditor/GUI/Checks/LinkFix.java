package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;

import static AutoDriveEditor.AutoDriveEditor.changeManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.TextPanel.showInTextArea;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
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
    private int selfLinks, orphanEntries;
    private final Map<MapNode, Set<MapNode>> repeated = new HashMap<>();

    @SuppressWarnings("unchecked")
    public LinkFix(Collection<MapNode> network) {
        Set<MapNode> members = Collections.newSetFromMap(new IdentityHashMap<>());
        members.addAll(network);
        for (MapNode n : network) {
            if (n.outgoing.contains(n) || n.incoming.contains(n)) selfLinks++;
            countRepeated(n, n.outgoing, false);
            countRepeated(n, n.incoming, true);
            List<MapNode> out = new ArrayList<>(new LinkedHashSet<>(n.outgoing));
            out.remove(n);
            List<MapNode> in = new ArrayList<>();
            for (MapNode m : new LinkedHashSet<>(n.incoming)) {
                // an entry for a node outside the network is left to the editor's own handling
                if (m != n && (!members.contains(m) || m.outgoing.contains(n))) in.add(m);
                else if (m != n) orphanEntries++;
            }
            if (out.equals(n.outgoing) && in.equals(n.incoming)) continue;
            before.put(n, new List[]{new ArrayList<>(n.incoming), new ArrayList<>(n.outgoing)});
            after.put(n, new List[]{in, out});
        }
    }

    // a link stored twice counts once, whether it is repeated on its start, its end or both
    private void countRepeated(MapNode n, List<MapNode> entries, boolean incoming) {
        Set<MapNode> seen = new HashSet<>();
        for (MapNode m : entries) {
            if (m == n || seen.add(m)) continue;
            MapNode from = incoming ? m : n, to = incoming ? n : m;
            repeated.computeIfAbsent(from, k -> new HashSet<>()).add(to);
        }
    }

    public boolean isEmpty() { return after.isEmpty(); }

    /** Nodes linked to themselves. */
    public int selfLinks() { return selfLinks; }

    /** Links stored more than once. */
    public int repeatedLinks() {
        int count = 0;
        for (Set<MapNode> targets : repeated.values()) count += targets.size();
        return count;
    }

    /** Incoming entries with no matching outgoing link. */
    public int orphanEntries() { return orphanEntries; }

    /**
     * Repairs the links of a config just loaded, as one undo step, and says so in the text panel.
     * The loader has cleared the history and marked the config unmodified; it is marked modified
     * only when something was fixed.
     */
    public static void fixAfterLoad(Collection<MapNode> network) {
        LinkFix fix = new LinkFix(network);
        if (fix.isEmpty()) return;
        fix.applyAsAction();
        changeManager.addChangeable(fix);
        showInTextArea(loadMessage(fix.selfLinks(), fix.repeatedLinks(), fix.orphanEntries()), false, true);
    }

    /** "Fixed 3 inconsistent links on load: 1 linked to itself, 2 stored twice.", empty kinds left out. */
    static String loadMessage(int self, int repeated, int orphan) {
        List<String> parts = new ArrayList<>();
        if (self > 0) parts.add(String.format(getLocaleString("links_fixed_self"), self));
        if (repeated > 0) parts.add(String.format(getLocaleString("links_fixed_repeated"), repeated));
        if (orphan > 0) parts.add(String.format(getLocaleString(orphan == 1 ? "links_fixed_orphan_one" : "links_fixed_orphan"), orphan));
        int total = self + repeated + orphan;
        return String.format(getLocaleString(total == 1 ? "links_fixed_on_load_one" : "links_fixed_on_load"), total, String.join(", ", parts));
    }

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
