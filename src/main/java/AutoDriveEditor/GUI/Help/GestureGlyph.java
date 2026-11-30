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
        super(new FlowLayout(FlowLayout.LEFT, 1, 0));
        mouseOnly = row.keys.isEmpty();
        setOpaque(false);
        if (!row.keys.isEmpty()) {
            add(new LegendSymbols.KeyCaps(row.keys).compact());
            JLabel plus = new JLabel("+");
            plus.setForeground(UIManager.getColor("Label.disabledForeground"));
            add(plus);
        }
        JLabel mouse = new JLabel(LegendSymbols.mouse(row.mouse));
        mouse.setToolTipText(row.mouse.name().toLowerCase().replace('_', ' '));
        add(mouse);
    }

    /** @return true when the glyph is the mouse alone: it is centred in its column */
    public boolean isMouseOnly() { return mouseOnly; }

    /** The layout constraint that centres a mouse-only glyph in a glyph column. */
    public String columnAlignment() { return mouseOnly ? "alignx center" : "alignx left"; }
}
