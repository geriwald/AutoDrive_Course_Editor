package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;

/** Turns a checks report into the findings of each node, for the map badges and the hover box. */
public final class CheckFindings {

    // true of every node of its kind, so a badge would tell nothing: counted in the panel only
    private static final Set<ChecksRunner.Check> NOT_BADGED = EnumSet.of(ChecksRunner.Check.REVERSE_LINKS);

    private CheckFindings() {}

    /** @return each flagged node with its notes in check order and the worst status; nodes without findings are absent */
    public static Map<MapNode, NodeFindings> build(ChecksRunner.Report report) {
        Map<MapNode, List<NodeNote>> notes = new IdentityHashMap<>();
        Map<MapNode, CheckStatus> worst = new IdentityHashMap<>();
        for (ChecksRunner.Check check : ChecksRunner.Check.values()) {
            CheckResult r = report.get(check);
            if (r.status == CheckStatus.OK || r.status == CheckStatus.NOT_APPLICABLE || NOT_BADGED.contains(check)) continue;
            for (int i = 0; i < r.nodes.size(); i++) {
                MapNode n = r.nodes.get(i);
                notes.computeIfAbsent(n, k -> new ArrayList<>()).add(r.notes.get(i));
                worst.merge(n, r.status, CheckStatus::worst);
            }
        }
        Map<MapNode, NodeFindings> map = new IdentityHashMap<>();
        for (Map.Entry<MapNode, List<NodeNote>> e : notes.entrySet()) map.put(e.getKey(), new NodeFindings(worst.get(e.getKey()), e.getValue()));
        return Collections.unmodifiableMap(map);
    }
}
