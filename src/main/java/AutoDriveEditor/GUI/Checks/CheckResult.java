package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Result of one check: its status, the locale key of its one-line verdict with the format
 * arguments, and the offending nodes (empty when the check has none to point at).
 */
public final class CheckResult {

    public final CheckStatus status;
    public final String verdictKey;
    public final Object[] args;
    public final List<MapNode> nodes;
    /** what the check says about each node, in the order of {@link #nodes} */
    public final List<NodeNote> notes;
    /**
     * the nodes whose finding shows on the map and in the hover box, when the check is about
     * groups of nodes: one per group, so a group is not badged on each of its nodes; null when
     * every node of {@link #nodes} is badged
     */
    public final Set<MapNode> badged;
    /** time the check took, set by the runner */
    public double millis;

    public CheckResult(CheckStatus status, String verdictKey, List<MapNode> nodes, Object... args) {
        this(status, verdictKey, nodes, null, args);
    }

    /** @param notes one per node; null gives every node the note {@code "finding_" + verdictKey's check} without arguments */
    public CheckResult(CheckStatus status, String verdictKey, List<MapNode> nodes, List<NodeNote> notes, Object... args) {
        this(status, verdictKey, nodes, notes, null, args);
    }

    /** @param badged the nodes standing for their group on the map, see {@link #badged}; null badges every node */
    public CheckResult(CheckStatus status, String verdictKey, List<MapNode> nodes, List<NodeNote> notes, Set<MapNode> badged, Object... args) {
        this.badged = badged == null ? null : Collections.unmodifiableSet(badged);
        this.status = status;
        this.verdictKey = verdictKey;
        this.nodes = nodes == null ? Collections.emptyList() : Collections.unmodifiableList(nodes);
        this.args = args;
        if (notes == null) {
            NodeNote plain = new NodeNote(defaultNoteKey(verdictKey));
            notes = Collections.nCopies(this.nodes.size(), plain);
        }
        this.notes = Collections.unmodifiableList(notes);
    }

    // "checks_isolated_found" -> "finding_isolated"
    private static String defaultNoteKey(String verdictKey) {
        String k = verdictKey.startsWith("checks_") ? verdictKey.substring(7) : verdictKey;
        int cut = k.indexOf('_');
        return "finding_" + (cut > 0 ? k.substring(0, cut) : k);
    }
}
