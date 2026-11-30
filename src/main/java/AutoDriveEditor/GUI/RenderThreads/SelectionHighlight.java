package AutoDriveEditor.GUI.RenderThreads;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;

/**
 * How selected nodes and the links between them stand out on the map: a thick ring
 * in the selection colour with a dark edge around each node, and a cased line along
 * every connection whose two ends are selected.
 */
public final class SelectionHighlight {

    private static final Color EDGE = new Color(0, 0, 0, 170);
    private static final Color CASING = new Color(0, 0, 0, 150);
    // gap between the node edge and the ring
    private static final double RING_GAP = 1.5;
    // width of the dark edge on each side of the ring
    private static final double EDGE_WIDTH = 1;

    private SelectionHighlight() {}

    /** A selection preview (area selection in progress) flips the stored state. */
    public static boolean isShownSelected(boolean selected, boolean previewToggled) {
        return selected != previewToggled;
    }

    public static boolean isHighlightedLink(boolean startSelected, boolean endSelected) {
        return startSelected && endSelected;
    }

    public static double ringStroke(double nodeSize) {
        return Math.max(2.5, nodeSize * 0.2);
    }

    /** Radius of the ring centre line, so the ring and its edge sit just outside the node. */
    public static double ringRadius(double nodeSize) {
        return nodeSize / 2 + RING_GAP + ringStroke(nodeSize) / 2;
    }

    public static int ringImageSize(double nodeSize) {
        double outer = ringRadius(nodeSize) + ringStroke(nodeSize) / 2 + EDGE_WIDTH;
        return (int) Math.ceil(2 * outer) + 2;
    }

    public static double casingOuterWidth(double nodeSize) {
        return Math.max(5, nodeSize * 0.45);
    }

    public static double casingInnerWidth(double nodeSize) {
        return Math.max(3, nodeSize * 0.3);
    }

    /** The ring drawn over a selected node, centred in its image. */
    public static BufferedImage createRingImage(double nodeSize, Color colour) {
        int size = ringImageSize(nodeSize);
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        double c = size / 2.0, r = ringRadius(nodeSize);
        Ellipse2D ring = new Ellipse2D.Double(c - r, c - r, 2 * r, 2 * r);
        float stroke = (float) ringStroke(nodeSize);
        g.setStroke(new BasicStroke((float) (stroke + 2 * EDGE_WIDTH)));
        g.setColor(EDGE);
        g.draw(ring);
        g.setStroke(new BasicStroke(stroke));
        g.setColor(colour);
        g.draw(ring);
        g.dispose();
        return image;
    }

    /** Dark casing with a core in the selection colour, drawn under a selected link. */
    public static void drawLinkCasing(Graphics2D g, Line2D line, double nodeSize, Color colour) {
        Stroke previous = g.getStroke();
        Color previousColour = g.getColor();
        g.setStroke(new BasicStroke((float) casingOuterWidth(nodeSize), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(CASING);
        g.draw(line);
        g.setStroke(new BasicStroke((float) casingInnerWidth(nodeSize), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(colour);
        g.draw(line);
        g.setStroke(previous);
        g.setColor(previousColour);
    }
}
