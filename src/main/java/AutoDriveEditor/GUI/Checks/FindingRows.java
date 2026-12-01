package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.GUI.Labels.HoverCards;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.HoverRow;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** The findings of a node as hover box rows: each led by its check's badge icon, without a heading. */
public final class FindingRows {

    private FindingRows() {}

    /** Every finding of the node, those off its map badge included, in check order. */
    public static List<HoverCards.Finding> findings(NodeFindings findings) {
        List<HoverCards.Finding> list = new ArrayList<>();
        if (findings == null) return list;
        for (int i = 0; i < findings.notes.size(); i++) {
            NodeNote note = findings.notes.get(i);
            list.add(new HoverCards.Finding(CheckBadges.glyphOf(findings.checks.get(i)), findings.severities.get(i), note.key, note.args));
        }
        return list;
    }

    /** @param text the locale string of a key */
    public static List<HoverRow> rows(NodeFindings findings, Function<String, String> text) {
        return HoverCards.findingRows(findings(findings), text);
    }
}
