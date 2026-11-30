package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;

/** The panel groups the checks by what the user needs to fix, not by technical check. */
public enum CheckGroup {
    NODE_HEIGHTS(ChecksRunner.Check.HEIGHTMAP, ChecksRunner.Check.SCALE, ChecksRunner.Check.HEIGHTS),
    CONNECTIVITY(ChecksRunner.Check.ISOLATED, ChecksRunner.Check.DEAD_ENDS, ChecksRunner.Check.ISLANDS,
            ChecksRunner.Check.UNREACHABLE, ChecksRunner.Check.LINKS),
    GEOMETRY(ChecksRunner.Check.OVERLAPS, ChecksRunner.Check.LONG_SEGMENTS),
    SPEED(ChecksRunner.Check.SLOW_TURNS, ChecksRunner.Check.MEDIUM_TURNS, ChecksRunner.Check.REVERSE_LINKS),
    OUTSIDE_MAP(ChecksRunner.Check.BOUNDS);

    public final List<ChecksRunner.Check> checks;

    CheckGroup(ChecksRunner.Check... checks) {
        this.checks = Collections.unmodifiableList(Arrays.asList(checks));
    }

    /** The worst status of the group's checks. */
    public CheckStatus status(ChecksRunner.Report report) {
        CheckStatus[] all = new CheckStatus[checks.size()];
        for (int i = 0; i < all.length; i++) all[i] = report.get(checks.get(i)).status;
        return CheckStatus.worst(all);
    }

    /** The nodes the group's checks point at, in order, without repeats. */
    public List<MapNode> nodes(ChecksRunner.Report report) {
        LinkedHashSet<MapNode> nodes = new LinkedHashSet<>();
        for (ChecksRunner.Check c : checks) nodes.addAll(report.get(c).nodes);
        return new ArrayList<>(nodes);
    }
}
