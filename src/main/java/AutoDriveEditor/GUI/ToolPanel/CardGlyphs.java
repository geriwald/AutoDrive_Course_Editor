package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Help.LegendColours;
import AutoDriveEditor.RoadNetwork.LinkType;

import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import static AutoDriveEditor.XMLConfig.EditorXML.colourNodeRegular;
import static AutoDriveEditor.XMLConfig.EditorXML.colourNodeSubprio;

/** The simple icons of the option cards, drawn in a 32 x 20 box. */
public final class CardGlyphs {

    private CardGlyphs() {}

    private static final Stroke INK = new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final Stroke DASHED = new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{3f, 2.5f}, 0f);
    // a little thicker on the accent card so they stay legible
    private static final float LINK_WIDTH = 2.2f, LINK_WIDTH_ON_ACCENT = 2.8f;

    /** A coloured pictogram from an SVG file in the 32 x 20 box (vehicles, manoeuvres), the same on every card. */
    public static OptionCard.Glyph svg(String path) {
        com.formdev.flatlaf.extras.FlatSVGIcon icon = new com.formdev.flatlaf.extras.FlatSVGIcon(path, 32, 20);
        return (g, ink, onAccent) -> icon.paintIcon(null, g, 0, 0);
    }

    /** A toolbar icon (IconManager name), 20 x 20 in the middle of the box: the Tools cards keep their toolbar look. */
    public static OptionCard.Glyph icon(String iconName) {
        return (g, ink, onAccent) -> {
            // looked up when painted: a user icon set replaces the default one
            com.formdev.flatlaf.extras.FlatSVGIcon icon = AutoDriveEditor.Managers.IconManager.getSVGIcon(iconName, OptionCard.Glyph.HEIGHT, OptionCard.Glyph.HEIGHT);
            if (icon != null) icon.paintIcon(null, g, (OptionCard.Glyph.WIDTH - OptionCard.Glyph.HEIGHT) / 2, 0);
        };
    }

    /** A node dot in the node colour of the settings, read when painted. */
    public static OptionCard.Glyph node(boolean main) {
        return (g, ink, onAccent) -> {
            Color fill = main ? colourNodeRegular : colourNodeSubprio;
            Ellipse2D dot = new Ellipse2D.Float(9, 3, 14, 14);
            g.setColor(fill != null ? fill : Color.GRAY);
            g.fill(dot);
            g.setColor(new Color(0, 0, 0, 90));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(dot);
        };
    }

    public static final OptionCard.Glyph STRAIGHT = (g, ink, onAccent) -> {
        g.setColor(ink);
        g.setStroke(INK);
        g.draw(new Line2D.Float(6, 16, 26, 4));
        g.fill(new Ellipse2D.Float(2.6f, 14.1f, 4.8f, 4.8f));
        g.fill(new Ellipse2D.Float(24.6f, 1.1f, 4.8f, 4.8f));
    };

    public static final OptionCard.Glyph CURVE = (g, ink, onAccent) -> {
        g.setColor(ink);
        g.setStroke(INK);
        g.draw(new CubicCurve2D.Float(6, 16, 16, 17, 15, 3, 26, 4));
        g.fill(new Ellipse2D.Float(2.6f, 14.1f, 4.8f, 4.8f));
        g.fill(new Ellipse2D.Float(24.6f, 1.1f, 4.8f, 4.8f));
    };

    public static final OptionCard.Glyph RECTANGLE = (g, ink, onAccent) -> {
        g.setColor(ink);
        g.setStroke(DASHED);
        g.draw(new RoundRectangle2D.Float(5, 3, 22, 14, 2, 2));
    };

    public static final OptionCard.Glyph FREEFORM = (g, ink, onAccent) -> {
        Path2D lasso = new Path2D.Float();
        lasso.moveTo(9, 4);
        lasso.curveTo(18, 1, 29, 4, 26, 10);
        lasso.curveTo(23, 16, 13, 18, 7, 15);
        lasso.curveTo(2, 12, 3, 6, 9, 4);
        lasso.closePath();
        g.setColor(ink);
        g.setStroke(DASHED);
        g.draw(lasso);
    };

    /** An angle with its arc and two step ticks. */
    public static final OptionCard.Glyph SNAP = (g, ink, onAccent) -> {
        g.setColor(ink);
        g.setStroke(INK);
        g.draw(new Line2D.Float(5, 17, 28, 17));
        g.draw(new Line2D.Float(5, 17, 22, 3));
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Float(-7, 5, 24, 24, 0, 39.5f, Arc2D.OPEN));
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Float(21.5f, 13, 24, 12));
        g.draw(new Line2D.Float(19, 8.5f, 21, 7));
    };

    /** A falloff shape: its curve from the grabbed node (top centre) down to the radius on each side. */
    public static OptionCard.Glyph falloff(AutoDriveEditor.RoadNetwork.Falloff f) {
        return (g, ink, onAccent) -> {
            Path2D curve = new Path2D.Float();
            int steps = 24;
            for (int i = -steps; i <= steps; i++) {
                double t = Math.abs(i) / (double) steps;
                float x = 16 + 13f * i / steps, y = (float) (17 - 14 * f.weight(t));
                if (i == -steps) curve.moveTo(x, y);
                else curve.lineTo(x, y);
            }
            g.setColor(ink);
            g.setStroke(INK);
            g.draw(curve);
            g.fill(new Ellipse2D.Float(13.6f, 0.6f, 4.8f, 4.8f));
        };
    }

    /** The resample on release: a curve with evenly spaced ticks. */
    public static final OptionCard.Glyph RESAMPLE = (g, ink, onAccent) -> {
        g.setColor(ink);
        g.setStroke(INK);
        g.draw(new CubicCurve2D.Float(4, 16, 12, 16, 14, 4, 28, 4));
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (float[] p : new float[][]{{4, 16}, {10.5f, 14.4f}, {15, 10}, {20.5f, 5.6f}, {28, 4}}) g.fill(new Ellipse2D.Float(p[0] - 2, p[1] - 2, 4, 4));
    };

    /** Two opposite one-way lanes joining into one two-way line: Merge to two-way. */
    public static final OptionCard.Glyph MERGE_LANES = (g, ink, onAccent) -> {
        g.setColor(ink);
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D lanes = new Path2D.Float();
        lanes.moveTo(3, 4);
        lanes.curveTo(9, 4, 11, 10, 16, 10);
        lanes.moveTo(3, 16);
        lanes.curveTo(9, 16, 11, 10, 16, 10);
        lanes.lineTo(26, 10);
        g.draw(lanes);
        Path2D head = new Path2D.Float();
        head.moveTo(30, 10);
        head.lineTo(25, 6.5f);
        head.lineTo(25, 13.5f);
        head.closePath();
        g.fill(head);
        Path2D tail = new Path2D.Float();
        tail.moveTo(16, 10);
        tail.lineTo(21, 6.5f);
        tail.lineTo(21, 13.5f);
        tail.closePath();
        g.fill(tail);
    };

    /**
     * A link type as the map draws it, in the map colours of the settings (read when painted):
     * the line, its direction triangles, and one faint contour around all of them together.
     * Reverse + one-way: one line in its own colour, the one-way and the reverse arrows base to
     * base on it.
     */
    public static OptionCard.Glyph link(LinkType type) {
        return (g, ink, onAccent) -> {
            LegendColours c = LegendColours.fromEditorSettings();
            float w = onAccent ? LINK_WIDTH_ON_ACCENT : LINK_WIDTH;
            Shape line;
            Shape[] arrows;
            Color lineColour;
            Color[] arrowColours;
            switch (type) {
                case ONE_WAY:
                    line = line(3, 29, w);
                    arrows = new Shape[]{arrow(21, 1, 9, 6)};
                    lineColour = c.connectRegular;
                    arrowColours = new Color[]{c.connectRegular};
                    break;
                case TWO_WAY:
                    line = line(9, 23, w);
                    arrows = new Shape[]{arrow(31, 1, 8, 5.5f), arrow(1, -1, 8, 5.5f)};
                    lineColour = c.connectDual;
                    arrowColours = new Color[]{c.connectDual, c.connectDual};
                    break;
                case REVERSE:
                    line = line(3, 29, w);
                    arrows = new Shape[]{arrow(21, 1, 9, 6)};
                    lineColour = c.connectReverse;
                    arrowColours = new Color[]{c.connectReverse};
                    break;
                default:
                    line = line(2, 30, w);
                    arrows = new Shape[]{arrow(24.5f, 1, 8.5f, 6), arrow(7.5f, -1, 8.5f, 6)};
                    lineColour = c.connectReverseOneWay;
                    arrowColours = new Color[]{c.connectRegular, c.connectReverse};
            }
            // the contour of the union: one outline, never across the line where a triangle meets it
            Area all = new Area(line);
            for (Shape a : arrows) all.add(new Area(a));
            g.setColor(OptionCard.isDark() || onAccent ? new Color(255, 255, 255, 95) : new Color(0, 0, 0, 70));
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(all);
            g.setColor(lineColour);
            g.fill(line);
            for (int i = 0; i < arrows.length; i++) {
                g.setColor(arrowColours[i]);
                g.fill(arrows[i]);
            }
        };
    }

    private static Shape line(float x1, float x2, float width) {
        return new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(new Line2D.Float(x1, 10, x2, 10));
    }

    // a triangle, tip at (tip, 10), pointing right (dir 1) or left (dir -1)
    private static Shape arrow(float tip, int dir, float depth, float half) {
        float base = tip - dir * depth;
        Path2D t = new Path2D.Float();
        t.moveTo(tip, 10);
        t.lineTo(base, 10 - half);
        t.lineTo(base, 10 + half);
        t.closePath();
        return t;
    }
}
