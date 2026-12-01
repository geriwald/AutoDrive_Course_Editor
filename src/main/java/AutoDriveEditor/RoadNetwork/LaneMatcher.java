package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.Classes.Curves.CatmullRom;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pairs two one-way lanes (spec 2026-12-01-merge-parallel-one-ways, 3.2): each lane becomes a
 * centripetal Catmull–Rom curve sampled densely by arc length, lane B is read backwards, and each
 * sample of A is matched with its closest point on B. The search only moves forward along B, so a
 * lane that comes near itself is never matched with the wrong stretch. The lanes pass when they are
 * opposite (within {@link #HEADING_DEGREES}) and parallel (within {@link #MAX_GAP}) over one matched
 * part, with tails of at most {@link #MAX_TAIL} at the ends. Pure geometry.
 */
public final class LaneMatcher {

    /** The widest distance between two lanes of one road. */
    public static final double MAX_GAP = 8;
    /** The longest stretch of one lane beyond the other at an end. */
    public static final double MAX_TAIL = 2 * MAX_GAP;
    /** A matched pair's headings (B read backwards) differ by less than this. */
    public static final double HEADING_DEGREES = 30;

    public static final String SAME_DIRECTION = "merge_lanes_refuse_same_direction";
    public static final String TOO_FAR = "merge_lanes_refuse_too_far";
    public static final String TAIL = "merge_lanes_refuse_tail";

    private LaneMatcher() {}

    /** A dense sampling of one lane's curve, with each sample's height and whether its old link lay on the ground. */
    public static final class Samples {
        final double[] x, z, y, cum;
        final boolean[] ground;

        Samples(double[] x, double[] z, double[] y, double[] cum, boolean[] ground) {
            this.x = x;
            this.z = z;
            this.y = y;
            this.cum = cum;
            this.ground = ground;
        }

        int size() { return x.length; }

        double length() { return cum[cum.length - 1]; }

        Point2D at(int i) { return new Point2D.Double(x[i], z[i]); }
    }

    /**
     * Samples the lane's curve: max(1024, 64 per link) samples, each with its height interpolated
     * along its old link, and flagged on the ground when both ends of that link lie on the terrain.
     */
    public static Samples sample(List<MapNode> lane, PathResampler.Terrain terrain) {
        int links = lane.size() - 1;
        int per = SpanSampler.samplesPerLink(links);
        int count = per * links + 1;
        List<Point2D> pts = new ArrayList<>(lane.size());
        for (MapNode n : lane) pts.add(new Point2D.Double(n.x, n.z));
        CatmullRom curve = new CatmullRom(pts, CatmullRom.reflect(pts.get(0), pts.get(1)),
                CatmullRom.reflect(pts.get(links), pts.get(links - 1)));
        double[] x = new double[count], z = new double[count], y = new double[count], cum = new double[count];
        boolean[] ground = new boolean[count];
        boolean[] on = new boolean[lane.size()];
        for (int k = 0; k < lane.size(); k++) on[k] = onGround(lane.get(k), terrain);
        for (int k = 0; k < links; k++) {
            for (int s = (k == 0 ? 0 : 1); s <= per; s++) {
                int i = k * per + s;
                Point2D q = curve.at(k, s / (double) per);
                x[i] = q.getX();
                z[i] = q.getY();
                if (i > 0) cum[i] = cum[i - 1] + Math.hypot(x[i] - x[i - 1], z[i] - z[i - 1]);
            }
        }
        for (int k = 0; k < links; k++) {
            int from = k * per, to = from + per;
            double c0 = cum[from], c1 = cum[to];
            MapNode a = lane.get(k), b = lane.get(k + 1);
            for (int i = from; i <= to; i++) {
                double f = c1 > c0 ? (cum[i] - c0) / (c1 - c0) : 0;
                y[i] = a.y + f * (b.y - a.y);
                ground[i] = on[k] && on[k + 1];
            }
        }
        return new Samples(x, z, y, cum, ground);
    }

    private static boolean onGround(MapNode n, PathResampler.Terrain terrain) {
        if (terrain == null) return false;
        double g = terrain.heightAt(n.x, n.z);
        return !Double.isNaN(g) && Math.abs(n.y - g) <= PathResampler.GROUND_TOLERANCE;
    }

    /** The matched part, or why the lanes do not pair. */
    public static final class Match {
        /** Null when the lanes pair. */
        public final String refusalKey;
        /** For a refusal: the measured gap and the length it holds over, or the tail's lane (1 or 2) and length. */
        public final double gap, length;
        public final int lane;
        /** The matched part, in A's order: each pair's point on A and its foot on B (B read backwards). */
        final List<double[]> pairs;
        final List<boolean[]> grounds;

        private Match(String refusalKey, double gap, double length, int lane, List<double[]> pairs, List<boolean[]> grounds) {
            this.refusalKey = refusalKey;
            this.gap = gap;
            this.length = length;
            this.lane = lane;
            this.pairs = pairs;
            this.grounds = grounds;
        }

        static Match refuse(String key, double gap, double length, int lane) {
            return new Match(key, gap, length, lane, Collections.emptyList(), Collections.emptyList());
        }

        /** The midpoints of the matched pairs, each as {x, y, z}, y being the mean of the two lanes' heights. */
        public List<double[]> midpoints() {
            List<double[]> mids = new ArrayList<>(pairs.size());
            for (double[] p : pairs) mids.add(new double[]{(p[0] + p[3]) / 2, (p[1] + p[4]) / 2, (p[2] + p[5]) / 2});
            return mids;
        }

        /** True where both lanes lie on the ground at the pair. */
        public boolean onGround(int pair) { return grounds.get(pair)[0] && grounds.get(pair)[1]; }

        /** The distance between the two lanes at a pair. */
        public double width(int pair) {
            double[] p = pairs.get(pair);
            return Math.hypot(p[0] - p[3], p[2] - p[5]);
        }

        public int size() { return pairs.size(); }
    }

    /**
     * @param a lane A in its driving order
     * @param b lane B in its driving order (it is read backwards here)
     */
    public static Match match(List<MapNode> a, List<MapNode> b, PathResampler.Terrain terrain) {
        List<MapNode> rb = new ArrayList<>(b);
        Collections.reverse(rb);
        Samples sa = sample(a, terrain), sbr = sample(rb, terrain);
        Pairing opposite = pair(sa, sbr);
        if (opposite.good * 2 < sa.size()) {
            Pairing same = pair(sa, sample(b, terrain));
            if (same.good * 2 >= sa.size()) return Match.refuse(SAME_DIRECTION, 0, 0, 0);
        }
        // the matched part: the longest run of good pairs; what lies beyond it is a tail
        int first = -1, last = -1;
        for (int i = 0; i < sa.size(); ) {
            if (!opposite.ok[i]) { i++; continue; }
            int j = i;
            while (j + 1 < sa.size() && opposite.ok[j + 1]) j++;
            if (first < 0 || sa.cum[j] - sa.cum[i] > sa.cum[last] - sa.cum[first]) {
                first = i;
                last = j;
            }
            i = j + 1;
        }
        if (first < 0) return Match.refuse(TOO_FAR, maxOf(opposite.dist, 0, sa.size() - 1), sa.length(), 0);
        double headA = sa.cum[first], tailA = sa.length() - sa.cum[last];
        double headB = opposite.footCum[first], tailB = sbr.length() - opposite.footCum[last];
        // B is read backwards: its head here is where it arrives
        double worstA = Math.max(headA, tailA), worstB = Math.max(headB, tailB);
        if (worstA > MAX_TAIL || worstB > MAX_TAIL) {
            // good pairs beyond the matched part: the lanes part in between, rather than one running on
            int before = -1, after = -1;
            for (int i = first - 1; i >= 0 && before < 0; i--) if (opposite.ok[i]) before = i;
            for (int i = last + 1; i < sa.size() && after < 0; i++) if (opposite.ok[i]) after = i;
            if (before >= 0 || after >= 0) {
                int from = after >= 0 ? last + 1 : before + 1, to = after >= 0 ? after - 1 : first - 1;
                return Match.refuse(TOO_FAR, maxOf(opposite.dist, from, to), sa.cum[to + 1] - sa.cum[from - 1], 0);
            }
            return worstA >= worstB ? Match.refuse(TAIL, 0, worstA, 1) : Match.refuse(TAIL, 0, worstB, 2);
        }
        List<double[]> pairs = new ArrayList<>(last - first + 1);
        List<boolean[]> grounds = new ArrayList<>(last - first + 1);
        for (int i = first; i <= last; i++) {
            pairs.add(new double[]{sa.x[i], sa.y[i], sa.z[i], opposite.fx[i], opposite.fy[i], opposite.fz[i]});
            grounds.add(new boolean[]{sa.ground[i], opposite.fGround[i]});
        }
        return new Match(null, 0, 0, 0, pairs, grounds);
    }

    private static double maxOf(double[] values, int from, int to) {
        double m = 0;
        for (int i = from; i <= to; i++) m = Math.max(m, values[i]);
        return m;
    }

    /** Each sample of A with its foot on B, found by a search that only moves forward along B. */
    private static final class Pairing {
        final double[] fx, fy, fz, footCum, dist;
        final boolean[] ok, fGround;
        int good;

        Pairing(int n) {
            fx = new double[n];
            fy = new double[n];
            fz = new double[n];
            footCum = new double[n];
            dist = new double[n];
            ok = new boolean[n];
            fGround = new boolean[n];
        }
    }

    private static Pairing pair(Samples a, Samples b) {
        int n = a.size(), m = b.size();
        Pairing p = new Pairing(n);
        double cos = Math.cos(Math.toRadians(HEADING_DEGREES));
        int j = 0;
        for (int i = 0; i < n; i++) {
            int from = j, to;
            if (i == 0) {
                from = 0;
                to = m - 2;
            } else {
                double reach = b.cum[j] + (a.cum[i] - a.cum[i - 1]) + 2 * MAX_GAP + 1;
                to = j;
                while (to < m - 2 && b.cum[to + 1] <= reach) to++;
            }
            double best = Double.MAX_VALUE, bestT = 0;
            int bestJ = from;
            for (int s = from; s <= to; s++) {
                double t = project(a.x[i], a.z[i], b.x[s], b.z[s], b.x[s + 1], b.z[s + 1]);
                double qx = b.x[s] + t * (b.x[s + 1] - b.x[s]), qz = b.z[s] + t * (b.z[s + 1] - b.z[s]);
                double d = Math.hypot(a.x[i] - qx, a.z[i] - qz);
                if (d < best - 1e-12) {
                    best = d;
                    bestJ = s;
                    bestT = t;
                }
            }
            j = bestJ;
            int s = bestJ;
            double t = bestT;
            p.fx[i] = b.x[s] + t * (b.x[s + 1] - b.x[s]);
            p.fz[i] = b.z[s] + t * (b.z[s + 1] - b.z[s]);
            p.fy[i] = b.y[s] + t * (b.y[s + 1] - b.y[s]);
            p.fGround[i] = b.ground[s] && b.ground[s + 1];
            p.footCum[i] = b.cum[s] + t * (b.cum[s + 1] - b.cum[s]);
            p.dist[i] = best;
            boolean clamped = (s == 0 && t <= 0) || (s == m - 2 && t >= 1);
            int i0 = Math.max(0, i - 1), i1 = Math.min(n - 1, i + 1);
            double ax = a.x[i1] - a.x[i0], az = a.z[i1] - a.z[i0], bx = b.x[s + 1] - b.x[s], bz = b.z[s + 1] - b.z[s];
            double la = Math.hypot(ax, az), lb = Math.hypot(bx, bz);
            boolean heading = la > 0 && lb > 0 && (ax * bx + az * bz) / (la * lb) >= cos;
            p.ok[i] = !clamped && heading && best <= MAX_GAP;
            if (p.ok[i]) p.good++;
        }
        return p;
    }

    // the position of the foot of (px, pz) on the segment, from 0 to 1
    private static double project(double px, double pz, double x0, double z0, double x1, double z1) {
        double dx = x1 - x0, dz = z1 - z0, len2 = dx * dx + dz * dz;
        if (len2 == 0) return 0;
        return Math.max(0, Math.min(1, ((px - x0) * dx + (pz - z0) * dz) / len2));
    }
}
