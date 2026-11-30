package AutoDriveEditor.Classes.UI_Components;

import javax.swing.*;
import java.awt.*;

/**
 * Paints another icon with a small triangle in its bottom-right corner: the
 * mark of a toolbar tool that has more than one mode (a right click on the
 * button, or a shared shortcut, switches it).
 */
public class ModeMarkIcon implements Icon {

    private final Icon icon;

    public ModeMarkIcon(Icon icon) {
        this.icon = icon;
    }

    public Icon getIcon() { return icon; }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        icon.paintIcon(c, g, x, y);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int size = Math.max(4, getIconWidth() / 4);
        int right = x + getIconWidth() + 1;
        int bottom = y + getIconHeight() + 1;
        Polygon notch = new Polygon(new int[]{right, right, right - size}, new int[]{bottom - size, bottom, bottom}, 3);
        Color background = UIManager.getColor("Panel.background");
        g2.setColor(background != null ? background : Color.WHITE);
        g2.setStroke(new BasicStroke(1.5f));
        g2.draw(notch);
        Color foreground = UIManager.getColor("Label.foreground");
        g2.setColor(foreground != null ? foreground : Color.DARK_GRAY);
        g2.fill(notch);
        g2.dispose();
    }

    @Override
    public int getIconWidth() { return icon.getIconWidth(); }

    @Override
    public int getIconHeight() { return icon.getIconHeight(); }
}
