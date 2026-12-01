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
 *   <li>the path's local radius gives a target spacing at every point, the length of a link that
 *       turns a little under the limit there, kept between {@link #MIN_SPACING} and the maximum
 *       spacing (the Tool panel slider), and graded so that a link is at most about
 *       {@code 1 + GRADING} times its neighbour; the nodes are placed along the path at that
 *       spacing, so only the bends are dense;</li>
 *   <li>as a safety net, every node whose turn still reaches the limit ({@link #MAX_TURN_DEGREES} by default) marks its
 *       two links; each run of marked links is respaced on the curve, more densely where the
 *       measured curvature is higher, until no turn reaches the limit or a link would get shorter
 *       than {@link #MIN_SPACING}.</li>
 * </ol>
 * The nodes are placed by arc length and always evaluated on the path itself (its parameter, not
 * a chord). Pure geometry in world coordinates (x, z), so it can be unit tested.
 */
public final class AdaptiveSpacing {

    /** AutoDrive's corner speed limit starts at this turn between consecutive links. */
    public static final double MAX_TURN_DEGREES = 5.0;
    // the placement aims a little under the turn limit, so a node does not land on it
    /** The shortest link the refinement makes, as AutoDrive's own recorder does in sharp turns. */
    public static final double MIN_SPACING = 0.25;

    private static final double TARGET_MARGIN = 0.9;
    /** Straight pieces used to measure the path's length, unless the caller asks for more. */
    public static final int DEFAULT_SAMPLES = 1024;
    // the target spacing grows by at most this many metres per metre of path: neighbour links
    // differ by about 50 % at most, no jump from a dense bend to a long straight link
    private static final double GRADING = 0.5;
    private static final double CURVED_MAX_MARGIN = 0.999;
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
        return intermediates(path, maxSpacing, minSegments, samples, MAX_TURN_DEGREES);
    }

    /**
     * As {@link #intermediates(Path, double, int, int)}, keeping every turn under
     * {@code maxTurnDegrees} instead of {@link #MAX_TURN_DEGREES}: a wider turn for a lower target
     * speed ({@link AutoDriveEditor.Classes.Util_Classes.TargetSpeed}) needs fewer nodes.
     */
    public static List<Point2D> intermediates(Path path, double maxSpacing, int minSegments, int samples, double maxTurnDegrees) {
        double targetTurn = Math.toRadians(maxTurnDegrees * TARGET_MARGIN);
        ArcLength arc = new ArcLength(path, Math.max(1, samples), targetTurn);
        double[] pos = arc.placeByCurvature(maxSpacing, minSegments);

        Point2D[] points = arc.pointsAt(pos);
        while (true) {
            double[] next = refine(pos, points, maxTurnDegrees, targetTurn);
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
    private static double[] refine(double[] pos, Point2D[] points, double maxTurnDegrees, double targetTurn) {
        int links = pos.length - 1;
        // the curvature (radians per metre) each link must follow, 0 for a link left alone
        double[] need = new double[links];
        boolean any = false;
        for (int k = 1; k < links; k++) {
            double turn = turnDegrees(points[k - 1], points[k], points[k + 1]);
            if (turn < maxTurnDegrees) continue;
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
                spacing[i] = Math.max(MIN_SPACING, Math.min(length, targetTurn / need[first + i]));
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
        final Point2D[] points;
        // the turn a link should make, a little under the limit, in radians
        final double targetTurn;
        final double length;

        ArcLength(Path path, int samples, double targetTurn) {
            this.path = path;
            this.targetTurn = targetTurn;
            this.samples = samples;
            this.s = new double[samples + 1];
            this.points = new Point2D[samples + 1];
            points[0] = path.at(0);
            for (int i = 1; i <= samples; i++) {
                points[i] = path.at(i / (double) samples);
                s[i] = s[i - 1] + points[i].distance(points[i - 1]);
            }
            length = s[samples];
        }
        /**
         * The node positions (distances from the start, both ends included), at the spacing the
         * local curvature asks for: dense in bends, up to the maximum on straight parts.
         */
        double[] placeByCurvature(double maxSpacing, int minSegments) {
            // curvature at every sample, in radians per metre
            double[] curvature = new double[samples + 1];
            for (int i = 1; i < samples; i++) {
                double around = (s[i + 1] - s[i - 1]) / 2;
                curvature[i] = around <= EPS ? 0 : Math.toRadians(turnDegrees(points[i - 1], points[i], points[i + 1])) / around;
            }
            curvature[0] = curvature[1];
            curvature[samples] = curvature[samples - 1];
            curvature = averagedOverALink(curvature, maxSpacing);

            // the shortest target is raised just enough that the even fit below keeps every link at the minimum or more
            double lowest = MIN_SPACING;
            double[] density = null;
            int links = 0;
            for (int attempt = 0; attempt < 4; attempt++) {
                double[] spacing = targetSpacing(curvature, lowest, maxSpacing);
                density = new double[samples + 1]; // links needed from the start to each sample
                for (int i = 1; i <= samples; i++) density[i] = density[i - 1] + (s[i] - s[i - 1]) * (1 / spacing[i - 1] + 1 / spacing[i]) / 2;
                double total = density[samples];
                links = Math.max(minSegments, Math.max(1, (int) Math.ceil(total - EPS)));
                double fit = total / links; // every link is the target spacing times this, at most 1
                double shortest = Double.MAX_VALUE;
                for (double v : spacing) shortest = Math.min(shortest, v);
                if (shortest > lowest + EPS || lowest * fit >= MIN_SPACING - EPS || total <= EPS) break;
                lowest = MIN_SPACING / fit;
            }

            double[] pos = new double[links + 1];
            double total = density[samples];
            int i = 1;
            for (int k = 1; k < links; k++) {
                double target = total * k / links;
                while (i < samples && density[i] < target) i++;
                double piece = density[i] - density[i - 1];
                double f = piece <= 0 ? 0 : (target - density[i - 1]) / piece;
                pos[k] = s[i - 1] + f * (s[i] - s[i - 1]);
            }
            pos[links] = length;
            if (total <= EPS) for (int k = 1; k < links; k++) pos[k] = length * k / links;
            return pos;
        }

        // A link turns by the bend along its own length, not by the curvature at one point: each
        // sample gets the mean curvature over a link of the spacing it asks for, centred on it.
        // On a spline through sparse nodes, whose curvature peaks at the nodes, this keeps a second
        // pass over the result close to the first.
        private double[] averagedOverALink(double[] curvature, double maxSpacing) {
            double[] turned = new double[samples + 1]; // radians turned from the start to each sample
            for (int i = 1; i <= samples; i++) turned[i] = turned[i - 1] + (s[i] - s[i - 1]) * (curvature[i - 1] + curvature[i]) / 2;
            double[] mean = new double[samples + 1];
            int lo = 0, hi = 0;
            for (int i = 0; i <= samples; i++) {
                double link = curvature[i] <= EPS ? maxSpacing : Math.max(MIN_SPACING, Math.min(maxSpacing, targetTurn / curvature[i]));
                double from = Math.max(0, s[i] - link / 2), to = Math.min(length, s[i] + link / 2);
                lo = Math.min(lo, i);
                while (lo > 0 && s[lo] > from) lo--;
                while (lo < i && s[lo + 1] <= from) lo++;
                hi = Math.max(hi, i);
                while (hi < samples && s[hi] < to) hi++;
                mean[i] = to - from <= EPS ? curvature[i] : (turned[hi] - turned[lo]) / (s[hi] - s[lo]);
            }
            return mean;
        }

        // the spacing that turns a little under the limit at each sample, clamped and graded
        private double[] targetSpacing(double[] curvature, double lowest, double maxSpacing) {
            double[] spacing = new double[samples + 1];
            for (int i = 0; i <= samples; i++) {
                // on a bend the arc table's small error could make a link a hair longer than the maximum
                double longest = curvature[i] <= EPS ? maxSpacing : maxSpacing * CURVED_MAX_MARGIN;
                double wanted = curvature[i] <= EPS ? maxSpacing : targetTurn / curvature[i];
                spacing[i] = Math.max(Math.min(lowest, longest), Math.min(longest, wanted));
            }
            for (int i = 1; i <= samples; i++) spacing[i] = Math.min(spacing[i], spacing[i - 1] + GRADING * (s[i] - s[i - 1]));
            for (int i = samples - 1; i >= 0; i--) spacing[i] = Math.min(spacing[i], spacing[i + 1] + GRADING * (s[i + 1] - s[i]));
            return spacing;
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
