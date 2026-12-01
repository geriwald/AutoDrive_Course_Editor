package AutoDriveEditor.GUI.Help;

import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Controls table of the Help panel: one row per gesture, its glyph on the left, what it does on
 * the right, with light grid lines. A row can be highlighted, e.g. when its gesture is clicked in the
 * Tool panel's gestures bar.
 */
public class ControlsTable extends JPanel {

    private final List<GestureRow> rows;
    private final List<JPanel> rowPanels = new ArrayList<>();
    private String highlighted;

    public ControlsTable(List<GestureRow> rows) {
        super(new MigLayout("wrap 1, insets 0, gap 0 0", "[grow, fill]"));
        this.rows = new ArrayList<>(rows);
        setOpaque(false);
        List<GestureGlyph> glyphs = new ArrayList<>();
        for (GestureRow r : rows) glyphs.add(new GestureGlyph(r));
        GestureGlyph.alignMice(glyphs);
        int column = 24;
        for (GestureGlyph g : glyphs) column = Math.max(column, g.getPreferredSize().width);
        Color grid = gridColour();
        for (int i = 0; i < rows.size(); i++) {
            JPanel row = new JPanel(new MigLayout("insets 0, gap 0", "[" + (column + 12) + "!][grow, fill]", "[grow, fill]"));
            row.setOpaque(false);
            JPanel glyphCell = new JPanel(new MigLayout("insets 4 6 4 6, gap 0", "[]", "[center]"));
            glyphCell.setOpaque(false);
            glyphCell.add(glyphs.get(i), glyphs.get(i).columnAlignment());
            glyphCell.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, grid));
            WrappedText text = new WrappedText(getLocaleString(rows.get(i).meaningKey));
            text.setFont(GuidePanel.bodyFont());
            text.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
            row.add(glyphCell, "grow");
            row.add(text, "wmin 0, aligny center");
            // the outer lines: the top of the first row and the bottom of every row, plus both sides
            Border lines = BorderFactory.createMatteBorder(i == 0 ? 1 : 0, 1, 1, 1, grid);
            row.setBorder(lines);
            rowPanels.add(row);
            add(row);
        }
    }

    /** The grid lines: the theme's border colour, a light grey on light themes and a soft grey on dark ones. */
    public Color gridColour() {
        Color border = UIManager.getColor("Component.borderColor");
        Color bg = UIManager.getColor("Panel.background");
        if (border == null) border = new Color(0xD0D0D0);
        if (bg == null) return border;
        // halfway between the border colour and the background: present, never louder than the text
        return blend(border, bg, 0.35f);
    }

    private static Color blend(Color a, Color b, float t) {
        return new Color(Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    public int rowCount() { return rows.size(); }

    public JPanel rowComponent(int index) { return rowPanels.get(index); }

    /** @return the meaning key of the highlighted row, or null */
    public String highlightedKey() { return highlighted; }

    /** Highlights the row of this gesture, and only it; returns its component, or null when the table has no such row. */
    public JComponent highlight(String meaningKey) {
        highlighted = null;
        JComponent found = null;
        Color tint = highlightColour();
        for (int i = 0; i < rows.size(); i++) {
            JPanel row = rowPanels.get(i);
            boolean on = rows.get(i).meaningKey.equals(meaningKey);
            row.setOpaque(on);
            row.setBackground(on ? tint : null);
            if (on) {
                highlighted = meaningKey;
                found = row;
            }
        }
        repaint();
        return found;
    }

    // the accent, softened over the background
    private static Color highlightColour() {
        Color accent = UIManager.getColor("Component.accentColor");
        Color bg = UIManager.getColor("Panel.background");
        if (accent == null) accent = new Color(38, 117, 191);
        if (bg == null) bg = Color.WHITE;
        return blend(accent, bg, 0.72f);
    }
}
