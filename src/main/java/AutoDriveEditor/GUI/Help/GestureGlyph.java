package AutoDriveEditor.GUI.Help;

import javax.swing.*;
import java.awt.*;

/**
 * A gesture drawn with glyphs only: the key caps held, then the mouse with its button coloured.
 * Shared by the Help panel, the Shortcuts view and the start page card.
 */
public class GestureGlyph extends JPanel {

    public GestureGlyph(GestureRow row) {
        super(new FlowLayout(FlowLayout.LEFT, 1, 0));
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
}
