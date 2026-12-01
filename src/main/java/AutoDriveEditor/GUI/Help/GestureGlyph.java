package AutoDriveEditor.GUI.Help;

import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;

/**
 * A gesture drawn with glyphs only: the key caps held, stacked one under the other on the left,
 * then the mouse with its button coloured, the stack centred on the mouse.
 * Shared by the Help panel, the Shortcuts view and the start page card.
 */
public class GestureGlyph extends JPanel {

    private static final int KEYS_GAP = 3;

    private final GestureRow row;
    private final boolean mouseOnly, keysOnly;
    private final JComponent keys;
    private final JLabel mouse;

    public GestureGlyph(GestureRow row) {
        setOpaque(false);
        this.row = row;
        mouseOnly = row.keys.isEmpty();
        keysOnly = row.isKeysOnly();
        // keys held with the mouse stack one under the other; keys alone sit side by side
        keys = new JPanel(keysOnly ? new MigLayout("insets 0, gap 2 0", "", "[center]") : new MigLayout("wrap 1, insets 0, gap 0 1", "[center]"));
        keys.setOpaque(false);
        for (String k : row.keys) {
            // keys alone stand as tall as a mouse would; keys held with the mouse stack compact
            LegendSymbols.KeyCaps cap = new LegendSymbols.KeyCaps(java.util.Collections.singletonList(k)).withoutPlus();
            keys.add(keysOnly ? cap : cap.compact());
        }
        if (keysOnly) {
            mouse = new JLabel();
        } else {
            mouse = new JLabel(row.alsoMouse == null ? LegendSymbols.mouse(row.mouse) : new PairIcon(LegendSymbols.mouse(row.mouse), LegendSymbols.mouse(row.alsoMouse)));
            mouse.setToolTipText(row.mouse.name().toLowerCase().replace('_', ' ')
                    + (row.alsoMouse != null ? " or " + row.alsoMouse.name().toLowerCase().replace('_', ' ') : ""));
        }
        setColumns(keys.getPreferredSize().width, mouse.getPreferredSize().width);
    }

    /**
     * Fixes the width of the key stack and of the mouse, so glyphs that share a column put their mice
     * at the same x. A key width of 0 drops the key column.
     */
    public void setColumns(int keysWidth, int mouseWidth) {
        removeAll();
        if (keysOnly) {
            // keys alone stand where the mice of the other rows are, left-aligned in the glyph column
            setLayout(new MigLayout("insets 0, gap 0", "[]", "[center]"));
            add(keys);
            revalidate();
            return;
        }
        String mouseColumn = "[" + mouseWidth + "!, center]";
        if (keysWidth <= 0) {
            setLayout(new MigLayout("insets 0, gap 0", mouseColumn, "[center]"));
            add(mouse);
        } else {
            setLayout(new MigLayout("insets 0, gap " + KEYS_GAP + " 0", "[" + keysWidth + "!, center]" + mouseColumn, "[center]"));
            add(keys);
            add(mouse);
        }
        revalidate();
    }

    /** Lines the mice of these glyphs up: every key stack and every mouse gets the width of the widest one. */
    public static void alignMice(java.util.List<GestureGlyph> glyphs) {
        int keysWidth = 0, mouseWidth = 0;
        for (GestureGlyph g : glyphs) {
            if (g.keysOnly) continue;
            if (!g.mouseOnly) keysWidth = Math.max(keysWidth, g.keys.getPreferredSize().width);
            mouseWidth = Math.max(mouseWidth, g.mouse.getPreferredSize().width);
        }
        for (GestureGlyph g : glyphs) g.setColumns(keysWidth, mouseWidth);
    }

    public GestureRow getRow() { return row; }

    /** @return true when the glyph is keys alone */
    public boolean isKeysOnly() { return keysOnly; }

    /** @return true when the glyph is the mouse alone */
    public boolean isMouseOnly() { return mouseOnly; }

    JComponent keys() { return keys; }

    JLabel mouse() { return mouse; }

    /** The layout constraint for the glyph in a glyph column: aligned glyphs all have the same width. */
    public String columnAlignment() { return "alignx left"; }

    /** Two mouse icons side by side, for a row whose two gestures mean the same. */
    private static final class PairIcon implements Icon {
        private static final int GAP = 2;
        private final Icon first, second;

        PairIcon(Icon first, Icon second) { this.first = first; this.second = second; }

        @Override
        public void paintIcon(java.awt.Component c, java.awt.Graphics g, int x, int y) {
            int h = getIconHeight();
            first.paintIcon(c, g, x, y + (h - first.getIconHeight()) / 2);
            second.paintIcon(c, g, x + first.getIconWidth() + GAP, y + (h - second.getIconHeight()) / 2);
        }

        @Override
        public int getIconWidth() { return first.getIconWidth() + GAP + second.getIconWidth(); }

        @Override
        public int getIconHeight() { return Math.max(first.getIconHeight(), second.getIconHeight()); }
    }
}
