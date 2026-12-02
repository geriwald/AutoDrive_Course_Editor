package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The centre line of a test lane or road: straights and circular arcs joined tangentially,
 * starting at the origin heading north unless given another start. Local frame: x east, y north; a positive sweep turns right
 * (clockwise). Pure geometry.
 */
public final class LaneShape {

    /** A straight ({@code radius == 0}) or an arc of a radius and a signed sweep, degrees, positive to the right. */
    public static final class Segment {
        public final double length, radius, sweepDegrees;

        private Segment(double length, double radius, double sweepDegrees) {
            this.length = length;
            this.radius = radius;
            this.sweepDegrees = sweepDegrees;
        }

        public boolean isArc() { return radius > 0; }
    }

    /** A point on the lane and the unit heading there. */
    public static final class Pose {
        public final double x, y, hx, hy;

        Pose(double x, double y, double hx, double hy) {
            this.x = x;
            this.y = y;
            this.hx = hx;
            this.hy = hy;
        }

        public Point2D point() { return new Point2D.Double(x, y); }
    }

    private final List<Segment> segments = new ArrayList<>();
    // the pose at the start of each segment, and one more at the end
    private final List<Pose> starts = new ArrayList<>();
    private final List<Double> offsets = new ArrayList<>();
    private double length;

    public LaneShape() {
        this(0, 0, 0, 1);
    }

    /** A shape starting at a point with a unit heading. */
    public LaneShape(double x, double y, double hx, double hy) {
        starts.add(new Pose(x, y, hx, hy));
        offsets.add(0.0);
    }

    /** A straight; one of no length is left out. */
    public LaneShape straight(double length) {
        if (length <= 1e-9) return this;
        return add(new Segment(length, 0, 0));
    }

    /** An arc turning right for a positive sweep, left for a negative one. */
    public LaneShape arc(double radius, double sweepDegrees) {
        return add(new Segment(radius * Math.toRadians(Math.abs(sweepDegrees)), radius, sweepDegrees));
    }

    private LaneShape add(Segment s) {
        Pose end = along(starts.get(starts.size() - 1), s, s.length);
        segments.add(s);
        starts.add(end);
        length += s.length;
        offsets.add(length);
        return this;
    }

    public List<Segment> segments() { return Collections.unmodifiableList(segments); }

    public double length() { return length; }

    /** The arc length at which a segment starts. */
    public double offset(int segment) { return offsets.get(segment); }

    public Pose end() { return starts.get(starts.size() - 1); }

    /** The pose at an arc length from the start, clamped to the lane. */
    public Pose poseAt(double s) {
        s = Math.max(0, Math.min(length, s));
        for (int i = 0; i < segments.size(); i++) {
            if (s <= offsets.get(i + 1) + 1e-12 || i == segments.size() - 1) {
                return along(starts.get(i), segments.get(i), s - offsets.get(i));
            }
        }
        return starts.get(0);
    }

    /** The lane as a path from t = 0 to t = 1 by arc length, for {@link AdaptiveSpacing}. */
    public AdaptiveSpacing.Path asPath() {
        return t -> poseAt(t * length).point();
    }

    // the pose at a distance d into the segment that starts at p
    private static Pose along(Pose p, Segment s, double d) {
        if (!s.isArc()) return new Pose(p.x + d * p.hx, p.y + d * p.hy, p.hx, p.hy);
        double sign = Math.signum(s.sweepDegrees);
        // the centre lies to the right of the heading for a right turn
        double nx = p.hy * sign, ny = -p.hx * sign;
        double cx = p.x + s.radius * nx, cy = p.y + s.radius * ny;
        double phi = d / s.radius * sign; // clockwise rotation for a right turn
        double rx = p.x - cx, ry = p.y - cy;
        double cos = Math.cos(phi), sin = Math.sin(phi);
        double qx = rx * cos + ry * sin, qy = -rx * sin + ry * cos;
        double hx = p.hx * cos + p.hy * sin, hy = -p.hx * sin + p.hy * cos;
        return new Pose(cx + qx, cy + qy, hx, hy);
    }
}
