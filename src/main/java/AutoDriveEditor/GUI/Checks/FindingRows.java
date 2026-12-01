package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.GUI.Labels.MapLabelRenderer;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.HoverRow;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** The findings of a node as hover box rows: each led by its check's badge icon, without a heading. */
public final class FindingRows {

    private FindingRows() {}

    /** @param text the locale string of a key */
    public static List<HoverRow> rows(NodeFindings findings, Function<String, String> text) {
        List<HoverRow> rows = new ArrayList<>();
        for (int i = 0; i < findings.notes.size(); i++) {
            NodeNote note = findings.notes.get(i);
            CheckBadges.Glyph glyph = CheckBadges.glyphOf(findings.checks.get(i));
            CheckStatus severity = findings.severities.get(i);
            // the first row starts the section, so a rule still parts it from the lines above
            rows.add(new HoverRow(i == 0, null, size -> CheckBadges.inlineImage(glyph, severity, size),
                    MapLabelRenderer.hoverSegments(String.format(text.apply(note.key), note.args), false)));
        }
        return rows;
    }
}
