package AutoDriveEditor.Classes.Curves;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * A centripetal Catmull–Rom spline (alpha = 0.5) through a chain of points, used to resample an
 * existing path: the curve passes through every point, and unlike the uniform spline it makes no
 * loop or cusp where very short and very long links meet. A segment needs one point on each side,
 * so the chain takes a phantom point before its first point and after its last one; they set the
 * tangent at the ends.
 * <p>
 * Pure geometry, world coordinates (x, z).
 */
public final class CatmullRom {

    // knots closer than this are moved apart, so repeated points do not divide by zero
    private static final double MIN_KNOT = 1e-4;

    private final List<Point2D> points;

    /**
     * @param chain  the points the curve passes through, at least two
     * @param before the phantom point before the first one
     * @param after  the phantom point after the last one
     */
    public CatmullRom(List<Point2D> chain, Point2D before, Point2D after) {
        if (chain.size() < 2) throw new IllegalArgumentException("a spline needs two points");
        points = new ArrayList<>(chain.size() + 2);
        points.add(before);
        points.addAll(chain);
        points.add(after);
    }

    /** The point that mirrors {@code second} through {@code end}: a phantom point that keeps the end's own direction. */
    public static Point2D reflect(Point2D end, Point2D second) {
        return new Point2D.Double(2 * end.getX() - second.getX(), 2 * end.getY() - second.getY());
    }

    /** The number of segments, one per link of the chain. */
    public int segments() { return points.size() - 3; }

    /**
     * @param segment the link, 0 for the chain's first point to its second
     * @param u       0 at the segment's start point, 1 at its end point
     */
    public Point2D at(int segment, double u) {
        Point2D p0 = points.get(segment), p1 = points.get(segment + 1), p2 = points.get(segment + 2), p3 = points.get(segment + 3);
        if (u <= 0) return new Point2D.Double(p1.getX(), p1.getY());
        if (u >= 1) return new Point2D.Double(p2.getX(), p2.getY());
        double t0 = 0;
        double t1 = t0 + knot(p0, p1);
        double t2 = t1 + knot(p1, p2);
        double t3 = t2 + knot(p2, p3);
        double t = t1 + u * (t2 - t1);
        // Barry and Goldman's pyramid
        double a1x = lerp(p0.getX(), p1.getX(), t0, t1, t), a1z = lerp(p0.getY(), p1.getY(), t0, t1, t);
        double a2x = lerp(p1.getX(), p2.getX(), t1, t2, t), a2z = lerp(p1.getY(), p2.getY(), t1, t2, t);
        double a3x = lerp(p2.getX(), p3.getX(), t2, t3, t), a3z = lerp(p2.getY(), p3.getY(), t2, t3, t);
        double b1x = lerp(a1x, a2x, t0, t2, t), b1z = lerp(a1z, a2z, t0, t2, t);
        double b2x = lerp(a2x, a3x, t1, t3, t), b2z = lerp(a2z, a3z, t1, t3, t);
        return new Point2D.Double(lerp(b1x, b2x, t1, t2, t), lerp(b1z, b2z, t1, t2, t));
    }

    /**
     * The curve from chain point {@code from} to chain point {@code to}, as a path from t = 0 to 1;
     * each link takes an equal share of t (AdaptiveSpacing measures the real length itself).
     */
    public AdaptiveSpacing.Path span(int from, int to) {
        int links = to - from;
        return t -> {
            if (t >= 1) return at(to - 1, 1);
            double x = Math.max(0, t) * links;
            int k = Math.min(links - 1, (int) Math.floor(x));
            return at(from + k, x - k);
        };
    }

    private static double knot(Point2D a, Point2D b) {
        return Math.max(MIN_KNOT, Math.sqrt(a.distance(b)));
    }

    private static double lerp(double a, double b, double ta, double tb, double t) {
        return ((tb - t) * a + (t - ta) * b) / (tb - ta);
    }
}
