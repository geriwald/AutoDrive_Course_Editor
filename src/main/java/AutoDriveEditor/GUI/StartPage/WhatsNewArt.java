package AutoDriveEditor.GUI.StartPage;

import AutoDriveEditor.Classes.Curves.CurveHandleDisplay;
import AutoDriveEditor.GUI.Checks.CheckBadges;
import AutoDriveEditor.GUI.Checks.CheckStatus;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.LegendColours;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.ToolPanel.CardGlyphs;
import AutoDriveEditor.GUI.ToolPanel.OptionCard;
import AutoDriveEditor.RoadNetwork.LinkType;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.EditorXML.colourNodeControl;

/**
 * The illustrations of the What's new cards, drawn with the editor's own glyphs and colours: the
 * option cards and command icons of the Tool panel, a pending curve with its handles and cones,
 * the link colours and the check badges. The map scenes sit on a plain map tile, never on a map image.
 * Each is drawn in a {@link #WIDTH} x {@link #HEIGHT} box, scaled to fit its area and centred.
 */
final class WhatsNewArt {

    static final int WIDTH = 220, HEIGHT = 104;
    static final int CONTROLS = 0, PATHS = 1, AUTODRIVE = 2, CHECKS = 3, TOOLS = 4;

    // the Help legend's map tile, a little darker so the white handle lines read on it
    private static final Color TILE = AutoDriveEditor.GUI.ArtColours.TILE;
    private static final Color TILE_GRID = new Color(255, 255, 255, 16);
    private static final Color ROAD = new Color(190, 190, 190);
    private static final double NODE_R = 4;

    private WhatsNewArt() {}

    /** Paints illustration {@code index} into a w x h area at the origin of g. */
    static void paint(Graphics2D g, int index, int w, int h) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        if (index == CONTROLS) {
            g2.setColor(colour("Panel.background", new Color(0xF2F2F2)));
        } else {
            g2.setColor(TILE);
        }
        g2.fillRect(0, 0, w, h);
        if (index != CONTROLS) {
            g2.setColor(TILE_GRID);
            for (int x = 11; x < w; x += 22) g2.drawLine(x, 0, x, h);
            for (int y = 11; y < h; y += 22) g2.drawLine(0, y, w, y);
        }
        double s = Math.min((double) w / WIDTH, (double) h / HEIGHT);
        g2.translate((w - WIDTH * s) / 2, (h - HEIGHT * s) / 2);
        g2.scale(s, s);
        switch (index) {
            case CONTROLS: controls(g2); break;
            case PATHS: paths(g2); break;
            case TOOLS: break; // kept in reserve: the plain tile for now
            case AUTODRIVE: autodrive(g2); break;
            default: checks(g2);
        }
        g2.dispose();
    }

    //
    // 1. Simple controls: three option cards of the Link tool, then two of its commands
    //

    private static void controls(Graphics2D g) {
        Font small = baseFont().deriveFont(10.5f);
        String[] labels = {getLocaleString("toolpanel_shape_straight"), getLocaleString("toolpanel_shape_curve"), getLocaleString("toolpanel_link_type_two_way")};
        OptionCard.Glyph[] glyphs = {CardGlyphs.STRAIGHT, CardGlyphs.CURVE, CardGlyphs.link(LinkType.TWO_WAY)};
        Color fg = colour("Label.foreground", Color.BLACK);
        Color accent = colour("Component.accentColor", new Color(38, 117, 191));
        Color bg = colour("Button.background", Color.WHITE);
        Color border = colour("Component.borderColor", Color.GRAY);
        int cw = 60, ch = 44, gap = 8, x0 = (WIDTH - 3 * cw - 2 * gap) / 2, y0 = 8;
        for (int i = 0; i < 3; i++) {
            boolean selected = i == 1;
            int x = x0 + i * (cw + gap);
            RoundRectangle2D card = new RoundRectangle2D.Float(x + 0.5f, y0 + 0.5f, cw - 1, ch - 1, 8, 8);
            g.setColor(selected ? accent : bg);
            g.fill(card);
            g.setColor(selected ? accent : border);
            g.setStroke(new BasicStroke(1f));
            g.draw(card);
            Graphics2D ig = (Graphics2D) g.create();
            ig.translate(x + (cw - OptionCard.Glyph.WIDTH) / 2.0, y0 + 5);
            ig.clip(new Rectangle(0, 0, OptionCard.Glyph.WIDTH, OptionCard.Glyph.HEIGHT));
            Color ink = selected ? Color.WHITE : fg;
            glyphs[i].paint(ig, ink, selected);
            ig.dispose();
            g.setFont(selected ? small.deriveFont(Font.BOLD) : small);
            g.setColor(selected ? Color.WHITE : fg);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(labels[i], x + (cw - fm.stringWidth(labels[i])) / 2f, y0 + ch - 7);
        }
        // the commands: right click or Esc cancels, double-click selects a path
        int y = 62;
        g.setFont(small);
        Icon right = LegendSymbols.mouse(GestureRow.Mouse.RIGHT_CLICK);
        Icon twice = LegendSymbols.mouse(GestureRow.Mouse.LEFT_DOUBLE_CLICK);
        int x = x0;
        right.paintIcon(null, g, x, y + 4);
        x += right.getIconWidth() + 3;
        x += keyCap(g, "Esc", x, y + 9, fg, border) + 5;
        g.setColor(fg);
        g.drawString(getLocaleString("toolpanel_name_PendingCancel"), x, y + 20);
        x = x0 + cw + gap + 22;
        twice.paintIcon(null, g, x, y + 4);
        x += twice.getIconWidth() + 4;
        g.setColor(fg);
        g.drawString(getLocaleString("whatsnew_art_select_path"), x, y + 20);
        // a hairline above the commands, as in the Tool panel
        g.setColor(new Color(border.getRed(), border.getGreen(), border.getBlue(), 120));
        g.drawLine(x0, y, x0 + 3 * cw + 2 * gap, y);
    }

    private static int keyCap(Graphics2D g, String text, int x, int y, Color fg, Color border) {
        Font f = baseFont().deriveFont(Font.BOLD, 9.5f);
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics();
        int w = fm.stringWidth(text) + 9, h = 15;
        RoundRectangle2D cap = new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, w, h, 5, 5);
        g.setColor(colour("Button.background", Color.WHITE));
        g.fill(cap);
        g.setColor(border);
        g.draw(cap);
        g.setColor(fg);
        g.drawString(text, x + 5, y + 12);
        g.setFont(baseFont().deriveFont(10.5f));
        return w + 1;
    }

    //
    // 2. Smart paths: a pending curve tangent to the two roads it joins, its handles on the road lines
    //

    private static void paths(Graphics2D g) {
        LegendColours c = LegendColours.fromEditorSettings();
        Point2D a = new Point2D.Double(34, 22), b = new Point2D.Double(180, 92);
        double[] da = unit(1, 0), db = unit(0, 1);
        // the two roads the curve joins
        road(g, new Point2D.Double(-4, 22), a);
        road(g, b, new Point2D.Double(180, 112));
        // long handles: the curve runs straight off each road, then turns
        Point2D h1 = along(a, da, 96), h2 = along(b, db, -50);
        // the turn-limit cones and road lines, dim as when Ctrl is not held
        cone(g, a, da, 120, 13);
        cone(g, b, new double[]{-db[0], -db[1]}, 80, 13);
        CurveHandleDisplay.drawConstraintLine(g, a, along(a, da, 120), 0.55f);
        CurveHandleDisplay.drawConstraintLine(g, b, along(b, db, -80), 0.55f);
        // the pending curve, its nodes placed as for a target speed: close in the bend, far apart where it runs straight
        CubicCurve2D curve = new CubicCurve2D.Double(a.getX(), a.getY(), h1.getX(), h1.getY(), h2.getX(), h2.getY(), b.getX(), b.getY());
        List<Point2D> nodes = forTurnLimit(curve, 10, 26);
        Graphics2D p = (Graphics2D) g.create();
        p.setComposite(AlphaComposite.SrcOver.derive(0.85f));
        p.setColor(c.connectRegular);
        p.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        p.draw(curve);
        p.setColor(lighten(c.nodeRegular, 50));
        for (int i = 1; i < nodes.size() - 1; i++) disc(p, nodes.get(i), 2.8);
        p.dispose();
        CurveHandleDisplay.drawHandleLine(g, Arrays.asList(a, h1, h2, b));
        handle(g, h1);
        handle(g, h2);
        node(g, a, c.nodeRegular);
        node(g, b, c.nodeRegular);
    }

    //
    // 3. Built for AutoDrive: link types in their map colours, a right-of-way junction, turn badges
    //

    private static void autodrive(Graphics2D g) {
        LegendColours c = LegendColours.fromEditorSettings();
        Color junction = c.nodeJunction != null ? c.nodeJunction : new Color(0, 166, 179);
        // the main road, one-way to the right
        Point2D[] main = {pt(-6, 80), pt(36, 80), pt(82, 80), pt(128, 80), pt(174, 80), pt(226, 80)};
        // a side road joining it at the junction, with a sharp bend on the way
        Point2D[] side = {pt(30, -6), pt(34, 22), pt(56, 48), pt(82, 80)};
        // a reverse + one-way link off the main road
        Point2D r0 = main[4], r1 = pt(204, 30);
        for (int i = 0; i < main.length - 1; i++) link(g, main[i], main[i + 1], c.connectRegular, 1);
        for (int i = 0; i < side.length - 1; i++) link(g, side[i], side[i + 1], c.connectRegular, 1);
        reverseOneWay(g, r0, r1, c);
        link(g, r1, pt(150, 14), c.connectDual, 0);
        for (int i = 1; i < main.length - 1; i++) node(g, main[i], i == 2 ? junction : c.nodeRegular);
        for (int i = 1; i < side.length - 1; i++) node(g, side[i], c.nodeRegular);
        node(g, r1, c.nodeRegular);
        node(g, pt(150, 14), c.nodeRegular);
        badge(g, side[2], CheckBadges.Glyph.MEDIUM_TURN, CheckStatus.WARNING);
        badge(g, r1, CheckBadges.Glyph.SHARP_TURN, CheckStatus.ERROR);
    }

    //
    // 4. Checks and fixes: badges on the problems, and the fix button of the Checks panel
    //

    private static void checks(Graphics2D g) {
        LegendColours c = LegendColours.fromEditorSettings();
        Point2D[] path = {pt(-6, 70), pt(26, 62), pt(58, 54), pt(150, 34)};
        for (int i = 0; i < path.length - 1; i++) link(g, path[i], path[i + 1], c.connectRegular, 1);
        Point2D dead = pt(72, 92);
        link(g, path[2], dead, c.connectRegular, 1);
        for (int i = 1; i < path.length; i++) node(g, path[i], c.nodeRegular);
        node(g, dead, c.nodeRegular);
        badge(g, path[2], CheckBadges.Glyph.HEIGHTS, CheckStatus.WARNING);
        badge(g, dead, CheckBadges.Glyph.DEAD_END, CheckStatus.ERROR);
        badge(g, path[1], CheckBadges.Glyph.LONG_LINK, CheckStatus.INFO);
        // the one-click fix, as in the Checks panel, under the pointer
        Font f = baseFont().deriveFont(Font.BOLD, 10.5f);
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics();
        String text = getLocaleString("toolbar_label_FixHeightButton");
        int bw = fm.stringWidth(text) + 18, bh = 20, bx = WIDTH - bw - 12, by = 68;
        RoundRectangle2D button = new RoundRectangle2D.Float(bx, by, bw, bh, 8, 8);
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new RoundRectangle2D.Float(bx + 1, by + 2, bw, bh, 8, 8));
        g.setColor(colour("Component.accentColor", new Color(38, 117, 191)));
        g.fill(button);
        g.setColor(Color.WHITE);
        g.drawString(text, bx + 9, by + 14);
        pointer(g, bx + bw - 14, by + 12);
    }

    //
    // Drawing helpers
    //

    private static void road(Graphics2D g, Point2D from, Point2D to) {
        g.setColor(ROAD);
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(from, to));
    }

    private static void cone(Graphics2D g, Point2D apex, double[] dir, double length, double halfDegrees) {
        double t = Math.toRadians(halfDegrees);
        Point2D left = along(apex, rotate(dir, -t), length / Math.cos(t));
        Point2D right = along(apex, rotate(dir, t), length / Math.cos(t));
        CurveHandleDisplay.drawCone(g, apex, left, right, 0.22f);
    }

    private static void handle(Graphics2D g, Point2D p) {
        double s = 8;
        Rectangle2D box = new Rectangle2D.Double(p.getX() - s / 2, p.getY() - s / 2, s, s);
        g.setColor(CurveHandleDisplay.HANDLE_OUTLINE);
        g.setStroke(new BasicStroke(2.4f));
        g.draw(box);
        g.setColor(colourNodeControl != null ? colourNodeControl : Color.WHITE);
        g.fill(box);
    }

    private static void node(Graphics2D g, Point2D p, Color fill) {
        g.setColor(new Color(0, 0, 0, 110));
        disc(g, p, NODE_R + 0.8);
        g.setColor(fill);
        disc(g, p, NODE_R);
    }

    private static void disc(Graphics2D g, Point2D p, double r) {
        g.fill(new Ellipse2D.Double(p.getX() - r, p.getY() - r, 2 * r, 2 * r));
    }

    /** A link as the map draws it: a line, with an arrow in its middle for one-way (dir 1) and none for two-way (0). */
    private static void link(Graphics2D g, Point2D a, Point2D b, Color colour, int dir) {
        g.setColor(colour);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(a, b));
        if (dir != 0) arrow(g, a, b, 0.5, colour, 1);
    }

    /** Reverse + one-way: one line in its own colour, the one-way and the reverse arrows base to base on it. */
    private static void reverseOneWay(Graphics2D g, Point2D a, Point2D b, LegendColours c) {
        g.setColor(c.connectReverseOneWay);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(a, b));
        arrow(g, a, b, 0.66, c.connectRegular, 1);
        arrow(g, a, b, 0.34, c.connectReverse, -1);
    }

    private static void arrow(Graphics2D g, Point2D a, Point2D b, double at, Color colour, int dir) {
        double[] d = unit(b.getX() - a.getX(), b.getY() - a.getY());
        if (dir < 0) d = new double[]{-d[0], -d[1]};
        Point2D tip = new Point2D.Double(a.getX() + (b.getX() - a.getX()) * at + d[0] * 3.5, a.getY() + (b.getY() - a.getY()) * at + d[1] * 3.5);
        double depth = 7, half = 4;
        Path2D t = new Path2D.Double();
        t.moveTo(tip.getX(), tip.getY());
        t.lineTo(tip.getX() - d[0] * depth - d[1] * half, tip.getY() - d[1] * depth + d[0] * half);
        t.lineTo(tip.getX() - d[0] * depth + d[1] * half, tip.getY() - d[1] * depth - d[0] * half);
        t.closePath();
        g.setColor(colour);
        g.fill(t);
    }

    private static void badge(Graphics2D g, Point2D node, CheckBadges.Glyph glyph, CheckStatus severity) {
        int size = CheckBadges.DISC;
        Point2D c = CheckBadges.centre(node.getX(), node.getY(), NODE_R);
        g.drawImage(CheckBadges.inlineImage(glyph, severity, size * 2), (int) Math.round(c.getX() - size / 2.0), (int) Math.round(c.getY() - size / 2.0), size, size, null);
    }

    /** The arrow pointer, white with a dark edge. */
    private static void pointer(Graphics2D g, double x, double y) {
        Path2D p = new Path2D.Double();
        p.moveTo(x, y);
        p.lineTo(x, y + 15);
        p.lineTo(x + 4, y + 11.5);
        p.lineTo(x + 7, y + 17.5);
        p.lineTo(x + 9.5, y + 16.3);
        p.lineTo(x + 6.6, y + 10.5);
        p.lineTo(x + 11, y + 10.5);
        p.closePath();
        g.setColor(Color.WHITE);
        g.fill(p);
        g.setColor(new Color(0x20, 0x20, 0x20));
        g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(p);
    }

    /**
     * Nodes along the curve as the Link tool places them for a target speed: a new node once the
     * direction has turned by turnDegrees since the last one, or once maxSpacing is reached.
     */
    private static List<Point2D> forTurnLimit(CubicCurve2D c, double turnDegrees, double maxSpacing) {
        int n = 600;
        List<Point2D> out = new ArrayList<>();
        Point2D last = cubic(c, 0), prev = last;
        out.add(last);
        double lastHeading = Double.NaN, run = 0;
        for (int i = 1; i <= n; i++) {
            Point2D p = cubic(c, (double) i / n);
            double heading = Math.atan2(p.getY() - prev.getY(), p.getX() - prev.getX());
            if (Double.isNaN(lastHeading)) lastHeading = heading;
            run += p.distance(prev);
            double turn = Math.toDegrees(Math.abs(Math.atan2(Math.sin(heading - lastHeading), Math.cos(heading - lastHeading))));
            if (i == n || turn >= turnDegrees || run >= maxSpacing) {
                // keep the last gap from being a sliver: drop the node just before the end
                if (i == n && run < maxSpacing / 3 && out.size() > 1) out.remove(out.size() - 1);
                out.add(p);
                lastHeading = heading;
                run = 0;
            }
            prev = p;
        }
        return out;
    }

    private static Point2D cubic(CubicCurve2D c, double t) {
        double u = 1 - t;
        double x = u * u * u * c.getX1() + 3 * u * u * t * c.getCtrlX1() + 3 * u * t * t * c.getCtrlX2() + t * t * t * c.getX2();
        double y = u * u * u * c.getY1() + 3 * u * u * t * c.getCtrlY1() + 3 * u * t * t * c.getCtrlY2() + t * t * t * c.getY2();
        return new Point2D.Double(x, y);
    }

    private static Point2D pt(double x, double y) { return new Point2D.Double(x, y); }

    private static double[] unit(double x, double y) {
        double l = Math.hypot(x, y);
        return new double[]{x / l, y / l};
    }

    private static double[] rotate(double[] d, double a) {
        return new double[]{d[0] * Math.cos(a) - d[1] * Math.sin(a), d[0] * Math.sin(a) + d[1] * Math.cos(a)};
    }

    private static Point2D along(Point2D p, double[] d, double length) {
        return new Point2D.Double(p.getX() + d[0] * length, p.getY() + d[1] * length);
    }

    private static Color lighten(Color c, int amount) {
        return new Color(Math.min(255, c.getRed() + amount), Math.min(255, c.getGreen() + amount), Math.min(255, c.getBlue() + amount));
    }

    private static Font baseFont() {
        Font f = UIManager.getFont("Label.font");
        return f != null ? f : new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    }

    private static Color colour(String key, Color fallback) {
        Color c = UIManager.getColor(key);
        return c != null ? c : fallback;
    }
}
