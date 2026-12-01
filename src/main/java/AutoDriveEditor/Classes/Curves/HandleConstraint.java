package AutoDriveEditor.Classes.Curves;

import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Ctrl while dragging a Bézier handle: the handle slides along the outer line of the end it
 * belongs to, the road through that end extended beyond it ({@link TangentJunction#outerDirection}),
 * so the curve stays tangent to the road there while the handle's reach changes.
 * <p>
 * Which end a handle belongs to: with two or more handles, the first belongs to the start and the
 * last to the end; the handles in between do not touch either end's tangent and are not
 * constrained. With one handle, it belongs to the end whose line is nearer the pointer, and when
 * both lines cross in front of their ends and the pointer is near that crossing, it snaps there,
 * where the curve is tangent to both roads.
 * <p>
 * Pure geometry, world coordinates (x, z).
 */
public final class HandleConstraint {

    /** The outer line of an end: from the end node, forward along its road. */
    public static final class Line {
        public final Point2D origin;
        /** Unit direction, pointing away from the road, beyond the node. */
        public final Point2D direction;

        public Line(Point2D origin, Point2D direction) {
            this.origin = origin;
            this.direction = direction;
        }
    }

    /** Where the handle goes, and the lines that hold it there (two at the crossing). */
    public static final class Result {
        public final Point2D point;
        public final List<Line> lines;
        public final boolean atCrossing;

        Result(Point2D point, List<Line> lines, boolean atCrossing) {
            this.point = point;
            this.lines = lines;
            this.atCrossing = atCrossing;
        }
    }

    private HandleConstraint() {}

    /**
     * @param node       the end of the curve
     * @param neighbours the nodes it is linked to
     * @param other      the other end of the curve
     * @return the end's outer line, or null when it has no outer link (a free end)
     */
    public static Line outerLine(Point2D node, List<Point2D> neighbours, Point2D other) {
        Point2D direction = TangentJunction.outerDirection(node, neighbours, other);
        return direction == null ? null : new Line(node, direction);
    }

    /** The point of the line nearest to {@code p}, never behind the node. */
    public static Point2D project(Line line, Point2D p) {
        double t = (p.getX() - line.origin.getX()) * line.direction.getX() + (p.getY() - line.origin.getY()) * line.direction.getY();
        t = Math.max(0, t);
        return new Point2D.Double(line.origin.getX() + t * line.direction.getX(), line.origin.getY() + t * line.direction.getY());
    }

    /** Where both lines cross in front of both nodes, or null (parallel, or crossing behind one). */
    public static Point2D crossing(Line a, Line b) {
        Point2D da = a.direction, db = b.direction;
        double cross = da.getX() * db.getY() - da.getY() * db.getX();
        if (Math.abs(cross) < Math.sin(Math.toRadians(TangentJunction.MIN_ANGLE_DEGREES))) return null;
        double wx = b.origin.getX() - a.origin.getX();
        double wz = b.origin.getY() - a.origin.getY();
        double s = (wx * db.getY() - wz * db.getX()) / cross;
        double t = (wx * da.getY() - wz * da.getX()) / cross;
        if (s <= 0 || t <= 0) return null;
        return new Point2D.Double(a.origin.getX() + s * da.getX(), a.origin.getY() + s * da.getY());
    }

    /**
     * @param desired    where the handle would go without the constraint
     * @param index      the handle's index among the active handles
     * @param count      the number of active handles
     * @param start      the start's outer line, or null
     * @param end        the end's outer line, or null
     * @param snapRadius world distance from the crossing within which a single handle snaps to it
     * @return the constrained position, or null when this handle has no line to follow
     */
    public static Result constrain(Point2D desired, int index, int count, Line start, Line end, double snapRadius) {
        if (count == 1) return single(desired, start, end, snapRadius);
        Line line = index == 0 ? start : (index == count - 1 ? end : null);
        if (line == null) return null;
        return new Result(project(line, desired), Collections.singletonList(line), false);
    }

    private static Result single(Point2D desired, Line start, Line end, double snapRadius) {
        if (start == null && end == null) return null;
        if (start == null || end == null) {
            Line line = start != null ? start : end;
            return new Result(project(line, desired), Collections.singletonList(line), false);
        }
        Point2D crossing = crossing(start, end);
        if (crossing != null && crossing.distance(desired) <= snapRadius) {
            return new Result(crossing, Arrays.asList(start, end), true);
        }
        Point2D onStart = project(start, desired);
        Point2D onEnd = project(end, desired);
        boolean startNearer = onStart.distance(desired) <= onEnd.distance(desired);
        return new Result(startNearer ? onStart : onEnd, Collections.singletonList(startNearer ? start : end), false);
    }
}
