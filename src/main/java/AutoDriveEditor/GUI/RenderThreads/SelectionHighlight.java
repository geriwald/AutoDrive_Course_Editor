package AutoDriveEditor.GUI.RenderThreads;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

/**
 * How selected nodes stand out on the map: a thick ring in the selection colour with
 * a dark edge around each node. Arrows ending at a selected node stop outside its ring.
 * <p>
 * The ring follows the node's drawn size: at full size it keeps its fixed gap, stroke and
 * edge, but on small nodes (far zoom) the whole ring, edge included, stays within
 * {@link #SMALL_NODE_RING_RATIO} times the node diameter, so a dense selected path does not
 * turn into one thick band. Gap, stroke and edge shrink together; a stroke stops at its
 * floor, and on the tiniest nodes the ring then laps over the node's rim rather than grow.
 */
public final class SelectionHighlight {

    private static final Color EDGE = new Color(0, 0, 0, 170);
    // gap between the node edge and the ring, at full size
    private static final double RING_GAP = 1.5;
    // width of the dark edge on each side of the ring, at full size
    private static final double EDGE_WIDTH = 1;
    // the selection ring's floor, above the 1 px floor of thinner rings so a hovered node's
    // ring stays thicker than its neighbours' at every size
    private static final double MIN_RING_STROKE = 1.5;
    private static final double MIN_STROKE = 1;
    /** Largest ring diameter, edge included, over the node diameter on small nodes. */
    public static final double SMALL_NODE_RING_RATIO = 1.6;
    // up to this node size the ratio above holds; it then eases up to the full-size look
    private static final double SMALL_NODE_SIZE = 7;
    // node size by which the ring has its full-size look (the largest node at the default setting)
    private static final double FULL_NODE_SIZE = 13;
    private static final double FULL_NODE_RING_RATIO = 1.8;

    private SelectionHighlight() {}

    /** A selection preview (area selection in progress) flips the stored state. */
    public static boolean isShownSelected(boolean selected, boolean previewToggled) {
        // the resample preview shows the old and the new nodes itself: no ring over them
        if (AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ResamplePreview.hidesSelection()) return false;
        return selected != previewToggled;
    }

    private static double fullSizeStroke(double nodeSize) {
        return Math.max(2.5, nodeSize * 0.2);
    }

    // how far past the node rim the ring may reach, edge included
    private static double reachBudget(double nodeSize) {
        double t = Math.min(1, Math.max(0, (nodeSize - SMALL_NODE_SIZE) / (FULL_NODE_SIZE - SMALL_NODE_SIZE)));
        double ratio = SMALL_NODE_RING_RATIO + t * (FULL_NODE_RING_RATIO - SMALL_NODE_RING_RATIO);
        return (ratio - 1) / 2 * nodeSize;
    }

    /** 1 at full size; below, the factor gap, stroke and edge are scaled by to fit the budget. */
    private static double shrink(double nodeSize) {
        double fullReach = RING_GAP + fullSizeStroke(nodeSize) + EDGE_WIDTH;
        return Math.min(1, reachBudget(nodeSize) / fullReach);
    }

    public static double ringStroke(double nodeSize) {
        return Math.max(MIN_RING_STROKE, fullSizeStroke(nodeSize) * shrink(nodeSize));
    }

    /** A ring that is strokeAtFullSize thick on a full-size node, shrunk with the node, never under a pixel. */
    public static double scaledStroke(double nodeSize, double strokeAtFullSize) {
        return Math.max(MIN_STROKE, strokeAtFullSize * shrink(nodeSize));
    }

    /** Width of the dark edge on each side of a ring around a node of this size. */
    public static double edgeWidth(double nodeSize) {
        return EDGE_WIDTH * shrink(nodeSize);
    }

    // node rim to ring: negative on the tiniest nodes, where the floored stroke laps over the rim
    private static double gap(double nodeSize) {
        return Math.min(RING_GAP, reachBudget(nodeSize) - ringStroke(nodeSize) - edgeWidth(nodeSize));
    }

    /** Radius of the ring centre line, so the ring and its edge sit just outside the node. */
    public static double ringRadius(double nodeSize) {
        return ringRadius(nodeSize, ringStroke(nodeSize));
    }

    /** Radius of the centre line of a ring of the given stroke, at the same gap from the node. */
    public static double ringRadius(double nodeSize, double stroke) {
        return nodeSize / 2 + gap(nodeSize) + stroke / 2;
    }

    /** Outer radius of a ring of the given stroke, its dark edge included. */
    public static double ringOuterRadius(double nodeSize, double stroke) {
        return ringRadius(nodeSize, stroke) + stroke / 2 + edgeWidth(nodeSize);
    }

    public static int ringImageSize(double nodeSize) {
        return ringImageSize(nodeSize, ringStroke(nodeSize));
    }

    private static int ringImageSize(double nodeSize, double stroke) {
        return (int) Math.ceil(2 * ringOuterRadius(nodeSize, stroke)) + 2;
    }

    /** Distance from the end node centre at which an arrow tip stays visible: outside its ring when selected. */
    public static double arrowTipRadius(double nodeSize, boolean endSelected) {
        return endSelected ? ringOuterRadius(nodeSize, ringStroke(nodeSize)) : nodeSize / 2;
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
        g.setStroke(new BasicStroke((float) (stroke + 2 * edgeWidth(nodeSize))));
        g.setColor(EDGE);
        g.draw(ring);
        g.setStroke(new BasicStroke(stroke));
        g.setColor(colour);
        g.draw(ring);
        g.dispose();
        return image;
    }
}
