package AutoDriveEditor.Classes.Curves;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Places curve nodes at the same spacing as straight lines: the curve is
 * measured along its length, the node count comes from length / spacing,
 * and the nodes sit at equal distances along the curve (arc-length
 * parametrisation, not equal steps of the Bézier parameter t).
 * Pure geometry, world coordinates (x, z), so it can be unit tested.
 */
public final class CurveSpacing {

    /** Number of straight pieces used to measure a curve. */
    public static final int SAMPLES = 512;
    /** A curve always keeps at least one intermediate node (two segments). */
    public static final int MIN_SEGMENTS = 2;

    private CurveSpacing() {}

    /** @return the point at parameter t of the Bézier curve with these control points (de Casteljau) */
    public static Point2D bezierPoint(List<? extends Point2D> controls, double t) {
        int n = controls.size();
        double[] x = new double[n];
        double[] z = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = controls.get(i).getX();
            z[i] = controls.get(i).getY();
        }
        for (int level = n - 1; level > 0; level--) {
            for (int i = 0; i < level; i++) {
                x[i] = x[i] + (x[i + 1] - x[i]) * t;
                z[i] = z[i] + (z[i + 1] - z[i]) * t;
            }
        }
        return new Point2D.Double(x[0], z[0]);
    }

    /** @return a fine polyline along the Bézier curve, from the first to the last control point exactly */
    public static List<Point2D> sampleBezier(List<? extends Point2D> controls) {
        List<Point2D> points = new ArrayList<>(SAMPLES + 1);
        for (int i = 0; i <= SAMPLES; i++) points.add(bezierPoint(controls, i / (double) SAMPLES));
        return points;
    }

    public static double length(List<? extends Point2D> polyline) {
        double length = 0;
        for (int i = 1; i < polyline.size(); i++) length += polyline.get(i).distance(polyline.get(i - 1));
        return length;
    }

    /** @return the number of segments between the end nodes, like a straight line of that length */
    public static int segmentCount(double length, double spacing) {
        return Math.max(MIN_SEGMENTS, (int) Math.round(length / spacing));
    }

    /**
     * @return the {@code segments - 1} intermediate points at equal distances along the polyline;
     *         the end points themselves are not included
     */
    public static List<Point2D> resample(List<? extends Point2D> polyline, int segments) {
        double step = length(polyline) / segments;
        List<Point2D> result = new ArrayList<>(segments - 1);
        int piece = 1;
        double walked = 0; // length of the polyline up to the start of the current piece
        for (int k = 1; k < segments; k++) {
            double target = step * k;
            double pieceLength = polyline.get(piece).distance(polyline.get(piece - 1));
            while (walked + pieceLength < target && piece < polyline.size() - 1) {
                walked += pieceLength;
                piece++;
                pieceLength = polyline.get(piece).distance(polyline.get(piece - 1));
            }
            Point2D a = polyline.get(piece - 1);
            Point2D b = polyline.get(piece);
            double f = (pieceLength == 0) ? 0 : (target - walked) / pieceLength;
            result.add(new Point2D.Double(a.getX() + (b.getX() - a.getX()) * f, a.getY() + (b.getY() - a.getY()) * f));
        }
        return result;
    }
}
