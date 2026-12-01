package AutoDriveEditor.Classes.Curves;

import java.awt.geom.Point2D;
import java.util.List;

/**
 * The control point of a curve that continues the roads at both of its ends.
 * <p>
 * At each end, the outer link is the existing link that, extended through the end, heads most
 * straight towards the other end. The curve's one control point is where the two outer lines
 * cross, so the quadratic Bézier leaves A along A's road and reaches B along B's road. When the
 * lines are (nearly) parallel, cross behind an end, or cross too far away, there is no such
 * point and the curve keeps its default layout.
 * <p>
 * Pure geometry, world coordinates (x, z).
 */
public final class TangentJunction {

    /** Lines closer than this to parallel have no useful crossing. */
    public static final double MIN_ANGLE_DEGREES = 5;
    /** A crossing further from either end than this many times the end-to-end distance is too far. */
    public static final double MAX_DISTANCE_RATIO = 3;

    private TangentJunction() {}

    /**
     * @param a          the start of the curve
     * @param aLinks     the nodes A is linked to (either direction)
     * @param b          the end of the curve
     * @param bLinks     the nodes B is linked to (either direction)
     * @return the control point, or null when the curve should keep its default layout
     */
    public static Point2D controlPoint(Point2D a, List<Point2D> aLinks, Point2D b, List<Point2D> bLinks) {
        Point2D da = outerDirection(a, aLinks, b);
        Point2D db = outerDirection(b, bLinks, a);
        if (da == null || db == null) return null;
        return controlPoint(a, da, b, db);
    }

    /**
     * The same, from the outer directions of both ends ({@link #outerDirection}).
     *
     * @return the control point, or null when the curve should keep its default layout
     */
    public static Point2D controlPoint(Point2D a, Point2D da, Point2D b, Point2D db) {
        double cross = da.getX() * db.getY() - da.getY() * db.getX();
        if (Math.abs(cross) < Math.sin(Math.toRadians(MIN_ANGLE_DEGREES))) return null;
        // a + s * da = b + t * db
        double wx = b.getX() - a.getX();
        double wz = b.getY() - a.getY();
        double s = (wx * db.getY() - wz * db.getX()) / cross;
        double t = (wx * da.getY() - wz * da.getX()) / cross;
        if (s <= 0 || t <= 0) return null;
        double limit = MAX_DISTANCE_RATIO * a.distance(b);
        if (s > limit || t > limit) return null;
        return new Point2D.Double(a.getX() + s * da.getX(), a.getY() + s * da.getY());
    }

    /**
     * The unit direction of the node's outer link: the link from a neighbour, extended through
     * the node, that heads most straight towards the other end. A link to the other end itself
     * does not count.
     *
     * @return the direction, or null when the node has no other link
     */
    public static Point2D outerDirection(Point2D node, List<Point2D> neighbours, Point2D other) {
        double ox = other.getX() - node.getX();
        double oz = other.getY() - node.getY();
        double oLength = Math.hypot(ox, oz);
        Point2D best = null;
        double bestCos = Double.NEGATIVE_INFINITY;
        for (Point2D n : neighbours) {
            if (n.distance(other) < 1e-9) continue;
            double dx = node.getX() - n.getX();
            double dz = node.getY() - n.getY();
            double length = Math.hypot(dx, dz);
            if (length < 1e-9) continue;
            double cos = oLength < 1e-9 ? 0 : (dx * ox + dz * oz) / (length * oLength);
            if (cos > bestCos) {
                bestCos = cos;
                best = new Point2D.Double(dx / length, dz / length);
            }
        }
        return best;
    }

    /**
     * The handles of the same curve with {@code count} control points: the quadratic A, C, B
     * raised to degree {@code count + 1}, so every count draws the same tangent curve.
     */
    public static Point2D[] handles(Point2D a, Point2D c, Point2D b, int count) {
        double[][] points = {{a.getX(), a.getY()}, {c.getX(), c.getY()}, {b.getX(), b.getY()}};
        while (points.length < count + 2) {
            int n = points.length; // degree n - 1 -> n
            double[][] raised = new double[n + 1][];
            raised[0] = points[0];
            raised[n] = points[n - 1];
            for (int i = 1; i < n; i++) {
                double f = i / (double) n;
                raised[i] = new double[]{f * points[i - 1][0] + (1 - f) * points[i][0], f * points[i - 1][1] + (1 - f) * points[i][1]};
            }
            points = raised;
        }
        Point2D[] handles = new Point2D[count];
        for (int i = 0; i < count; i++) handles[i] = new Point2D.Double(points[i + 1][0], points[i + 1][1]);
        return handles;
    }
}
