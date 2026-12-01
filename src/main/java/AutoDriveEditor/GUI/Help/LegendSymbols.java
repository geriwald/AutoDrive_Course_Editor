package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Classes.Util_Classes.ColourUtils;
import AutoDriveEditor.GUI.Help.LegendModel.ConnectionEntry;
import AutoDriveEditor.GUI.Help.LegendModel.NodeEntry;
import AutoDriveEditor.GUI.Help.LegendModel.NodeKind;
import AutoDriveEditor.GUI.RenderThreads.ConnectionDrawThread;
import com.formdev.flatlaf.extras.FlatSVGIcon;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.XMLConfig.EditorXML.bFilledArrows;

/**
 * Java2D symbols of the Controls &amp; Legend panel. Nodes and arrows go through the same SVG
 * icons, colour filters and arrow code as the map, on a small map-coloured tile.
 */
public final class LegendSymbols {

    // the map tile behind the symbols, the same green as the Colours settings preview
    static final Color TILE = new Color(90, 115, 75);
    // node diameter on the tile; the map arrow length scales from it as on screen (nodeSize * zoom = 2 * diameter)
    static final int NODE = 11;
    static final int TILE_H = 22;

    // the colour of a pressed right button, so it never reads as a left click
    static final Color RIGHT_BUTTON = new Color(232, 131, 58);

    private LegendSymbols() {}

    private static Graphics2D prepare(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    private static void tile(Graphics2D g, int x, int y, int w, int h) {
        g.setColor(TILE);
        g.fill(new RoundRectangle2D.Float(x, y, w, h, 6, 6));
    }

    /** The node image of the map: MapPanel.updateCachedNodeImages() with the legend size. */
    static BufferedImage nodeImage(Color fill, int size) {
        FlatSVGIcon icon = getSVGIcon(NODE_ICON, 20, 20);
        if (icon == null) return fallbackDisc(fill, size);
        addColourFilter(icon, new Color(128, 128, 128), fill);
        return getSVGBufferImage(icon, size, size, null);
    }

    static BufferedImage ringImage(Color ring, int size) {
        FlatSVGIcon icon = getSVGIcon(NODE_SELECTION_ICON, 15, 15);
        if (icon == null) return null;
        addColourFilter(icon, new Color(175, 175, 175), ring);
        return getSVGBufferImage(icon, size, size, null);
    }

    static BufferedImage controlNodeImage(Color fill, int size) {
        FlatSVGIcon icon = getSVGIcon(CONTROL_NODE_ICON, 20, 20);
        if (icon == null) return fallbackDisc(fill, size);
        Map<Color, Color> filters = new HashMap<>();
        filters.put(new Color(128, 128, 128), fill);
        filters.put(new Color(64, 64, 64), ColourUtils.darken(fill, 50));
        icon.setColorFilter(new FlatSVGIcon.ColorFilter().addAll(filters));
        return getSVGBufferImage(icon, size, size, null);
    }

    private static BufferedImage fallbackDisc(Color fill, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = prepare(img.getGraphics());
        g.setColor(fill);
        g.fillOval(0, 0, size, size);
        g.dispose();
        return img;
    }

    private static void drawNode(Graphics2D g, Color fill, int cx, int cy) {
        g.drawImage(nodeImage(fill, NODE), cx - NODE / 2, cy - NODE / 2, null);
    }

    /** A node on its map tile. */
    public static Icon node(NodeEntry entry) {
        return new Icon() {
            @Override public int getIconWidth() { return 34; }
            @Override public int getIconHeight() { return TILE_H; }

            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = prepare(g);
                tile(g2, x, y, getIconWidth(), TILE_H);
                int cx = x + 13, cy = y + TILE_H / 2;
                if (entry.kind == NodeKind.CONTROL) {
                    BufferedImage img = controlNodeImage(entry.fill, NODE + 2);
                    g2.drawImage(img, cx - img.getWidth() / 2, cy - img.getHeight() / 2, null);
                } else {
                    drawNode(g2, entry.fill, cx, cy);
                }
                if (entry.ring != null) {
                    BufferedImage ring = ringImage(entry.ring, NODE);
                    if (ring != null) g2.drawImage(ring, cx - NODE / 2, cy - NODE / 2, null);
                }
                if (entry.kind == NodeKind.HOVERED) pointer(g2, cx + 4, cy + 1);
                if (entry.kind == NodeKind.DESTINATION) {
                    BufferedImage marker = getSVGBufferImage(MARKER_ICON, 13, 13);
                    if (marker != null) g2.drawImage(marker, cx + 5, y + 1, null);
                }
                if (entry.kind == NodeKind.PARKING) {
                    BufferedImage parking = getSVGBufferImage(PARKING_ICON, 13, 13);
                    if (parking != null) g2.drawImage(parking, cx + 5, y + 1, null);
                }
                g2.dispose();
            }
        };
    }

    private static void pointer(Graphics2D g, int x, int y) {
        Path2D p = new Path2D.Float();
        p.moveTo(x, y);
        p.lineTo(x, y + 10);
        p.lineTo(x + 2.6, y + 7.6);
        p.lineTo(x + 4.6, y + 11.6);
        p.lineTo(x + 6.2, y + 10.8);
        p.lineTo(x + 4.2, y + 7);
        p.lineTo(x + 7.4, y + 7);
        p.closePath();
        g.setColor(Color.WHITE);
        g.fill(p);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(0.8f));
        g.draw(p);
    }

    /** Two nodes joined like on the map, with the map renderer's arrowheads. */
    public static Icon connection(ConnectionEntry entry) {
        return new Icon() {
            @Override public int getIconWidth() { return 72; }
            @Override public int getIconHeight() { return TILE_H; }

            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = prepare(g);
                tile(g2, x, y, getIconWidth(), TILE_H);
                int cy = y + TILE_H / 2;
                int ax = x + 11, bx = x + getIconWidth() - 11;
                g2.setColor(entry.colour);
                Polygon p = new Polygon();
                // the map draws connections first, then the nodes on top
                if (entry.backColour != null) {
                    // Reverse + one-way: one line in its own colour, the two arrows base to base, as on the map
                    ConnectionDrawThread.drawReverseOneWayPair(g2, p, ax, cy, bx, cy, NODE, NODE * 2, bFilledArrows, true,
                            entry.lineColour, entry.colour, entry.backColour);
                } else {
                    ConnectionDrawThread.drawConnection(g2, p, ax, cy, bx, cy, entry.dual, NODE, NODE * 2, bFilledArrows);
                    if (entry.dual) ConnectionDrawThread.drawConnection(g2, p, bx, cy, ax, cy, true, NODE, NODE * 2, bFilledArrows);
                }
                drawNode(g2, entry.fromNode, ax, cy);
                drawNode(g2, entry.toNode, bx, cy);
                g2.dispose();
            }
        };
    }

    /** A mouse with the used button highlighted; drags get a four-way arrow. */
    /**
     * The mouse with the used button coloured, and nothing else to read: a click is the mouse
     * alone, a drag has motion lines trailing it, the wheel has small up and down chevrons.
     */
    public static Icon mouse(GestureRow.Mouse mouse) {
        boolean drag = mouse.name().endsWith("DRAG");
        boolean wheelGesture = mouse == GestureRow.Mouse.WHEEL;
        // room on the left for the motion lines, on the right for the chevrons
        int lead = drag ? 11 : 0;
        int width = lead + 18 + (wheelGesture ? 9 : 0);
        return new Icon() {
            @Override public int getIconWidth() { return width; }
            @Override public int getIconHeight() { return 24; }

            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = prepare(g);
                Color line = UIManager.getColor("Label.foreground");
                if (line == null) line = Color.DARK_GRAY;
                Color accent = UIManager.getColor("Component.accentColor");
                if (accent == null) accent = new Color(38, 117, 191);
                float mx = x + lead + 1.5f, my = y + 1.5f, w = 15, h = 21;
                RoundRectangle2D body = new RoundRectangle2D.Float(mx, my, w, h, 12, 12);
                Shape oldClip = g2.getClip();
                g2.clip(body);
                g2.setColor(accent);
                String name = mouse.name();
                // left and right read at a glance: blue left, orange right
                if (name.startsWith("LEFT")) g2.fill(new Rectangle.Float(mx, my, w / 2, h * 0.42f));
                if (name.startsWith("RIGHT")) {
                    g2.setColor(RIGHT_BUTTON);
                    g2.fill(new Rectangle.Float(mx + w / 2, my, w / 2, h * 0.42f));
                }
                g2.setClip(oldClip);
                g2.setStroke(new BasicStroke(1.1f));
                g2.setColor(line);
                g2.draw(body);
                g2.draw(new java.awt.geom.Line2D.Float(mx, my + h * 0.42f, mx + w, my + h * 0.42f));
                g2.draw(new java.awt.geom.Line2D.Float(mx + w / 2, my, mx + w / 2, my + h * 0.42f));
                // wheel / middle button
                boolean middle = name.startsWith("MIDDLE") || mouse == GestureRow.Mouse.WHEEL;
                RoundRectangle2D wheel = new RoundRectangle2D.Float(mx + w / 2 - 1.8f, my + 2, 3.6f, 5.5f, 3, 3);
                g2.setColor(middle ? accent : UIManager.getColor("Panel.background"));
                g2.fill(wheel);
                g2.setColor(line);
                g2.draw(wheel);
                if (drag) motionLines(g2, line, x, y);
                if (wheelGesture) wheelArrows(g2, line, x + lead + 22, y + 12);
                g2.dispose();
            }
        };
    }

    // short speed strokes trailing the mouse: it is moving while the button is held
    private static void motionLines(Graphics2D g, Color c, int x, int y) {
        g.setColor(c);
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new java.awt.geom.Line2D.Float(x + 2, y + 8, x + 9, y + 8));
        g.draw(new java.awt.geom.Line2D.Float(x + 0.5f, y + 12.5f, x + 9, y + 12.5f));
        g.draw(new java.awt.geom.Line2D.Float(x + 3, y + 17, x + 9, y + 17));
    }

    private static void moveArrows(Graphics2D g, Color c, float cx, float cy) {
        g.setColor(c);
        g.setStroke(new BasicStroke(1.1f));
        float r = 5.5f, a = 2.2f;
        g.draw(new java.awt.geom.Line2D.Float(cx - r, cy, cx + r, cy));
        g.draw(new java.awt.geom.Line2D.Float(cx, cy - r, cx, cy + r));
        for (int i = 0; i < 4; i++) {
            Graphics2D r2 = (Graphics2D) g.create();
            r2.rotate(Math.PI / 2 * i, cx, cy);
            Path2D head = new Path2D.Float();
            head.moveTo(cx + r - a, cy - a);
            head.lineTo(cx + r, cy);
            head.lineTo(cx + r - a, cy + a);
            r2.draw(head);
            r2.dispose();
        }
    }

    private static void wheelArrows(Graphics2D g, Color c, float cx, float cy) {
        g.setColor(c);
        g.setStroke(new BasicStroke(1.1f));
        Path2D up = new Path2D.Float();
        up.moveTo(cx - 3, cy - 3);
        up.lineTo(cx, cy - 6);
        up.lineTo(cx + 3, cy - 3);
        g.draw(up);
        Path2D down = new Path2D.Float();
        down.moveTo(cx - 3, cy + 3);
        down.lineTo(cx, cy + 6);
        down.lineTo(cx + 3, cy + 3);
        g.draw(down);
    }

    /** Key caps for a key combination, e.g. [Ctrl] + [X]. */
    public static final class KeyCaps extends JComponent {
        private final java.util.List<String> keys;
        private int pad = 10;
        private boolean sideMarks;
        private boolean plus = true;

        public KeyCaps(java.util.List<String> keys) {
            this.keys = keys;
            setFont(UIManager.getFont("Label.font").deriveFont(11f));
        }

        /** Smaller caps, for gesture glyphs that share a narrow column with their text. */
        public KeyCaps compact() {
            pad = 4;
            sideMarks = true;
            setFont(UIManager.getFont("Label.font").deriveFont(9.5f));
            return this;
        }

        /** Keys side by side, with a small gap instead of a "+". */
        public KeyCaps withoutPlus() {
            plus = false;
            return this;
        }

        // compact caps write "L-Ctrl" as "Ctrl" with a small L in the corner
        private String label(String k) {
            return sideMarks && k.matches("[LR]-.+") ? k.substring(2) : k;
        }

        private String side(String k) {
            return sideMarks && k.matches("[LR]-.+") ? k.substring(0, 1) : null;
        }

        private Font sideFont() { return getFont().deriveFont(Font.BOLD, 7f); }

        // compact caps hug their letters: 3 px above the tallest ascender, 2 px below the baseline (option B)
        private static final int COMPACT_TOP = 3, COMPACT_BOTTOM = 2;

        private int ascender(FontMetrics fm) {
            return (int) Math.ceil(getFont().createGlyphVector(fm.getFontRenderContext(), "ShiftdlC").getVisualBounds().getHeight());
        }

        private int capHeight(FontMetrics fm) {
            return sideMarks ? COMPACT_TOP + ascender(fm) + COMPACT_BOTTOM : fm.getHeight() + 4;
        }

        private int baseline(Graphics2D g2, FontMetrics fm, int y, int h) {
            return sideMarks ? y + COMPACT_TOP + ascender(fm) : y + 2 + fm.getAscent();
        }

        private int capWidth(FontMetrics fm, String k) {
            int sideWidth = side(k) == null ? 0 : getFontMetrics(sideFont()).stringWidth(side(k)) + 1;
            return Math.max(fm.stringWidth(label(k)) + pad + sideWidth, 16);
        }

        private int separator(FontMetrics fm) { return plus ? fm.stringWidth("+") + 6 : 2; }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            int w = 0;
            for (int i = 0; i < keys.size(); i++) {
                w += capWidth(fm, keys.get(i));
                if (i < keys.size() - 1) w += separator(fm);
            }
            return new Dimension(w + 1, sideMarks ? capHeight(fm) : fm.getHeight() + 6);
        }

        // without this a layout short of room squeezes the caps to nothing
        @Override
        public Dimension getMinimumSize() { return getPreferredSize(); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = prepare(g);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            Color fg = UIManager.getColor("Label.foreground");
            Color border = UIManager.getColor("Component.borderColor");
            Color cap = UIManager.getColor("TextField.background");
            if (border == null) border = Color.GRAY;
            if (cap == null) cap = Color.WHITE;
            int h = capHeight(fm), y = (getHeight() - h) / 2, x = 0;
            int base = baseline(g2, fm, y, h);
            for (int i = 0; i < keys.size(); i++) {
                String k = keys.get(i);
                int w = capWidth(fm, k);
                g2.setColor(cap);
                g2.fillRoundRect(x, y, w, h, 6, 6);
                g2.setColor(border);
                g2.drawRoundRect(x, y, w - 1, h - 1, 6, 6);
                g2.drawLine(x + 2, y + h - 1, x + w - 3, y + h - 1);
                g2.setColor(fg);
                String label = label(k), side = side(k);
                if (side == null) {
                    g2.drawString(label, x + (w - fm.stringWidth(label)) / 2, base);
                } else {
                    // the small side letter on the label's baseline, just before the key name
                    Font small = sideFont();
                    int sideWidth = g2.getFontMetrics(small).stringWidth(side) + 1;
                    int start = x + (w - sideWidth - fm.stringWidth(label)) / 2;
                    g2.setFont(small);
                    g2.drawString(side, start, base);
                    g2.setFont(getFont());
                    g2.drawString(label, start + sideWidth, base);
                }
                x += w;
                if (i < keys.size() - 1) {
                    if (plus) g2.drawString("+", x + 3, base);
                    x += separator(fm);
                }
            }
            g2.dispose();
        }
    }
}
