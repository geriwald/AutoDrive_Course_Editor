package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;

/** Turns a checks report into the findings of each node, for the map badges and the hover box. */
public final class CheckFindings {

    // map-wide checks have no node to point at; reverse links are true of every node of their
    // kind, so a badge would tell nothing: all are counted in the panel only
    private static final Set<ChecksRunner.Check> NOT_BADGED = EnumSet.of(ChecksRunner.Check.HEIGHTMAP, ChecksRunner.Check.SCALE,
            ChecksRunner.Check.REVERSE_LINKS);

    private CheckFindings() {}

    /** Whether a check's findings show on the map. */
    static boolean badged(ChecksRunner.Check check) {
        return !NOT_BADGED.contains(check);
    }

    /** @return each flagged node with its notes in check order and the worst status; nodes without findings are absent */
    public static Map<MapNode, NodeFindings> build(ChecksRunner.Report report) {
        Map<MapNode, List<NodeNote>> notes = new IdentityHashMap<>();
        Map<MapNode, List<ChecksRunner.Check>> checks = new IdentityHashMap<>();
        Map<MapNode, ChecksRunner.Check> worst = new IdentityHashMap<>();
        for (ChecksRunner.Check check : ChecksRunner.Check.values()) {
            CheckResult r = report.get(check);
            if (r.status == CheckStatus.OK || r.status == CheckStatus.NOT_APPLICABLE || !badged(check)) continue;
            for (int i = 0; i < r.nodes.size(); i++) {
                MapNode n = r.nodes.get(i);
                if (r.badged != null && !r.badged.contains(n)) continue;
                notes.computeIfAbsent(n, k -> new ArrayList<>()).add(r.notes.get(i));
                checks.computeIfAbsent(n, k -> new ArrayList<>()).add(check);
                // checks run in order, so a later check replaces the worst only when strictly more serious
                worst.merge(n, check, (was, now) -> CheckStatus.worst(report.get(was).status, report.get(now).status) == report.get(was).status ? was : now);
            }
        }
        Map<MapNode, NodeFindings> map = new IdentityHashMap<>();
        for (Map.Entry<MapNode, List<NodeNote>> e : notes.entrySet()) {
            ChecksRunner.Check w = worst.get(e.getKey());
            List<CheckStatus> severities = new ArrayList<>();
            for (ChecksRunner.Check c : checks.get(e.getKey())) severities.add(report.get(c).status);
            map.put(e.getKey(), new NodeFindings(report.get(w).status, w, e.getValue(), checks.get(e.getKey()), severities));
        }
        return Collections.unmodifiableMap(map);
    }
}
