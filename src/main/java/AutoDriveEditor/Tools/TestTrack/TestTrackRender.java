package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Collection;

/**
 * A headless picture of the test network on a plain background: links by type, nodes, the
 * destinations, the chosen area, the spawn and the existing network nearby in grey. Map
 * orientation (north up, so world z grows downwards).
 */
public final class TestTrackRender {

    private static final Color GROUND = new Color(0xE9EFE1);
    private static final Color AREA = new Color(0x8FA37A);
    private static final Color EXISTING = new Color(0xB0B0B0);
    private static final Color ONE_WAY = new Color(0x1F5FBF);
    private static final Color TWO_WAY = new Color(0x3A3A3A);
    private static final Color REVERSE = new Color(0xD9480F);
    private static final Color REVERSE_ONE_WAY = new Color(0x9C36B5);
    private static final Color MARKER = new Color(0xC92A2A);
    private static final Color SPAWN = new Color(0xE67700);

    private TestTrackRender() {}

    public static void write(File png, Collection<MapNode> added, Collection<MapNode> existing, Rectangle2D area, Point2D spawn, double pxPerMetre)
            throws IOException {
        Rectangle2D view = (Rectangle2D) area.clone();
        if (spawn != null) view.add(spawn);
        double pad = 25;
        view.setRect(view.getX() - pad, view.getY() - pad, view.getWidth() + 2 * pad, view.getHeight() + 2 * pad);
        int w = (int) Math.ceil(view.getWidth() * pxPerMetre), h = (int) Math.ceil(view.getHeight() * pxPerMetre) + 40;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(GROUND);
        g.fillRect(0, 0, w, h);
        AffineTransform world = new AffineTransform();
        world.scale(pxPerMetre, pxPerMetre);
        world.translate(-view.getX(), -view.getY());

        g.setColor(AREA);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{8, 6}, 0));
        g.draw(world.createTransformedShape(area));

        g.setStroke(new BasicStroke(1.5f));
        g.setColor(EXISTING);
        for (MapNode a : existing) {
            if (!view.contains(a.x, a.z)) continue;
            for (MapNode b : a.outgoing) g.draw(world.createTransformedShape(new Line2D.Double(a.x, a.z, b.x, b.z)));
        }

        for (MapNode a : added) {
            for (MapNode b : a.outgoing) {
                LinkType type = LinkKinds.kindOf(a, b);
                if (type == null) continue;
                if (type == LinkType.TWO_WAY && a.id > b.id) continue;
                Point2D p = world.transform(new Point2D.Double(a.x, a.z), null), q = world.transform(new Point2D.Double(b.x, b.z), null);
                g.setColor(colour(type));
                g.setStroke(new BasicStroke(type == LinkType.TWO_WAY ? 2.5f : 1.6f));
                g.draw(new Line2D.Double(p, q));
                if (type != LinkType.TWO_WAY && p.distance(q) >= 10) arrow(g, p, q);
            }
        }
        g.setColor(new Color(0x222222));
        for (MapNode n : added) {
            Point2D p = world.transform(new Point2D.Double(n.x, n.z), null);
            g.fill(new Rectangle2D.Double(p.getX() - 1.2, p.getY() - 1.2, 2.4, 2.4));
        }
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        java.util.List<Rectangle> placed = new java.util.ArrayList<>();
        for (MapNode n : added) {
            if (!n.hasMapMarker()) continue;
            Point2D p = world.transform(new Point2D.Double(n.x, n.z), null);
            g.setColor(MARKER);
            g.fillOval((int) p.getX() - 4, (int) p.getY() - 4, 8, 8);
            placeLabel(g, n.getMarkerName().replaceFirst("^TT ", ""), p, placed);
        }
        if (spawn != null) {
            Point2D p = world.transform(spawn, null);
            g.setColor(SPAWN);
            g.fillRect((int) p.getX() - 5, (int) p.getY() - 5, 10, 10);
            label(g, "spawn", (int) p.getX() + 7, (int) p.getY() + 4);
        }
        legend(g, h - 26);
        g.dispose();
        File parent = png.getAbsoluteFile().getParentFile();
        if (parent != null) parent.mkdirs();
        ImageIO.write(img, "png", png);
    }

    private static Color colour(LinkType t) {
        switch (t) {
            case ONE_WAY: return ONE_WAY;
            case REVERSE: return REVERSE;
            case REVERSE_PLUS_ONE_WAY: return REVERSE_ONE_WAY;
            default: return TWO_WAY;
        }
    }

    private static void arrow(Graphics2D g, Point2D p, Point2D q) {
        double mx = (p.getX() + q.getX()) / 2, my = (p.getY() + q.getY()) / 2;
        double a = Math.atan2(q.getY() - p.getY(), q.getX() - p.getX());
        Path2D head = new Path2D.Double();
        head.moveTo(mx + 5 * Math.cos(a), my + 5 * Math.sin(a));
        head.lineTo(mx + 5 * Math.cos(a + 2.5), my + 5 * Math.sin(a + 2.5));
        head.lineTo(mx + 5 * Math.cos(a - 2.5), my + 5 * Math.sin(a - 2.5));
        head.closePath();
        g.fill(head);
    }

    // the first of a few spots around the point where the label overlaps no label placed before it
    private static void placeLabel(Graphics2D g, String s, Point2D p, java.util.List<Rectangle> placed) {
        FontMetrics fm = g.getFontMetrics();
        int w = fm.stringWidth(s) + 2, h = fm.getHeight();
        int px = (int) p.getX(), py = (int) p.getY();
        int[][] spots = {{6, -4}, {6, h + 2}, {-w - 6, -4}, {-w - 6, h + 2}, {6, -h - 6}, {-w - 6, -h - 6}, {6, 2 * h + 4}, {-w - 6, 2 * h + 4}};
        int[] use = spots[0];
        for (int[] sp : spots) {
            Rectangle r = new Rectangle(px + sp[0] - 1, py + sp[1] - fm.getAscent(), w, h);
            boolean free = true;
            for (Rectangle o : placed) if (o.intersects(r)) free = false;
            if (free) {
                use = sp;
                break;
            }
        }
        placed.add(new Rectangle(px + use[0] - 1, py + use[1] - fm.getAscent(), w, h));
        label(g, s, px + use[0], py + use[1]);
    }

    private static void label(Graphics2D g, String s, int x, int y) {
        Color c = g.getColor();
        g.setColor(new Color(255, 255, 255, 200));
        FontMetrics fm = g.getFontMetrics();
        g.fillRect(x - 1, y - fm.getAscent(), fm.stringWidth(s) + 2, fm.getHeight());
        g.setColor(c.darker());
        g.drawString(s, x, y);
    }

    private static void legend(Graphics2D g, int y) {
        int x = 10;
        Object[][] items = {{"one-way", ONE_WAY}, {"two-way", TWO_WAY}, {"reverse", REVERSE}, {"reverse + one-way", REVERSE_ONE_WAY},
                {"destination", MARKER}, {"existing network", EXISTING}, {"area", AREA}, {"spawn", SPAWN}};
        for (Object[] it : items) {
            g.setColor((Color) it[1]);
            g.fillRect(x, y, 14, 10);
            g.setColor(Color.DARK_GRAY);
            g.drawString((String) it[0], x + 18, y + 10);
            x += 30 + g.getFontMetrics().stringWidth((String) it[0]);
        }
    }
}
