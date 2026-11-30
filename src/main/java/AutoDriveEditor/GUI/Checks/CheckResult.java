package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.Collections;
import java.util.List;

/**
 * Result of one check: its status, the locale key of its one-line verdict with the format
 * arguments, and the offending nodes (empty when the check has none to point at).
 */
public final class CheckResult {

    public final CheckStatus status;
    public final String verdictKey;
    public final Object[] args;
    public final List<MapNode> nodes;
    /** time the check took, set by the runner */
    public double millis;

    public CheckResult(CheckStatus status, String verdictKey, List<MapNode> nodes, Object... args) {
        this.status = status;
        this.verdictKey = verdictKey;
        this.nodes = nodes == null ? Collections.emptyList() : Collections.unmodifiableList(nodes);
        this.args = args;
    }
}
