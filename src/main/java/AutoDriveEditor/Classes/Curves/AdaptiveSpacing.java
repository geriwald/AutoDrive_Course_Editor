package AutoDriveEditor.Classes.Curves;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Places the intermediate nodes of a path so that AutoDrive does not slow down on it.
 * <p>
 * AutoDrive limits the speed by the turn between two consecutive links at a node: under 5 degrees
 * it does not slow down at all (FS25_AutoDrive, {@code DrivePathModule}). Nodes closer together on
 * a curve turn by less each, so the spacing is tightened where the path bends and kept long where
 * it is straight:
 * <ol>
 *   <li>the nodes are first spread at equal distances along the path, no further apart than the
 *       maximum spacing (the Tool panel slider);</li>
 *   <li>every node whose turn reaches {@link #MAX_TURN_DEGREES} marks its two links; each run of
 *       marked links is respaced on the curve, more densely where the measured curvature is
 *       higher, and the same is done again on the new nodes until no turn reaches the limit or a
 *       link would get shorter than {@link #MIN_SPACING}.</li>
 * </ol>
 * The nodes are placed by arc length and always evaluated on the path itself (its parameter, not
 * a chord). Pure geometry in world coordinates (x, z), so it can be unit tested.
 */
public final class AdaptiveSpacing {

    /** AutoDrive's corner speed limit starts at this turn between consecutive links. */
    public static final double MAX_TURN_DEGREES = 5.0;
    /** The shortest link the refinement makes, as AutoDrive's own recorder does in sharp turns. */
    public static final double MIN_SPACING = 0.25;

    // the refinement aims a little under the limit, so a respaced run does not land on it
    private static final double TARGET_TURN_RADIANS = Math.toRadians(MAX_TURN_DEGREES * 0.9);
    /** Straight pieces used to measure the path's length, unless the caller asks for more. */
    public static final int DEFAULT_SAMPLES = 1024;
    private static final double EPS = 1e-9;

    /** A path from t = 0 (its start node) to t = 1 (its end node). */
    public interface Path {
        Point2D at(double t);
    }

    private AdaptiveSpacing() {}

    /**
     * @param maxSpacing  the longest link, the slider value
     * @param minSegments the fewest links (a curve keeps at least one intermediate node)
     * @return the intermediate node positions, in order; the end nodes are not included
     */
    public static List<Point2D> intermediates(Path path, double maxSpacing, int minSegments) {
        return intermediates(path, maxSpacing, minSegments, DEFAULT_SAMPLES);
    }

    /**
     * As {@link #intermediates(Path, double, int)}, measuring the path with the given number of
     * straight pieces: a long path with many bends needs more than the default.
     */
    public static List<Point2D> intermediates(Path path, double maxSpacing, int minSegments, int samples) {
        ArcLength arc = new ArcLength(path, Math.max(1, samples));
        int segments = Math.max(minSegments, (int) Math.ceil(arc.length / maxSpacing - EPS));
        double[] pos = new double[segments + 1];
        for (int i = 0; i <= segments; i++) pos[i] = arc.length * i / segments;

        Point2D[] points = arc.pointsAt(pos);
        while (true) {
            double[] next = refine(pos, points);
            if (next == null) break;
            pos = next;
            points = arc.pointsAt(pos);
        }
        List<Point2D> inner = new ArrayList<>(points.length);
        for (int i = 1; i + 1 < points.length; i++) inner.add(points[i]);
        return inner;
    }

    /** @return the turn at b between the links a to b and b to c, in degrees; 0 for a zero-length link */
    public static double turnDegrees(Point2D a, Point2D b, Point2D c) {
        double ux = b.getX() - a.getX(), uz = b.getY() - a.getY();
        double vx = c.getX() - b.getX(), vz = c.getY() - b.getY();
        if ((ux == 0 && uz == 0) || (vx == 0 && vz == 0)) return 0;
        return Math.toDegrees(Math.abs(Math.atan2(ux * vz - uz * vx, ux * vx + uz * vz)));
    }

    // one refinement step: the new arc positions, or null when nothing can be refined any more
    private static double[] refine(double[] pos, Point2D[] points) {
        int links = pos.length - 1;
        // the curvature (radians per metre) each link must follow, 0 for a link left alone
        double[] need = new double[links];
        boolean any = false;
        for (int k = 1; k < links; k++) {
            double turn = turnDegrees(points[k - 1], points[k], points[k + 1]);
            if (turn < MAX_TURN_DEGREES) continue;
            double around = (pos[k + 1] - pos[k - 1]) / 2;
            if (around <= EPS) continue;
            double curvature = Math.toRadians(turn) / around;
            need[k - 1] = Math.max(need[k - 1], curvature);
            need[k] = Math.max(need[k], curvature);
            any = true;
        }
        if (!any) return null;

        List<Double> result = new ArrayList<>(pos.length * 2);
        boolean changed = false;
        int j = 0;
        while (j < links) {
            result.add(pos[j]);
            if (need[j] == 0) {
                j++;
                continue;
            }
            int first = j;
            while (j < links && need[j] > 0) j++;
            // a run of marked links, from node first to node j: respace its inside
            int count = j - first;
            double[] spacing = new double[count];
            double density = 0, tightest = Double.MAX_VALUE;
            for (int i = 0; i < count; i++) {
                double length = pos[first + i + 1] - pos[first + i];
                spacing[i] = Math.max(MIN_SPACING, Math.min(length, TARGET_TURN_RADIANS / need[first + i]));
                density += length / spacing[i];
                tightest = Math.min(tightest, spacing[i]);
            }
            // as many links as the curvature asks for, none of them shorter than the minimum
            int pieces = (int) Math.min(Math.ceil(density - EPS), Math.floor(density * tightest / MIN_SPACING + EPS));
            if (pieces <= count) {
                for (int i = first + 1; i < j; i++) result.add(pos[i]);
                continue;
            }
            changed = true;
            int link = 0;
            double walked = 0; // density up to the start of the current link
            for (int p = 1; p < pieces; p++) {
                double target = density * p / pieces;
                double linkDensity = (pos[first + link + 1] - pos[first + link]) / spacing[link];
                while (walked + linkDensity < target && link < count - 1) {
                    walked += linkDensity;
                    link++;
                    linkDensity = (pos[first + link + 1] - pos[first + link]) / spacing[link];
                }
                result.add(pos[first + link] + (target - walked) * spacing[link]);
            }
        }
        result.add(pos[links]);
        if (!changed) return null;
        double[] next = new double[result.size()];
        for (int i = 0; i < next.length; i++) next[i] = result.get(i);
        return next;
    }

    // the path measured along its length: maps a distance from the start to the path parameter
    private static final class ArcLength {
        final Path path;
        final int samples;
        final double[] s;
        final double length;

        ArcLength(Path path, int samples) {
            this.path = path;
            this.samples = samples;
            this.s = new double[samples + 1];
            Point2D previous = path.at(0);
            for (int i = 1; i <= samples; i++) {
                Point2D p = path.at(i / (double) samples);
                s[i] = s[i - 1] + p.distance(previous);
                previous = p;
            }
            length = s[samples];
        }

        Point2D[] pointsAt(double[] distances) {
            Point2D[] points = new Point2D[distances.length];
            int i = 1;
            for (int k = 0; k < distances.length; k++) {
                double d = distances[k];
                if (k == 0) { points[k] = path.at(0); continue; }
                if (k == distances.length - 1) { points[k] = path.at(1); continue; }
                // distances only grow, so the search goes on from the previous sample
                while (i < samples && s[i] < d) i++;
                double piece = s[i] - s[i - 1];
                double f = piece <= 0 ? 0 : (d - s[i - 1]) / piece;
                points[k] = path.at((i - 1 + f) / samples);
            }
            return points;
        }
    }
}
