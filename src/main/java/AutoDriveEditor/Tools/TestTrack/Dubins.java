package AutoDriveEditor.Tools.TestTrack;

/**
 * The shortest path of arcs of one radius and straights between two poses (Dubins, 1957): one
 * of LSL, RSR, LSR, RSL, RLR, LRL. Frame of {@link LaneShape}: x east, y north, a right turn
 * clockwise. Each candidate is built and kept only when it ends on the target pose, so a slip
 * in a closed-form word cannot produce a wrong road.
 */
public final class Dubins {

    private static final double TWO_PI = 2 * Math.PI;

    private Dubins() {}

    /** The shortest path, or null when none reaches the target (never for distinct poses). */
    public static LaneShape path(double x0, double y0, double hx0, double hy0, double x1, double y1, double hx1, double hy1, double r) {
        double dx = (x1 - x0) / r, dy = (y1 - y0) / r;
        double d = Math.hypot(dx, dy), phi = Math.atan2(dy, dx);
        double a = mod(Math.atan2(hy0, hx0) - phi), b = mod(Math.atan2(hy1, hx1) - phi);
        double sa = Math.sin(a), sb = Math.sin(b), ca = Math.cos(a), cb = Math.cos(b), cab = Math.cos(a - b);
        LaneShape best = null;
        double bestLength = Double.POSITIVE_INFINITY;
        for (int w = 0; w < 6; w++) {
            double[] tpq = word(w, d, a, b, sa, sb, ca, cb, cab);
            if (tpq == null) continue;
            LaneShape s = new LaneShape(x0, y0, hx0, hy0);
            String turns = WORDS[w];
            add(s, turns.charAt(0), tpq[0], r);
            if (turns.charAt(1) == 'S') s.straight(tpq[1] * r);
            else add(s, turns.charAt(1), tpq[1], r);
            add(s, turns.charAt(2), tpq[2], r);
            LaneShape.Pose e = s.end();
            boolean hits = Math.hypot(e.x - x1, e.y - y1) < 1e-6 * Math.max(1, r) && Math.hypot(e.hx - hx1, e.hy - hy1) < 1e-6;
            if (hits && s.length() < bestLength) {
                bestLength = s.length();
                best = s;
            }
        }
        return best;
    }

    private static final String[] WORDS = {"LSL", "RSR", "LSR", "RSL", "RLR", "LRL"};

    // an arc of the angle (radians, positive) turning left (counter-clockwise) or right
    private static void add(LaneShape s, char turn, double angle, double r) {
        if (angle < 1e-12) return;
        double deg = Math.toDegrees(angle);
        s.arc(r, turn == 'R' ? deg : -deg);
    }

    private static double[] word(int w, double d, double a, double b, double sa, double sb, double ca, double cb, double cab) {
        switch (w) {
            case 0: { // LSL
                double tmp = 2 + d * d - 2 * cab + 2 * d * (sa - sb);
                if (tmp < 0) return null;
                double th = Math.atan2(cb - ca, d + sa - sb);
                return new double[]{mod(-a + th), Math.sqrt(tmp), mod(b - th)};
            }
            case 1: { // RSR
                double tmp = 2 + d * d - 2 * cab + 2 * d * (sb - sa);
                if (tmp < 0) return null;
                double th = Math.atan2(ca - cb, d - sa + sb);
                return new double[]{mod(a - th), Math.sqrt(tmp), mod(-b + th)};
            }
            case 2: { // LSR
                double tmp = -2 + d * d + 2 * cab + 2 * d * (sa + sb);
                if (tmp < 0) return null;
                double p = Math.sqrt(tmp);
                double th = Math.atan2(-ca - cb, d + sa + sb) - Math.atan2(-2, p);
                return new double[]{mod(-a + th), p, mod(-mod(b) + th)};
            }
            case 3: { // RSL
                double tmp = -2 + d * d + 2 * cab - 2 * d * (sa + sb);
                if (tmp < 0) return null;
                double p = Math.sqrt(tmp);
                double th = Math.atan2(ca + cb, d - sa - sb) - Math.atan2(2, p);
                return new double[]{mod(a - th), p, mod(b - th)};
            }
            case 4: { // RLR
                double tmp = (6 - d * d + 2 * cab + 2 * d * (sa - sb)) / 8;
                if (Math.abs(tmp) > 1) return null;
                double p = mod(TWO_PI - Math.acos(tmp));
                double t = mod(a - Math.atan2(ca - cb, d - sa + sb) + p / 2);
                return new double[]{t, p, mod(a - b - t + p)};
            }
            default: { // LRL
                double tmp = (6 - d * d + 2 * cab + 2 * d * (sb - sa)) / 8;
                if (Math.abs(tmp) > 1) return null;
                double p = mod(TWO_PI - Math.acos(tmp));
                double t = mod(-a - Math.atan2(ca - cb, d + sa - sb) + p / 2);
                return new double[]{t, p, mod(b - a - t + p)};
            }
        }
    }

    private static double mod(double angle) {
        double m = angle % TWO_PI;
        return m < 0 ? m + TWO_PI : m;
    }
}
