package AutoDriveEditor.GUI.Checks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Everything the checks say about one node, and the most serious status among them. */
public final class NodeFindings {

    public final CheckStatus severity;
    public final List<NodeNote> notes;

    NodeFindings(CheckStatus severity, List<NodeNote> notes) {
        this.severity = severity;
        this.notes = Collections.unmodifiableList(new ArrayList<>(notes));
    }
}
