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
        // the dark edge of the map handle, so a white point shows on a light tile
        return AutoDriveEditor.Classes.Curves.CurveHandleDisplay.outlined(getSVGBufferImage(icon, size, size, null));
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

    /**
     * The mouse with the used button coloured, and nothing else to read: a click is the mouse
     * alone, a drag has speed lines trailing it, leaning up like a slash; the wheel gesture draws
     * the wheel itself as a blue up and down arrow; a double-click has a small "2" by the button.
     */
    public static Icon mouse(GestureRow.Mouse mouse) {
        boolean drag = mouse.name().endsWith("DRAG");
        boolean wheelGesture = mouse == GestureRow.Mouse.WHEEL;
        // room on the left for the speed lines
        int lead = drag ? 11 : 0;
        boolean twice = mouse == GestureRow.Mouse.LEFT_DOUBLE_CLICK;
        int width = lead + 18 + (twice ? 7 : 0);
        return new Icon() {
            @Override public int getIconWidth() { return width; }
            @Override public int getIconHeight() { return 24; }

            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = prepare(g);
                Color line = UIManager.getColor("Label.foreground");
                if (line == null) line = Color.DARK_GRAY;
                Color accent = mouseAccent();
                float mx = x + lead + 1.5f, my = y + 1.5f, w = 15, h = MOUSE_BODY;
                float split = h * MOUSE_BUTTONS;
                RoundRectangle2D body = new RoundRectangle2D.Float(mx, my, w, h, 12, 12);
                Shape oldClip = g2.getClip();
                g2.clip(body);
                String name = mouse.name();
                // left and right read at a glance: blue left, orange right
                if (name.startsWith("LEFT")) {
                    g2.setColor(accent);
                    g2.fill(new Rectangle.Float(mx, my, w / 2, split));
                }
                if (name.startsWith("RIGHT")) {
                    g2.setColor(RIGHT_BUTTON);
                    g2.fill(new Rectangle.Float(mx + w / 2, my, w / 2, split));
                }
                g2.setClip(oldClip);
                g2.setStroke(new BasicStroke(1.1f));
                g2.setColor(line);
                g2.draw(body);
                g2.draw(new java.awt.geom.Line2D.Float(mx, my + split, mx + w, my + split));
                float cx = mx + w / 2;
                g2.draw(new java.awt.geom.Line2D.Float(cx, my, cx, my + split));
                Color bg = UIManager.getColor("Panel.background");
                if (bg == null) bg = Color.WHITE;
                RoundRectangle2D wheel = new RoundRectangle2D.Float(cx - 2.4f, my + 2.2f, 4.8f, split - 4.4f, 4f, 4f);
                if (wheelGesture) {
                    // the wheel is the gesture: its slot holds a blue up and down arrow instead
                    g2.setColor(bg);
                    g2.fill(new Rectangle.Float(cx - 3.6f, my + 0.6f, 7.2f, split - 1.2f));
                    // the tips stay clear of the top outline and of the buttons' bottom line
                    wheelArrow(g2, accent, line, cx, my + 2.7f, my + split - 2.7f);
                } else {
                    // wheel / middle button
                    g2.setColor(name.startsWith("MIDDLE") ? accent : bg);
                    g2.fill(wheel);
                    g2.setColor(line);
                    g2.draw(wheel);
                }
                if (drag) motionLines(g2, line, x, y);
                if (twice) {
                    g2.setColor(accent);
                    g2.setFont(g2.getFont().deriveFont(Font.BOLD, 10f));
                    g2.drawString("2", mx + w + 1.5f, my + 9f);
                }
                g2.dispose();
            }
        };
    }

    // the mouse body height, and the share of it the buttons take: a short palm, big buttons
    static final float MOUSE_BODY = 21f, MOUSE_BUTTONS = 0.6f;
    // the speed lines lean up like a slash, at this angle
    static final double SPEED_LINE_ANGLE = Math.toRadians(20);

    private static Color mouseAccent() {
        Color accent = UIManager.getColor("Component.accentColor");
        return accent != null ? accent : new Color(38, 117, 191);
    }

    // short speed strokes trailing the mouse, leaning up like "/": it is moving while the button is held
    private static void motionLines(Graphics2D g, Color c, int x, int y) {
        g.setColor(c);
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        float dx = (float) Math.cos(SPEED_LINE_ANGLE), dy = (float) Math.sin(SPEED_LINE_ANGLE);
        float[][] lines = {{2f, 9f, 7f}, {0.5f, 13.5f, 8.5f}, {3f, 18f, 6f}};
        for (float[] l : lines) {
            float x0 = x + l[0], y0 = y + l[1], len = l[2];
            g.draw(new java.awt.geom.Line2D.Float(x0, y0, x0 + len * dx, y0 - len * dy));
        }
    }

    // a vertical arrow with a head at each end, standing where the wheel is, with a thin outline in
    // the glyph's line colour so it reads on both themes
    private static void wheelArrow(Graphics2D g, Color fill, Color outline, float cx, float top, float bottom) {
        float a = 1.6f;
        Path2D arrow = new Path2D.Float();
        arrow.moveTo(cx, top);
        arrow.lineTo(cx, bottom);
        arrow.moveTo(cx - a, top + a);
        arrow.lineTo(cx, top);
        arrow.lineTo(cx + a, top + a);
        arrow.moveTo(cx - a, bottom - a);
        arrow.lineTo(cx, bottom);
        arrow.lineTo(cx + a, bottom - a);
        g.setColor(outline);
        g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(arrow);
        g.setColor(fill);
        g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(arrow);
    }

    /** Key caps for a key combination, e.g. [Ctrl] + [X], drawn with the SVG caps of {@link KeyIcon}. */
    public static final class KeyCaps extends JComponent {
        // cap heights: the regular caps of headers and the Shortcuts view, the compact caps of gesture glyphs
        static final int REGULAR_HEIGHT = 19, COMPACT_HEIGHT = 14;
        private final java.util.List<String> keys;
        private int capHeight = REGULAR_HEIGHT;
        private boolean plus = true;

        public KeyCaps(java.util.List<String> keys) {
            this.keys = keys;
            setFont(UIManager.getFont("Label.font").deriveFont(11f));
        }

        /** Smaller caps, for gesture glyphs that share a narrow column with their text. */
        public KeyCaps compact() {
            capHeight = COMPACT_HEIGHT;
            return this;
        }

        /** Keys side by side, with a small gap instead of a "+". */
        public KeyCaps withoutPlus() {
            plus = false;
            return this;
        }

        public java.util.List<String> keys() { return keys; }

        java.util.List<KeyIcon> icons() {
            java.util.List<KeyIcon> icons = new java.util.ArrayList<>();
            for (String k : keys) icons.add(KeyIcon.of(k, capHeight));
            return icons;
        }

        private int separator(FontMetrics fm) { return plus ? fm.stringWidth("+") + 6 : 2; }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            int w = 0;
            java.util.List<KeyIcon> icons = icons();
            for (int i = 0; i < icons.size(); i++) {
                w += icons.get(i).getIconWidth();
                if (i < icons.size() - 1) w += separator(fm);
            }
            return new Dimension(w, capHeight);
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
            int y = (getHeight() - capHeight) / 2, x = 0;
            java.util.List<KeyIcon> icons = icons();
            for (int i = 0; i < icons.size(); i++) {
                KeyIcon icon = icons.get(i);
                icon.paintIcon(this, g2, x, y);
                x += icon.getIconWidth();
                if (i < icons.size() - 1) {
                    if (plus) {
                        g2.setColor(fg != null ? fg : Color.DARK_GRAY);
                        g2.drawString("+", x + 3, y + (capHeight + fm.getAscent() - fm.getDescent()) / 2 - 1);
                    }
                    x += separator(fm);
                }
            }
            g2.dispose();
        }
    }
}
