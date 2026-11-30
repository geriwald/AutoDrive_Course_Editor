package AutoDriveEditor.Classes.UI_Components;

import javax.swing.*;
import java.awt.*;

/** Paints another icon at a smaller square size. The wrapped icon keeps its own state and animation. */
public class ScaledIcon implements Icon {

    private final Icon icon;
    private final int size;

    public ScaledIcon(Icon icon, int size) {
        this.icon = icon;
        this.size = size;
    }

    public Icon getIcon() { return icon; }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.translate(x, y);
        g2.scale(size / (double) icon.getIconWidth(), size / (double) icon.getIconHeight());
        icon.paintIcon(c, g2, 0, 0);
        g2.dispose();
    }

    @Override
    public int getIconWidth() { return size; }

    @Override
    public int getIconHeight() { return size; }
}
