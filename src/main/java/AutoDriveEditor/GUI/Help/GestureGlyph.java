package AutoDriveEditor.GUI.Help;

import javax.swing.*;
import java.awt.*;

/**
 * A gesture drawn with glyphs only: the key caps held, then the mouse with its button coloured.
 * Shared by the Help panel, the Shortcuts view and the start page card.
 */
public class GestureGlyph extends JPanel {

    private final boolean mouseOnly;

    public GestureGlyph(GestureRow row) {
        // the mouse, with the keys to hold on one line under it
        super(new net.miginfocom.swing.MigLayout("wrap 1, insets 0, gap 0 1", "[center]"));
        setOpaque(false);
        mouseOnly = row.keys.isEmpty();
        JLabel mouse = new JLabel(LegendSymbols.mouse(row.mouse));
        mouse.setToolTipText(row.mouse.name().toLowerCase().replace('_', ' '));
        add(mouse);
        if (!row.keys.isEmpty()) add(new LegendSymbols.KeyCaps(row.keys).compact().withoutPlus());
    }

    /** @return true when the glyph is the mouse alone: it is centred in its column */
    public boolean isMouseOnly() { return mouseOnly; }

    /** The layout constraint that centres the glyph in a glyph column. */
    public String columnAlignment() { return "alignx center"; }
}
