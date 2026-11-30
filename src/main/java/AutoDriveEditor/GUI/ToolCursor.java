package AutoDriveEditor.GUI;

import AutoDriveEditor.Classes.UI_Components.ModeMarkIcon;
import AutoDriveEditor.Classes.UI_Components.ScaledIcon;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;
import AutoDriveEditor.Managers.ButtonManager;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

import static AutoDriveEditor.AutoDriveEditor.editorSplitPane;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;

/**
 * The map's mouse pointer: an arrow with the active tool's icon beside it, as a native
 * cursor so it follows the mouse with no lag. A special cursor (the move cursor over a
 * curve control point) takes precedence. The Select tool, no tool, or a system without
 * custom cursors keep the default arrow.
 */
public final class ToolCursor {

    private static Cursor special;
    private static Cursor tool;

    private ToolCursor() {}

    /** The cursor to show: the special one, else the tool's, else the default arrow. */
    public static Cursor choose(Cursor special, Cursor tool) {
        if (special != null) return special;
        return tool != null ? tool : Cursor.getDefaultCursor();
    }

    /** Sets or clears (null) the special cursor that takes precedence over the tool cursor. */
    public static void setSpecial(Cursor cursor) {
        special = cursor;
        apply();
    }

    /** Shows the cursor of the given tool, or the default arrow for none or the Select tool. */
    public static void showTool(ButtonManager.ButtonInterface button) {
        tool = cursorFor(button);
        apply();
    }

    private static void apply() {
        // no map panel yet (start-up, tests without a window)
        if (editorSplitPane == null || getMapPanel() == null) return;
        getMapPanel().setCursor(choose(special, tool));
    }

    private static Cursor cursorFor(ButtonManager.ButtonInterface button) {
        if (button == null || button instanceof MultiSelectButton || button.getButton() == null) return null;
        Icon icon = button.getButton().getIcon();
        if (icon instanceof ModeMarkIcon) icon = ((ModeMarkIcon) icon).getIcon();
        if (icon instanceof ScaledIcon) icon = ((ScaledIcon) icon).getIcon();
        if (icon == null) return null;
        try {
            Toolkit toolkit = Toolkit.getDefaultToolkit();
            BufferedImage image = compose(icon, button.getButton(), toolkit.getBestCursorSize(32, 32));
            return image == null ? null : toolkit.createCustomCursor(image, new Point(0, 0), button.getButtonID());
        } catch (HeadlessException | IndexOutOfBoundsException e) {
            return null;
        }
    }

    /**
     * The cursor image: the arrow with its tip at the top-left corner (the hotspot) and the
     * icon, at half the cursor size, in the bottom-right corner.
     * @return null when the system offers no usable cursor size
     */
    public static BufferedImage compose(Icon icon, Component c, Dimension size) {
        if (size == null || size.width < 16 || size.height < 16) return null;
        int s = Math.min(size.width, size.height);
        BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        double k = s / 32.0;
        Path2D arrow = new Path2D.Double();
        arrow.moveTo(0.5 * k, 0.5 * k);
        arrow.lineTo(0.5 * k, 17 * k);
        arrow.lineTo(4.5 * k, 13 * k);
        arrow.lineTo(7.5 * k, 19.5 * k);
        arrow.lineTo(10 * k, 18.5 * k);
        arrow.lineTo(7 * k, 12 * k);
        arrow.lineTo(12 * k, 12 * k);
        arrow.closePath();
        g.setColor(Color.WHITE);
        g.fill(arrow);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke((float) Math.max(1, k)));
        g.draw(arrow);

        int iconSize = s / 2;
        Graphics2D gi = (Graphics2D) g.create();
        gi.translate(size.width - iconSize, size.height - iconSize);
        gi.scale(iconSize / (double) icon.getIconWidth(), iconSize / (double) icon.getIconHeight());
        icon.paintIcon(c, gi, 0, 0);
        gi.dispose();
        g.dispose();
        return image;
    }
}
