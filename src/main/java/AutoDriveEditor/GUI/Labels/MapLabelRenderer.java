package AutoDriveEditor.GUI.Labels;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.IntFunction;

import static AutoDriveEditor.GUI.Labels.MapLabelLayout.*;
import static AutoDriveEditor.Managers.IconManager.PARKING_ICON;
import static AutoDriveEditor.Managers.IconManager.getSVGBufferImage;

/**
 * Draws the map labels as light rounded chips in the UI font: marker names,
 * debug node IDs and heights, and the node hover box.
 */
public final class MapLabelRenderer {

    private static final Color CHIP_BG = new Color(255, 255, 255, 240);
    private static final Color CHIP_BORDER = new Color(0, 0, 0, 70);
    private static final Color CHIP_SHADOW = new Color(0, 0, 0, 55);
    private static final Color TEXT = new Color(30, 30, 30);
    private static final Color MUTED = new Color(110, 110, 110);
    private static final Color SEPARATOR = new Color(0, 0, 0, 40);
    private static final float ARC = 6;
    private static final int ACCENT_WIDTH = 3;

    private MapLabelRenderer() {}

    /** A run of text inside a chip or a hover row. */
    public static final class Segment {
        final String text;
        final boolean bold;
        final Color colour;

        public Segment(String text, boolean bold, Color colour) {
            this.text = text;
            this.bold = bold;
            this.colour = colour;
        }

        public static Segment strong(String text) { return new Segment(text, true, TEXT); }
        public static Segment muted(String text) { return new Segment(text, false, MUTED); }
        public static Segment plain(String text) { return new Segment(text, false, TEXT); }
    }

    /**
     * A hover box line. A header starts a section, with a rule above it; accent is the colour of its
     * section, or null when it carries no meaning.
     */
    public static final class HoverRow {
        final Segment[] segments;
        final boolean header;
        final Color accent;
        // the image the row starts with, asked for at the text height; null for none
        final IntFunction<? extends Image> icon;

        public HoverRow(boolean header, Color accent, Segment... segments) {
            this(header, accent, (IntFunction<Image>) null, segments);
        }

        /** @param parking true to start the row with the parking badge */
        public HoverRow(boolean header, Color accent, boolean parking, Segment... segments) {
            this(header, accent, parking ? MapLabelRenderer::parkingImage : null, segments);
        }

        /** @param icon the image the row starts with, given its side in px (the text height) */
        public HoverRow(boolean header, Color accent, IntFunction<? extends Image> icon, Segment... segments) {
            this.header = header;
            this.accent = accent;
            this.icon = icon;
            this.segments = segments;
        }

        public boolean header() { return header; }

        public Color accent() { return accent; }

        /** The row's text, all segments joined. */
        public String text() {
            StringBuilder sb = new StringBuilder();
            for (Segment s : segments) sb.append(s.text);
            return sb.toString();
        }

        /** The image the row starts with at this side, or null when it has none. */
        public Image icon(int size) { return icon == null ? null : icon.apply(size); }
    }

    public static Font labelFont() {
        Font f = UIManager.getFont("defaultFont");
        if (f == null) f = UIManager.getFont("Label.font");
        if (f == null) f = new Font(Font.DIALOG, Font.PLAIN, 12);
        return f;
    }

    /** A copy of g with text antialiasing on, so only the labels pay for it. */
    public static Graphics2D labelGraphics(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setComposite(AlphaComposite.SrcOver);
        g2.setFont(labelFont());
        return g2;
    }

    private static Font fontFor(Graphics2D g, Segment s) {
        return s.bold ? g.getFont().deriveFont(Font.BOLD) : g.getFont().deriveFont(Font.PLAIN);
    }

    private static double segmentsWidth(Graphics2D g, Segment[] segments) {
        double w = 0;
        for (Segment s : segments) {
            w += g.getFontMetrics(fontFor(g, s)).getStringBounds(s.text, g).getWidth();
        }
        return w;
    }

    private static void drawSegments(Graphics2D g, Segment[] segments, float x, float baseline) {
        for (Segment s : segments) {
            Font f = fontFor(g, s);
            g.setFont(f);
            g.setColor(s.colour);
            g.drawString(s.text, x, baseline);
            x += (float) g.getFontMetrics(f).getStringBounds(s.text, g).getWidth();
        }
    }

    /** Chip size for these segments in g's font. */
    public static Dimension chipSize(Graphics2D g, Segment... segments) {
        FontMetrics fm = g.getFontMetrics();
        return new Dimension((int) Math.ceil(chipWidth(segmentsWidth(g, segments))),
                (int) Math.ceil(chipHeight(fm.getAscent(), fm.getDescent())));
    }

    private static void drawCard(Graphics2D g, Rectangle2D r) {
        g.setColor(CHIP_SHADOW);
        g.fill(new RoundRectangle2D.Double(r.getX() + 1, r.getY() + 2, r.getWidth(), r.getHeight(), ARC, ARC));
        RoundRectangle2D card = new RoundRectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight(), ARC, ARC);
        g.setColor(CHIP_BG);
        g.fill(card);
        g.setColor(CHIP_BORDER);
        g.setStroke(new BasicStroke(1f));
        g.draw(card);
    }

    public static void drawChip(Graphics2D g, Rectangle2D bounds, Segment... segments) {
        Font base = g.getFont();
        FontMetrics fm = g.getFontMetrics();
        drawCard(g, bounds);
        drawSegments(g, segments, (float) (bounds.getX() + CHIP_PAD_X), (float) (bounds.getY() + CHIP_PAD_Y + fm.getAscent()));
        g.setFont(base);
    }

    /**
     * Marker name chip beside its pin, flipped left if the right side is taken in this frame.
     * A parking destination shows its P badge at the start of the chip.
     *
     * @return the chip bounds, so a click on the label can be matched to its marker
     */
    public static Rectangle2D drawMarkerLabel(Graphics2D g, double pinX, double pinY, List<Rectangle2D> placed, boolean parking, Segment... segments) {
        FontMetrics fm = g.getFontMetrics();
        int iconSize = parking ? fm.getAscent() + fm.getDescent() - 2 : 0;
        int w = (int) Math.ceil(chipWidth(segmentsWidth(g, segments), iconSize));
        int h = (int) Math.ceil(chipHeight(fm.getAscent(), fm.getDescent()));
        Rectangle2D bounds = placeMarkerLabel(pinX, pinY, w, h, placed);
        Font base = g.getFont();
        drawCard(g, bounds);
        double textX = bounds.getX() + CHIP_PAD_X;
        if (parking) {
            Rectangle2D icon = chipIconBounds(bounds, iconSize);
            g.drawImage(parkingImage(iconSize), (int) Math.round(icon.getX()), (int) Math.round(icon.getY()), null);
            textX += iconSize + ICON_GAP;
        }
        drawSegments(g, segments, (float) textX, (float) (bounds.getY() + CHIP_PAD_Y + fm.getAscent()));
        g.setFont(base);
        return bounds;
    }

    private static BufferedImage parkingBadge;

    private static BufferedImage parkingImage(int size) {
        if (parkingBadge == null || parkingBadge.getHeight() != size) {
            parkingBadge = getSVGBufferImage(PARKING_ICON, size, size);
        }
        return parkingBadge;
    }

    /** Chip centred on a point, used by the debug node ID and height text. */
    public static void drawCentredLabel(Graphics2D g, double cx, double cy, Segment... segments) {
        Dimension d = chipSize(g, segments);
        drawChip(g, centredLabelBounds(cx, cy, d.width, d.height), segments);
    }

    /** Converts a hover line into muted header plus bold value when it has that shape. */
    public static Segment[] hoverSegments(String text, boolean header) {
        String[] parts = splitLabelValue(text.trim());
        if (parts.length == 2) return new Segment[]{Segment.muted(parts[0] + " "), Segment.strong(parts[1])};
        return new Segment[]{header ? Segment.strong(parts[0]) : Segment.plain(parts[0])};
    }

    /**
     * @param avoid labels drawn in this frame; the box is placed so it does not cover them
     */
    public static void drawHoverBox(Graphics2D g, List<HoverRow> rows, double nodeX, double nodeY, double nodeHalf, int panelW, int panelH, List<Rectangle2D> avoid) {
        drawHoverBox(g, rows, null, nodeX, nodeY, nodeHalf, panelW, panelH, avoid);
    }

    /**
     * A drawing at the foot of a hover box, below a rule: the Detailed tooltips' schema. It spans
     * the box's inner width, at least its minimum, and its height follows from that width.
     */
    public static final class HoverFigure {
        final int minWidth;
        final java.util.function.IntUnaryOperator heightFor;
        final Painter painter;

        /** Draws in a width x height frame at (0, 0). */
        public interface Painter {
            void paint(Graphics2D g, int width, int height);
        }

        public HoverFigure(int minWidth, java.util.function.IntUnaryOperator heightFor, Painter painter) {
            this.minWidth = minWidth;
            this.heightFor = heightFor;
            this.painter = painter;
        }
    }

    // the room above and below a figure
    private static final int FIGURE_GAP = 4;

    /**
     * @param figure drawn under the rows, or null
     * @param avoid labels drawn in this frame; the box is placed so it does not cover them
     */
    public static void drawHoverBox(Graphics2D g, List<HoverRow> rows, HoverFigure figure, double nodeX, double nodeY, double nodeHalf, int panelW, int panelH, List<Rectangle2D> avoid) {
        if (rows.isEmpty()) return;
        FontMetrics fm = g.getFontMetrics();
        int lineH = fm.getHeight();
        int iconSize = fm.getAscent() + fm.getDescent() - 2;
        boolean anyAccent = false;
        double maxW = 0;
        // an icon is as high as the text; a type icon is wider than it is high
        Image[] icons = new Image[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            HoverRow row = rows.get(i);
            icons[i] = row.icon(iconSize);
            maxW = Math.max(maxW, segmentsWidth(g, row.segments) + (icons[i] != null ? icons[i].getWidth(null) + ICON_GAP : 0));
            anyAccent |= row.accent != null;
        }
        double indent = anyAccent ? ACCENT_WIDTH + 5 : 0;
        double w = Math.ceil(chipWidth(Math.max(maxW + indent, figure != null ? figure.minWidth : 0)));
        // the figure fills the card between its paddings, like the text
        int figureW = (int) Math.round(w - 2 * CHIP_PAD_X), figureH = figure != null ? figure.heightFor.applyAsInt(figureW) : 0;
        double h = lineH * rows.size() + 2 * CHIP_PAD_Y + (figure != null ? figureH + 2 * FIGURE_GAP : 0);
        Rectangle2D box = hoverBoxBounds(nodeX, nodeY, nodeHalf, w, h, panelW, panelH, avoid);
        drawCard(g, box);

        Font base = g.getFont();
        double y = box.getY() + CHIP_PAD_Y;
        double textX = box.getX() + CHIP_PAD_X + indent;
        for (int i = 0; i < rows.size(); i++) {
            HoverRow row = rows.get(i);
            if (row.header && i > 0) {
                g.setColor(SEPARATOR);
                g.drawLine((int) box.getX() + 1, (int) y, (int) box.getMaxX() - 1, (int) y);
            }
            if (row.accent != null) {
                g.setColor(row.accent);
                g.fillRect((int) (box.getX() + CHIP_PAD_X - 2), (int) y + 2, ACCENT_WIDTH, lineH - 4);
            }
            double rowX = textX;
            if (icons[i] != null) {
                g.drawImage(icons[i], (int) Math.round(rowX), (int) Math.round(y + (lineH - icons[i].getHeight(null)) / 2.0), null);
                rowX += icons[i].getWidth(null) + ICON_GAP;
            }
            drawSegments(g, row.segments, (float) rowX, (float) (y + fm.getAscent()));
            g.setFont(base);
            y += lineH;
        }
        if (figure != null) {
            g.setColor(SEPARATOR);
            g.drawLine((int) box.getX() + 1, (int) y, (int) box.getMaxX() - 1, (int) y);
            Graphics2D f = (Graphics2D) g.create();
            f.translate((int) Math.round(box.getX() + CHIP_PAD_X), (int) Math.round(y + FIGURE_GAP));
            figure.painter.paint(f, figureW, figureH);
            f.dispose();
        }
    }
}
