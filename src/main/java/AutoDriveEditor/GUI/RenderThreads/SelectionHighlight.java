package AutoDriveEditor.GUI.RenderThreads;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

/**
 * How selected nodes stand out on the map: a thick ring in the selection colour with
 * a dark edge around each node. Arrows ending at a selected node stop outside its ring.
 */
public final class SelectionHighlight {

    private static final Color EDGE = new Color(0, 0, 0, 170);
    // gap between the node edge and the ring
    private static final double RING_GAP = 1.5;
    // width of the dark edge on each side of the ring
    private static final double EDGE_WIDTH = 1;

    private SelectionHighlight() {}

    /** A selection preview (area selection in progress) flips the stored state. */
    public static boolean isShownSelected(boolean selected, boolean previewToggled) {
        return selected != previewToggled;
    }

    public static double ringStroke(double nodeSize) {
        return Math.max(2.5, nodeSize * 0.2);
    }

    /** Radius of the ring centre line, so the ring and its edge sit just outside the node. */
    public static double ringRadius(double nodeSize) {
        return ringRadius(nodeSize, ringStroke(nodeSize));
    }

    /** Radius of the centre line of a ring of the given stroke, at the same gap from the node. */
    public static double ringRadius(double nodeSize, double stroke) {
        return nodeSize / 2 + RING_GAP + stroke / 2;
    }

    public static int ringImageSize(double nodeSize) {
        return ringImageSize(nodeSize, ringStroke(nodeSize));
    }

    private static int ringImageSize(double nodeSize, double stroke) {
        double outer = ringRadius(nodeSize, stroke) + stroke / 2 + EDGE_WIDTH;
        return (int) Math.ceil(2 * outer) + 2;
    }

    /** Distance from the end node centre at which an arrow tip stays visible: outside its ring when selected. */
    public static double arrowTipRadius(double nodeSize, boolean endSelected) {
        return endSelected ? ringRadius(nodeSize) + ringStroke(nodeSize) / 2 + EDGE_WIDTH : nodeSize / 2;
    }

    /** The ring drawn over a selected node, centred in its image. */
    public static BufferedImage createRingImage(double nodeSize, Color colour) {
        return createRingImage(nodeSize, colour, ringStroke(nodeSize));
    }

    /** A ring of the given stroke, such as the thinner one of the hovered node's neighbours. */
    public static BufferedImage createRingImage(double nodeSize, Color colour, double ringStroke) {
        int size = ringImageSize(nodeSize, ringStroke);
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        double c = size / 2.0, r = ringRadius(nodeSize, ringStroke);
        Ellipse2D ring = new Ellipse2D.Double(c - r, c - r, 2 * r, 2 * r);
        float stroke = (float) ringStroke;
        g.setStroke(new BasicStroke((float) (stroke + 2 * EDGE_WIDTH)));
        g.setColor(EDGE);
        g.draw(ring);
        g.setStroke(new BasicStroke(stroke));
        g.setColor(colour);
        g.draw(ring);
        g.dispose();
        return image;
    }
}
