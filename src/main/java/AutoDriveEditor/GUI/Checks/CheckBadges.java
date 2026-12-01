package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.GUI.Checks.ChecksRunner.Check;
import com.formdev.flatlaf.extras.FlatSVGIcon;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The check badges (option K4): one glyph per check, white on a disc in the severity colour (dark
 * on the yellow warning disc), drawn from SVG resources whose placeholder colours are mapped here,
 * so they look the same in every theme. On the map the disc sits at the upper right of its node
 * with a white pip counting the findings; the Checks panel shows the same disc at 16 px.
 */
public final class CheckBadges {

    /** Severity colours, shared by the map badges, the hover box and the Checks panel. */
    public static final Color ERROR = new Color(0xd2483e), WARNING = new Color(0xf2c12e), INFO = new Color(0x3d7fc4);
    private static final Color DARK_INK = new Color(0x15, 0x15, 0x15);
    // the colours the SVGs are drawn in, replaced by the severity colour and the ink
    private static final int DISC_PLACEHOLDER = 0xff00ff, INK_PLACEHOLDER = 0xffffff;

    /** Diameter of the disc on the map. */
    public static final int DISC = 18;
    /** Side of a map badge image: the disc in its middle, with room for the count pip at its upper right. */
    public static final int IMAGE = 26;
    private static final int PIP = 11;
    // the disc's gap to the node's edge
    private static final double GAP = 1;

    /** How opaque a badge stays while the checks are being run again. */
    public static final float STALE_ALPHA = 0.4f;

    /** The glyphs: one per check, plus the Connectivity and Speed groups' own. */
    public enum Glyph {
        HEIGHTMAP("heightmap"), SCALE("scale"), HEIGHTS("heights"), ISOLATED("isolated"), DEAD_END("dead_end"), ISLAND("island"),
        UNREACHABLE("unreachable"), LINKS("links"), OVERLAP("overlap"), LONG_LINK("long_link"), SHARP_TURN("sharp_turn"),
        MEDIUM_TURN("medium_turn"), REVERSE("reverse"), OUT_OF_MAP("out_of_map"), CONNECTIVITY("connectivity"), SPEED("speed");

        public final String resource;

        Glyph(String name) { resource = "editor/checks/" + name + ".svg"; }
    }

    /** What a node's badge shows: the glyph of its worst finding, that finding's severity and how many findings it has. */
    public static final class Badge {
        public final Glyph glyph;
        public final CheckStatus severity;
        public final int count;

        public Badge(Glyph glyph, CheckStatus severity, int count) {
            this.glyph = glyph;
            this.severity = severity;
            this.count = count;
        }
    }

    private static final Map<String, BufferedImage> IMAGES = new ConcurrentHashMap<>();

    private CheckBadges() {}

    public static Glyph glyphOf(Check check) {
        switch (check) {
            case HEIGHTMAP: return Glyph.HEIGHTMAP;
            case SCALE: return Glyph.SCALE;
            case HEIGHTS: return Glyph.HEIGHTS;
            case ISOLATED: return Glyph.ISOLATED;
            case DEAD_ENDS: return Glyph.DEAD_END;
            case ISLANDS: return Glyph.ISLAND;
            case UNREACHABLE: return Glyph.UNREACHABLE;
            case LINKS: return Glyph.LINKS;
            case OVERLAPS: return Glyph.OVERLAP;
            case LONG_SEGMENTS: return Glyph.LONG_LINK;
            case SLOW_TURNS: return Glyph.SHARP_TURN;
            case MEDIUM_TURNS: return Glyph.MEDIUM_TURN;
            case REVERSE_LINKS: return Glyph.REVERSE;
            default: return Glyph.OUT_OF_MAP;
        }
    }

    /** The glyph of a panel group: its family's. */
    public static Glyph glyphOf(CheckGroup group) {
        switch (group) {
            case NODE_HEIGHTS: return Glyph.HEIGHTS;
            case CONNECTIVITY: return Glyph.CONNECTIVITY;
            case GEOMETRY: return Glyph.OVERLAP;
            case SPEED: return Glyph.SPEED;
            default: return Glyph.OUT_OF_MAP;
        }
    }

    /** Whether a check's findings show on the map: the heightmap checks are map-wide and show in the panel only. */
    public static boolean onMap(Check check) {
        return check != Check.HEIGHTMAP && check != Check.SCALE;
    }

    public static Color colourOf(CheckStatus severity) {
        return severity == CheckStatus.ERROR ? ERROR : severity == CheckStatus.INFO ? INFO : WARNING;
    }

    /** The glyph colour on a severity disc: white, dark on the light yellow warning disc so it keeps its contrast. */
    public static Color inkOn(CheckStatus severity) {
        return severity == CheckStatus.WARNING ? DARK_INK : Color.WHITE;
    }

    /**
     * The badge a node shows, or null: the worst of the findings the checks put on its badge; the overlap mark left by
     * a scan and the old Y = -1 badge raise it to a warning with their own glyph, and still show it
     * on a node the checks have not seen yet (made since they last ran) or when their badges are hidden.
     */
    public static Badge badgeOf(NodeFindings findings, boolean overlapMarked, boolean heightMinusOne) {
        if (findings == null || findings.worst == null) {
            if (!overlapMarked && !heightMinusOne) return null;
            return new Badge(overlapMarked ? Glyph.OVERLAP : Glyph.HEIGHTS, CheckStatus.WARNING, 1);
        }
        Glyph glyph = glyphOf(findings.worst);
        CheckStatus severity = findings.severity;
        if ((overlapMarked || heightMinusOne) && severity == CheckStatus.INFO) {
            severity = CheckStatus.WARNING;
            glyph = overlapMarked ? Glyph.OVERLAP : Glyph.HEIGHTS;
        }
        return new Badge(glyph, severity, findings.badgeCount());
    }

    /** The badge the map draws on a node: none while the node's hover box shows, since its findings are in the box. */
    public static Badge mapBadge(NodeFindings findings, boolean overlapMarked, boolean heightMinusOne, boolean inHoverBox) {
        return inHoverBox ? null : badgeOf(findings, overlapMarked, heightMinusOne);
    }

    /** Centre of the disc of a node at (x, y) of this radius: at its upper right, just clear of its edge. */
    public static Point2D centre(double x, double y, double nodeRadius) {
        double d = (nodeRadius + DISC / 2.0 + GAP) / Math.sqrt(2);
        return new Point2D.Double(x + d, y - d);
    }

    /** Centre of the count pip in a badge image. */
    public static Point pipCentre() {
        return new Point(IMAGE - PIP / 2 - 1, PIP / 2 + 1);
    }

    /** A glyph on its severity disc at {@code size} px, for the panel. */
    public static FlatSVGIcon icon(Glyph glyph, CheckStatus severity, int size) {
        FlatSVGIcon icon = new FlatSVGIcon(glyph.resource, size, size, CheckBadges.class.getClassLoader());
        int disc = colourOf(severity).getRGB() & 0xffffff, ink = inkOn(severity).getRGB() & 0xffffff;
        icon.setColorFilter(new FlatSVGIcon.ColorFilter(c -> {
            int rgb = c.getRGB() & 0xffffff;
            int to = rgb == DISC_PLACEHOLDER ? disc : rgb == INK_PLACEHOLDER ? ink : -1;
            return to < 0 ? c : new Color((c.getAlpha() << 24) | to, true);
        }));
        return icon;
    }

    /** A glyph on its severity disc drawn at exactly {@code size} px, for a line of text such as the hover box's. */
    public static BufferedImage inlineImage(Glyph glyph, CheckStatus severity, int size) {
        return IMAGES.computeIfAbsent("inline/" + glyph + "/" + severity + "/" + size, k -> {
            BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            FlatSVGIcon icon = icon(glyph, severity, size);
            // the icon may be sized for the UI scale: draw it at exactly size px
            g.scale((double) size / icon.getIconWidth(), (double) size / icon.getIconHeight());
            icon.paintIcon(null, g, 0, 0);
            g.dispose();
            return img;
        });
    }

    /** The map image of a badge, {@link #IMAGE} px square with the disc in its middle; grey and translucent when stale. */
    public static BufferedImage image(Badge badge, boolean stale) {
        int count = Math.min(badge.count, 10);
        return IMAGES.computeIfAbsent(badge.glyph + "/" + badge.severity + "/" + count + "/" + stale, k -> {
            BufferedImage img = render(badge.glyph, badge.severity, count);
            return stale ? stale(img) : img;
        });
    }

    /**
     * Draws a badge now, its disc at the upper right of the node at (x, y) of this radius: for
     * callers that paint straight away rather than through the node renderer's image list.
     */
    public static void draw(Graphics2D g, double x, double y, double nodeRadius, Glyph glyph, CheckStatus severity, int count, boolean stale) {
        BufferedImage img = image(new Badge(glyph, severity, count), stale);
        Point2D c = centre(x, y, nodeRadius);
        g.drawImage(img, (int) Math.round(c.getX()) - IMAGE / 2, (int) Math.round(c.getY()) - IMAGE / 2, null);
    }

    private static BufferedImage render(Glyph glyph, CheckStatus severity, int count) {
        BufferedImage img = new BufferedImage(IMAGE, IMAGE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        FlatSVGIcon icon = icon(glyph, severity, DISC);
        Graphics2D d = (Graphics2D) g.create();
        int off = (IMAGE - DISC) / 2;
        d.translate(off, off);
        // the icon may be sized for the UI scale: draw it at exactly DISC px
        d.scale((double) DISC / icon.getIconWidth(), (double) DISC / icon.getIconHeight());
        icon.paintIcon(null, d, 0, 0);
        d.dispose();
        if (count > 1) {
            Point p = pipCentre();
            g.setColor(new Color(0x10, 0x10, 0x10, 170));
            g.fill(new Ellipse2D.Double(p.x - PIP / 2.0 - 0.8, p.y - PIP / 2.0 - 0.8, PIP + 1.6, PIP + 1.6));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(p.x - PIP / 2.0, p.y - PIP / 2.0, PIP, PIP));
            String text = count > 9 ? "+" : String.valueOf(count);
            g.setColor(DARK_INK);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 9));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, (float) (p.x - fm.stringWidth(text) / 2.0), (float) (p.y + (fm.getAscent() - fm.getDescent()) / 2.0));
        }
        g.dispose();
        return img;
    }

    /** The badge while its checks are out of date: grey and translucent. */
    public static BufferedImage stale(BufferedImage badge) {
        BufferedImage out = new BufferedImage(badge.getWidth(), badge.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < badge.getHeight(); y++) {
            for (int x = 0; x < badge.getWidth(); x++) {
                int argb = badge.getRGB(x, y);
                int a = Math.round((argb >>> 24) * STALE_ALPHA);
                int grey = (int) Math.round(0.3 * ((argb >> 16) & 0xff) + 0.59 * ((argb >> 8) & 0xff) + 0.11 * (argb & 0xff));
                out.setRGB(x, y, a == 0 ? 0 : (a << 24) | (grey << 16) | (grey << 8) | grey);
            }
        }
        return out;
    }
}
