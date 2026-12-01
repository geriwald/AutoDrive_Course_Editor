package AutoDriveEditor.GUI.Checks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Everything the checks say about one node, for its hover box, and what its map badge shows:
 * the notes on the badge, their most serious status and the check that gave it. A note can be
 * left off the badge (an island is badged on one of its nodes only) and still be told in the box.
 */
public final class NodeFindings {

    /** the most serious status among the badged notes, null when none is badged */
    public final CheckStatus severity;
    /** the check of the most serious badged note, the first in check order on a tie: its glyph is the node's badge; null when none is badged */
    public final ChecksRunner.Check worst;
    public final List<NodeNote> notes;
    /** the check of each note, in the order of {@link #notes} */
    public final List<ChecksRunner.Check> checks;
    /** the status of each note's check, in the order of {@link #notes}: the colour of its icon in the hover box */
    public final List<CheckStatus> severities;
    /** whether each note counts on the map badge, in the order of {@link #notes} */
    public final List<Boolean> badged;

    /** Findings that are all on the badge. */
    NodeFindings(CheckStatus severity, ChecksRunner.Check worst, List<NodeNote> notes, List<ChecksRunner.Check> checks, List<CheckStatus> severities) {
        this(severity, worst, notes, checks, severities, Collections.nCopies(notes.size(), true));
    }

    NodeFindings(CheckStatus severity, ChecksRunner.Check worst, List<NodeNote> notes, List<ChecksRunner.Check> checks, List<CheckStatus> severities, List<Boolean> badged) {
        this.severity = severity;
        this.worst = worst;
        this.notes = Collections.unmodifiableList(new ArrayList<>(notes));
        this.checks = Collections.unmodifiableList(new ArrayList<>(checks));
        this.severities = Collections.unmodifiableList(new ArrayList<>(severities));
        this.badged = Collections.unmodifiableList(new ArrayList<>(badged));
    }

    /** How many notes the badge counts. */
    public int badgeCount() {
        int n = 0;
        for (boolean b : badged) if (b) n++;
        return n;
    }
}
