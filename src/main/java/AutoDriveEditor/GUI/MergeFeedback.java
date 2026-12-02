package AutoDriveEditor.GUI;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

import static AutoDriveEditor.GUI.MapPanel.nodeSizeScaledHalf;
import static AutoDriveEditor.GUI.MapPanel.worldPosToScreenPos;

/**
 * The node a drop merges into: a ring around it and a small label beside it, "Merge", or why it
 * cannot in the warning colour. Shared by every gesture that merges on a drop.
 */
public final class MergeFeedback {

    public static final Color MERGE = new Color(255, 230, 80), REFUSED = new Color(230, 70, 60);

    private MergeFeedback() {}

    public static void draw(Graphics2D g2, MapNode node, String text, boolean refused) {
        Point p = worldPosToScreenPos(node.x, node.z);
        double r = Math.max(8, nodeSizeScaledHalf + 6);
        Color colour = refused ? REFUSED : MERGE;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(colour);
        g2.setStroke(new BasicStroke(2.5f));
        g2.draw(new Ellipse2D.Double(p.x - r, p.y - r, 2 * r, 2 * r));
        g2.setFont(g2.getFont().deriveFont(Font.BOLD, 11f));
        FontMetrics fm = g2.getFontMetrics();
        double x = p.x + r + 4, y = p.y - r - 4;
        g2.fill(new RoundRectangle2D.Double(x, y - 12, fm.stringWidth(text) + 10, 17, 6, 6));
        g2.setColor(refused ? Color.WHITE : Color.BLACK);
        g2.drawString(text, (float) x + 5, (float) y + 1);
    }
}
