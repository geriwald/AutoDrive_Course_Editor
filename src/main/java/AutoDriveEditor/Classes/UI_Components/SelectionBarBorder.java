package AutoDriveEditor.Classes.UI_Components;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;

/**
 * Padding for a flat bar button, plus a short accent bar on one edge while the button is
 * selected: at the bottom on the Action Bar, on the left on the Tool Bar. The bar sits in the
 * padding, so it never touches the icon or the label.
 */
public class SelectionBarBorder implements Border {

    public enum Edge { BOTTOM, LEFT }

    private static final int BAR = 3;
    private final Insets insets;
    private final Edge edge;

    /** @param padding the space around the icon and label; the bar edge gets the bar's width on top */
    public SelectionBarBorder(Insets padding, Edge edge) {
        this.edge = edge;
        this.insets = new Insets(padding.top, padding.left + (edge == Edge.LEFT ? BAR : 0),
                padding.bottom + (edge == Edge.BOTTOM ? BAR : 0), padding.right);
    }

    @Override
    public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
        if (!(c instanceof AbstractButton) || !((AbstractButton) c).isSelected()) return;
        Color accent = UIManager.getColor("Component.accentColor");
        g.setColor(accent != null ? accent : new Color(38, 117, 191));
        if (edge == Edge.BOTTOM) {
            g.fillRect(x + 4, y + height - BAR, Math.max(0, width - 8), BAR);
        } else {
            g.fillRect(x, y + 3, BAR, Math.max(0, height - 6));
        }
    }

    @Override public Insets getBorderInsets(Component c) { return (Insets) insets.clone(); }
    @Override public boolean isBorderOpaque() { return false; }
}
