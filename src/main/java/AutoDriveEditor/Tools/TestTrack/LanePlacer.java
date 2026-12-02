package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.Classes.Util_Classes.TargetSpeed;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Places the nodes of a test lane, start and end included.
 * <ul>
 *   <li>{@link Variant#DENSE}: what the editor draws today with its defaults, {@link AdaptiveSpacing}
 *       at Target speed {@link TargetSpeed#DEFAULT} and a 12 m maximum spacing (about 9 degrees
 *       per node on every arc, whatever its radius).</li>
 *   <li>{@link Variant#SAFE}: arcs cut into equal links at the radius-safe turn ({@link SafeSpacing});
 *       a node on every tangent point, so the first turn of an arc is half the arc's (gentle entry);
 *       straights graded from the arc's chord by {@link #GRADING} per link up to 12 m.</li>
 * </ul>
 * The first straight can instead take a fixed spacing (the braking lanes' sparse or dense approach).
 */
public final class LanePlacer {

    public enum Variant { DENSE, SAFE }

    public static final double MAX_SPACING = SafeSpacing.MAX_SPACING;
    /** On a safe lane, a straight link is at most this many times the link before it, from the arc outwards. */
    public static final double GRADING = 1.5;
    /** No node closer than this to a station. */
    public static final double STATION_CLEARANCE = 2;
    // a middle stretch of a graded straight shorter than this joins its neighbouring link
    private static final double MIN_MIDDLE = 2;

    private LanePlacer() {}

    public static List<Point2D> place(LaneShape shape, Variant variant) {
        return place(shape, variant, Double.NaN);
    }

    /** @param approachSpacing the fixed spacing of the first straight, or NaN for the variant's own */
    public static List<Point2D> place(LaneShape shape, Variant variant, double approachSpacing) {
        return place(shape, variant, approachSpacing, new double[0]);
    }

    /**
     * As {@link #place(LaneShape, Variant, double)} with a node at each of the arc lengths
     * {@code stations} too (where other roads join); a node the spacing would put closer than
     * {@link #STATION_CLEARANCE} to a station is left out.
     */
    public static List<Point2D> place(LaneShape shape, Variant variant, double approachSpacing, double[] stations) {
        if (variant == Variant.DENSE && Double.isNaN(approachSpacing) && stations.length == 0) return dense(shape);
        TreeSet<Double> at = new TreeSet<>();
        at.add(0.0);
        at.add(shape.length());
        List<LaneShape.Segment> segs = shape.segments();
        for (int i = 0; i < segs.size(); i++) {
            LaneShape.Segment s = segs.get(i);
            double o = shape.offset(i);
            at.add(o);
            if (s.isArc()) {
                int n = SafeSpacing.arcLinks(s.radius, Math.abs(s.sweepDegrees));
                for (int k = 1; k < n; k++) at.add(o + s.length * k / n);
            } else if (i == 0 && !Double.isNaN(approachSpacing)) {
                int n = Math.max(1, (int) Math.ceil(s.length / approachSpacing - 1e-9));
                for (int k = 1; k < n; k++) at.add(o + s.length * k / n);
            } else {
                double cs = i > 0 ? arcChord(segs.get(i - 1)) : Double.NaN;
                double ce = i + 1 < segs.size() ? arcChord(segs.get(i + 1)) : Double.NaN;
                for (double d : graded(s.length, cs, ce)) at.add(o + d);
            }
        }
        for (double st : stations) {
            at.removeIf(s -> Math.abs(s - st) < STATION_CLEARANCE && s > 0 && s < shape.length());
            at.add(st);
        }
        // a node left out next to a station may leave a link over the maximum: split it evenly
        List<Double> sorted = new ArrayList<>(at);
        for (int i = 0; i + 1 < sorted.size(); i++) {
            double a = sorted.get(i), b = sorted.get(i + 1);
            int n = (int) Math.ceil((b - a) / MAX_SPACING - 1e-9);
            for (int k = 1; k < n; k++) at.add(a + (b - a) * k / n);
        }
        List<Point2D> points = new ArrayList<>(at.size());
        Double last = null;
        for (double s : at) {
            if (last != null && s - last < 1e-6) continue;
            points.add(shape.poseAt(s).point());
            last = s;
        }
        return points;
    }

    private static List<Point2D> dense(LaneShape shape) {
        List<Point2D> points = new ArrayList<>();
        points.add(shape.poseAt(0).point());
        int samples = Math.max(AdaptiveSpacing.DEFAULT_SAMPLES, (int) Math.ceil(shape.length() * 8));
        points.addAll(AdaptiveSpacing.intermediates(shape.asPath(), MAX_SPACING, 1, samples, TargetSpeed.maxTurnDegrees(TargetSpeed.DEFAULT)));
        points.add(shape.poseAt(shape.length()).point());
        return points;
    }

    // the chord of a safe arc's links, NaN for a straight
    private static double arcChord(LaneShape.Segment s) {
        if (!s.isArc()) return Double.NaN;
        int n = SafeSpacing.arcLinks(s.radius, Math.abs(s.sweepDegrees));
        return SafeSpacing.chord(s.radius, Math.abs(s.sweepDegrees) / n);
    }

    /**
     * The interior node distances of a straight of the length: links growing by {@link #GRADING}
     * from each end that touches an arc (its chord given, else NaN), the middle at equal links of
     * at most {@link #MAX_SPACING}.
     */
    static List<Double> graded(double length, double chordStart, double chordEnd) {
        List<Double> lo = steps(chordStart), hi = steps(chordEnd);
        double sum = 0;
        for (double d : lo) sum += d;
        for (double d : hi) sum += d;
        List<Double> links = new ArrayList<>();
        if (sum > length) {
            int n = Math.max(1, (int) Math.ceil(length / MAX_SPACING - 1e-9));
            for (int k = 0; k < n; k++) links.add(length / n);
        } else {
            double middle = length - sum;
            links.addAll(lo);
            if (middle < MIN_MIDDLE && !(lo.isEmpty() && hi.isEmpty())) {
                if (!lo.isEmpty()) links.set(links.size() - 1, links.get(links.size() - 1) + middle);
                else hi.set(0, hi.get(0) + middle);
            } else {
                int n = Math.max(1, (int) Math.ceil(middle / MAX_SPACING - 1e-9));
                for (int k = 0; k < n; k++) links.add(middle / n);
            }
            for (int k = hi.size() - 1; k >= 0; k--) links.add(hi.get(k));
        }
        List<Double> at = new ArrayList<>();
        double s = 0;
        for (int k = 0; k + 1 < links.size(); k++) {
            s += links.get(k);
            at.add(s);
        }
        return at;
    }

    // the graded links next to an arc of the chord, nearest first, all under MAX_SPACING
    private static List<Double> steps(double chord) {
        List<Double> out = new ArrayList<>();
        if (Double.isNaN(chord)) return out;
        for (double d = chord * GRADING; d < MAX_SPACING; d *= GRADING) out.add(d);
        return out;
    }
}
