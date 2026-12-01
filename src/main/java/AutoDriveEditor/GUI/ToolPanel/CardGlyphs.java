package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Help.LegendColours;
import AutoDriveEditor.RoadNetwork.LinkType;

import java.awt.*;
import java.awt.geom.Arc2D;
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
    // plain strokes, no outline; a little thicker on the accent card so they stay legible
    private static final float LINK_WIDTH = 2.2f, LINK_WIDTH_ON_ACCENT = 2.8f;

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

    /**
     * A link type as the map draws it, in the map colours of the settings (read when painted),
     * drawn plain, without outlines. Reverse + one-way: one line in its own colour,
     * the one-way and the reverse arrows base to base on it.
     */
    public static OptionCard.Glyph link(LinkType type) {
        return (g, ink, onAccent) -> {
            LegendColours c = LegendColours.fromEditorSettings();
            switch (type) {
                case ONE_WAY:
                    line(g, 3, 29, c.connectRegular, onAccent);
                    arrow(g, 19.5f, 1, c.connectRegular, onAccent, 7, 4.5f);
                    break;
                case TWO_WAY:
                    line(g, 6, 26, c.connectDual, onAccent);
                    arrow(g, 30, 1, c.connectDual, onAccent, 6, 4);
                    arrow(g, 2, -1, c.connectDual, onAccent, 6, 4);
                    break;
                case REVERSE:
                    line(g, 3, 29, c.connectReverse, onAccent);
                    arrow(g, 19.5f, 1, c.connectReverse, onAccent, 7, 4.5f);
                    break;
                default:
                    line(g, 3, 29, c.connectReverseOneWay, onAccent);
                    arrow(g, 23, 1, c.connectRegular, onAccent, 7, 4.5f);
                    arrow(g, 9, -1, c.connectReverse, onAccent, 7, 4.5f);
            }
        };
    }

    private static void line(Graphics2D g, float x1, float x2, Color colour, boolean onAccent) {
        g.setColor(colour);
        g.setStroke(new BasicStroke(onAccent ? LINK_WIDTH_ON_ACCENT : LINK_WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Float(x1, 10, x2, 10));
    }

    // a filled triangle, tip at (tip, 10), pointing right (dir 1) or left (dir -1); a little larger on the accent card
    private static void arrow(Graphics2D g, float tip, int dir, Color colour, boolean onAccent, float depth, float half) {
        if (onAccent) {
            depth += 0.8f;
            half += 0.6f;
        }
        float base = tip - dir * depth;
        Path2D t = new Path2D.Float();
        t.moveTo(tip, 10);
        t.lineTo(base, 10 - half);
        t.lineTo(base, 10 + half);
        t.closePath();
        g.setColor(colour);
        g.fill(t);
    }
}
