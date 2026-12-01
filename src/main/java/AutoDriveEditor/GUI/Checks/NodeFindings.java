package AutoDriveEditor.GUI.Checks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Everything the checks say about one node, the most serious status among them and the check that gave it. */
public final class NodeFindings {

    public final CheckStatus severity;
    /** the check of the most serious finding, the first in check order on a tie: its glyph is the node's badge */
    public final ChecksRunner.Check worst;
    public final List<NodeNote> notes;
    /** the check of each note, in the order of {@link #notes} */
    public final List<ChecksRunner.Check> checks;
    /** the status of each note's check, in the order of {@link #notes}: the colour of its icon in the hover box */
    public final List<CheckStatus> severities;

    NodeFindings(CheckStatus severity, ChecksRunner.Check worst, List<NodeNote> notes, List<ChecksRunner.Check> checks, List<CheckStatus> severities) {
        this.severity = severity;
        this.worst = worst;
        this.notes = Collections.unmodifiableList(new ArrayList<>(notes));
        this.checks = Collections.unmodifiableList(new ArrayList<>(checks));
        this.severities = Collections.unmodifiableList(new ArrayList<>(severities));
    }
}
