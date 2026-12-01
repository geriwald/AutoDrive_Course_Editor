package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static AutoDriveEditor.XMLConfig.EditorXML.*;

/**
 * The small drawing of the Detailed hover box: the hovered node, or the hovered link's two ends,
 * with one ring of neighbours and the links between them, in the map's own colours and arrows,
 * scaled to fit its frame. A zoom on the spot, readable at any map zoom.
 */
public final class HoverSchema {

    /** The smallest drawing, in px; it spans the box's inner width, its height 0.6 of that, never under the minimum. */
    public static final int MIN_WIDTH = 120, MIN_HEIGHT = 80;
    private static final double HEIGHT_PER_WIDTH = 0.6;
    private static final int PAD = 10;
    // the marks at the smallest width; they grow with the width, the hovered node up to the map's largest node
    private static final double NODE = 7, HOVERED_NODE = 9, ARROW = 8, LINE = 1.5, RING_WIDTH = 1.6, EDGE_WIDTH = 1;
    private static final double MAX_GROWTH = AutoDriveEditor.GUI.NodeScreenSize.MAX_NODE_SIZE / HOVERED_NODE;
    // the start page banner's green tile with a light grey grid, a cell every GRID px
    private static final Color GROUND = AutoDriveEditor.GUI.ArtColours.TILE, GRID_LINE = new Color(200, 200, 200, 90);
    private static final int GRID = 16;
    private static final Color EDGE = new Color(0, 0, 0, 90), RING = Color.WHITE;

    private HoverSchema() {}

    /** The sizes of the drawing's marks, in px: one growth for all, in proportion to its width. */
    public static final class Marks {
        public final double node, hoveredNode, arrow, line, ring, edge;

        Marks(double k) {
            node = NODE * k;
            hoveredNode = HOVERED_NODE * k;
            arrow = ARROW * k;
            line = LINE * k;
            ring = RING_WIDTH * k;
            edge = EDGE_WIDTH * k;
        }
    }

    public static Marks marks(int width) {
        return new Marks(Math.max(1, Math.min(MAX_GROWTH, (double) width / MIN_WIDTH)));
    }

    /** The drawing's height for its width. */
    public static int heightFor(int width) {
        return Math.max(MIN_HEIGHT, (int) Math.round(width * HEIGHT_PER_WIDTH));
    }

    /** The node and every node linked to it, either way, reverse links into it included. */
    public static Set<MapNode> ringOf(MapNode node, Collection<MapNode> all) {
        Set<MapNode> ring = new HashSet<>();
        ring.add(node);
        ring.addAll(node.outgoing);
        ring.addAll(node.incoming);
        // a reverse link into the node is only in the other node's outgoing list
        for (MapNode n : all) if (n.outgoing.contains(node)) ring.add(n);
        return ring;
    }

    /** Both ends of the link with their rings. */
    public static Set<MapNode> ringOf(HoverHighlight.HoveredLink link, Collection<MapNode> all) {
        Set<MapNode> ring = ringOf(link.a, all);
        ring.addAll(ringOf(link.b, all));
        return ring;
    }

    /** World X and Z to the drawing: one scale for both, centred in the frame less its padding. */
    public static final class Fit {
        final double scale, offsetX, offsetY;

        Fit(double scale, double offsetX, double offsetY) {
            this.scale = scale;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
        }

        public Point2D apply(MapNode n) {
            return new Point2D.Double(offsetX + n.x * scale, offsetY + n.z * scale);
        }
    }

    public static Fit fit(Collection<MapNode> nodes, int width, int height, int pad) {
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (MapNode n : nodes) {
            minX = Math.min(minX, n.x);
            maxX = Math.max(maxX, n.x);
            minZ = Math.min(minZ, n.z);
            maxZ = Math.max(maxZ, n.z);
        }
        double spanX = maxX - minX, spanZ = maxZ - minZ, roomX = width - 2.0 * pad, roomZ = height - 2.0 * pad;
        double scale = spanX <= 0 && spanZ <= 0 ? 1 : Math.min(spanX > 0 ? roomX / spanX : Double.MAX_VALUE, spanZ > 0 ? roomZ / spanZ : Double.MAX_VALUE);
        double offsetX = width / 2.0 - (minX + maxX) / 2 * scale, offsetY = height / 2.0 - (minZ + maxZ) / 2 * scale;
        return new Fit(scale, offsetX, offsetY);
    }

    /**
     * Draws the ring in a width x height frame at (0, 0): the hovered node, or the hovered link's
     * ends, larger and ringed in white, their links marked as on the map.
     */
    public static void paint(Graphics2D g0, int width, int height, Set<MapNode> ring, MapNode hoveredNode, HoverHighlight.HoveredLink hoveredLink) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        RoundRectangle2D frame = new RoundRectangle2D.Double(0, 0, width - 1, height - 1, 6, 6);
        g.setColor(GROUND);
        g.fill(frame);
        g.clip(frame);
        g.setColor(GRID_LINE);
        g.setStroke(new BasicStroke(1f));
        for (int x = GRID / 2; x < width; x += GRID) g.drawLine(x, 0, x, height);
        for (int y = GRID / 2; y < height; y += GRID) g.drawLine(0, y, width, y);
        Fit fit = fit(ring, width, height, PAD);

        List<ConnectionDrawThread.ConnectionDrawList> links = new ArrayList<>();
        for (MapNode start : ring) {
            for (MapNode target : start.outgoing) {
                if (!ring.contains(target)) continue;
                ConnectionDrawThread.ConnectionDrawList entry = ConnectionDrawThread.linkEntry(start, target, fit.apply(start), fit.apply(target),
                        start.flag, target.flag, false, false);
                boolean marked = ConnectionDrawThread.isMarked(start, target, hoveredNode, hoveredLink, false, false);
                if (entry != null) links.add(ConnectionDrawThread.marked(entry, marked));
            }
        }
        Marks m = marks(width);
        g.setStroke(new BasicStroke((float) m.line));
        ConnectionDrawThread.drawLinks(g, links, m.node, m.arrow, bFilledArrows, 1f, bCentredArrows);

        for (MapNode n : ring) {
            boolean hovered = n == hoveredNode || (hoveredLink != null && hoveredLink.hasEnd(n));
            double d = hovered ? m.hoveredNode : m.node;
            Point2D p = fit.apply(n);
            Ellipse2D dot = new Ellipse2D.Double(p.getX() - d / 2, p.getY() - d / 2, d, d);
            Color fill = MapNode.isSubprio(n.flag) ? colourNodeSubprio : colourNodeRegular;
            g.setColor(fill != null ? fill : Color.GRAY);
            g.fill(dot);
            g.setStroke(new BasicStroke((float) (hovered ? m.ring : m.edge)));
            g.setColor(hovered ? RING : EDGE);
            g.draw(dot);
        }
        g.dispose();
    }
}
