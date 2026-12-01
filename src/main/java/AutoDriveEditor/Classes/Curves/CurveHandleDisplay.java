package AutoDriveEditor.Classes.Curves;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Display rules for curve control points (handles): their on-screen size, their colours
 * and the control polygon drawn between them. Free of editor state, so it can be unit tested.
 */
public final class CurveHandleDisplay {

    /** Smallest handle in pixels, so a handle stays easy to grab when zoomed out. */
    public static final int MIN_HANDLE_SIZE = 17;
    /** Largest handle in pixels, so handles do not grow huge when zoomed in. */
    public static final int MAX_HANDLE_SIZE = 21;
    /** Handles are this much larger than nodes between the two limits. */
    public static final double HANDLE_TO_NODE_RATIO = 1.5;

    /** The line between handles; the same white as the default control point. */
    public static final Color HANDLE_LINE = Color.WHITE;
    /** One-pixel edge around the line and the points, so white still reads on light map areas. */
    public static final Color HANDLE_OUTLINE = new Color(0, 0, 0, 153);
    /** The app's accent blue, for when the look and feel gives none. */
    public static final Color FALLBACK_ACCENT = new Color(38, 117, 191);

    // solid: a dashed line with an edge breaks into busy dark stripes
    private static final BasicStroke LINE_STROKE = new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke OUTLINE_STROKE = new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    private CurveHandleDisplay() {}

    /**
     * @param active  true while the point is hovered or dragged
     * @param idle    the control point colour setting
     * @param accent  the look and feel accent, or null
     * @return the fill of a handle
     */
    public static Color pointFill(boolean active, Color idle, Color accent) {
        if (!active) return idle;
        return accent != null ? accent : FALLBACK_ACCENT;
    }

    /** @return true when the handle is the one dragged, or, when none is, the one under the mouse */
    public static boolean isActive(Object handle, Object hovered, Object dragged) {
        if (handle == null) return false;
        return dragged != null ? handle == dragged : handle == hovered;
    }

    /** Draws the handle line through the given screen points: thin white on a dark edge. */
    public static void drawHandleLine(Graphics2D g, List<? extends Point2D> screenPoints) {
        if (screenPoints.size() < 2) return;
        Path2D path = new Path2D.Double();
        for (int i = 0; i < screenPoints.size(); i++) {
            Point2D p = screenPoints.get(i);
            if (i == 0) path.moveTo(p.getX(), p.getY()); else path.lineTo(p.getX(), p.getY());
        }
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setComposite(AlphaComposite.SrcOver);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setColor(HANDLE_OUTLINE);
        g2d.setStroke(OUTLINE_STROKE);
        g2d.draw(path);
        g2d.setColor(HANDLE_LINE);
        g2d.setStroke(LINE_STROKE);
        g2d.draw(path);
        g2d.dispose();
    }

    private static final float[] DASH = {6f, 4f};
    private static final BasicStroke DASH_STROKE = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, DASH, 0f);
    private static final BasicStroke DASH_OUTLINE_STROKE = new BasicStroke(3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, DASH, 0f);

    /** Light grey of the cone around a road guide line. */
    public static final Color CONE_FILL = new Color(220, 220, 220);

    /** Fills the cone around a road guide line: light grey at the given opacity, no outline. */
    public static void drawCone(Graphics2D g, Point2D apex, Point2D left, Point2D right, float alpha) {
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setComposite(AlphaComposite.SrcOver.derive(alpha));
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Path2D wedge = new Path2D.Double();
        wedge.moveTo(apex.getX(), apex.getY());
        wedge.lineTo(left.getX(), left.getY());
        wedge.lineTo(right.getX(), right.getY());
        wedge.closePath();
        g2d.setColor(CONE_FILL);
        g2d.fill(wedge);
        g2d.dispose();
    }

    /** Draws the line a Ctrl-dragged handle slides along: thin white dashes on a dark edge, at the given opacity. */
    public static void drawConstraintLine(Graphics2D g, Point2D from, Point2D to, float alpha) {
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setComposite(AlphaComposite.SrcOver.derive(alpha));
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        java.awt.geom.Line2D line = new java.awt.geom.Line2D.Double(from, to);
        g2d.setColor(HANDLE_OUTLINE);
        g2d.setStroke(DASH_OUTLINE_STROKE);
        g2d.draw(line);
        g2d.setColor(HANDLE_LINE);
        g2d.setStroke(DASH_STROKE);
        g2d.draw(line);
        g2d.dispose();
    }

    /**
     * @return the icon one pixel larger on each side, ringed by a {@link #HANDLE_OUTLINE} edge
     *         that follows its shape
     */
    public static BufferedImage outlined(BufferedImage icon) {
        int w = icon.getWidth(), h = icon.getHeight();
        BufferedImage out = new BufferedImage(w + 2, h + 2, BufferedImage.TYPE_INT_ARGB);
        int edgeAlpha = HANDLE_OUTLINE.getAlpha();
        int edgeRgb = HANDLE_OUTLINE.getRGB() & 0xFFFFFF;
        for (int y = 0; y < h + 2; y++) {
            for (int x = 0; x < w + 2; x++) {
                // the shape grown by one pixel: the strongest alpha around this pixel
                int max = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int ix = x - 1 + dx, iy = y - 1 + dy;
                        if (ix < 0 || iy < 0 || ix >= w || iy >= h) continue;
                        max = Math.max(max, icon.getRGB(ix, iy) >>> 24);
                    }
                }
                if (max > 0) out.setRGB(x, y, ((max * edgeAlpha / 255) << 24) | edgeRgb);
            }
        }
        Graphics2D g = out.createGraphics();
        g.drawImage(icon, 1, 1, null);
        g.dispose();
        return out;
    }

    /**
     * @param nodeSizePx the current on-screen node size in pixels
     * @return the on-screen handle size in pixels, always odd so the icon centres on the point
     */
    public static int handleSize(double nodeSizePx) {
        int size = (int) Math.round(nodeSizePx * HANDLE_TO_NODE_RATIO);
        size = Math.max(MIN_HANDLE_SIZE, Math.min(MAX_HANDLE_SIZE, size));
        // both limits are odd, so an even size lies strictly between them
        if (size % 2 == 0) size++;
        return size;
    }

    /** @return the classic Bézier control polygon: start, each handle in order, end */
    public static List<Point2D> bezierPolygon(Point2D start, List<? extends Point2D> handles, Point2D end) {
        List<Point2D> polygon = new ArrayList<>(handles.size() + 2);
        polygon.add(start);
        polygon.addAll(handles);
        polygon.add(end);
        return polygon;
    }

    /** @return the arc's radii as one line: start handle, centre, end handle */
    public static List<Point2D> arcPolygon(Point2D centre, Point2D start, Point2D end) {
        return Arrays.asList(start, centre, end);
    }
}
