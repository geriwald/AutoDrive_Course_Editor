package AutoDriveEditor.GUI.Checks;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Live slow-down feedback for a curve being edited: the turn AutoDrive sees at each node of the
 * curve, and the corner speed it drives there. The curve and the existing links at its two ends
 * are put in a small network and measured with the same rule as the speed checks
 * ({@link NetworkChecks#turnAngles}, {@link NetworkChecks#cornerSpeedKmh}).
 */
public final class CurveTurns {

    private CurveTurns() {}

    /**
     * @param curve     the curve from its start node to its end node, every node in driving order
     * @param startIns  nodes with a link into the start node (arrivals)
     * @param startOuts nodes the start node links to (other ways on)
     * @param endIns    nodes with a link into the end node
     * @param endOuts   nodes the end node links to
     * @param twoWay    the curve is driven both ways
     * @return the turn at each curve node, in degrees, in the order of {@code curve}
     */
    public static double[] turns(List<? extends Point2D> curve, List<? extends Point2D> startIns, List<? extends Point2D> startOuts,
                                 List<? extends Point2D> endIns, List<? extends Point2D> endOuts, boolean twoWay) {
        return measure(curve, startIns, startOuts, endIns, endOuts, twoWay, false);
    }

    /**
     * The same network as {@link #turns}, measured like the speed view
     * ({@link NetworkChecks#sharpestTurnAngles}, as {@link NodeSpeeds}): each node, the end nodes
     * included, takes the sharpest turn it can be driven through once the curve is built.
     */
    public static double[] sharpestTurns(List<? extends Point2D> curve, List<? extends Point2D> startIns, List<? extends Point2D> startOuts,
                                         List<? extends Point2D> endIns, List<? extends Point2D> endOuts, boolean twoWay) {
        return measure(curve, startIns, startOuts, endIns, endOuts, twoWay, true);
    }

    private static double[] measure(List<? extends Point2D> curve, List<? extends Point2D> startIns, List<? extends Point2D> startOuts,
                                    List<? extends Point2D> endIns, List<? extends Point2D> endOuts, boolean twoWay, boolean sharpest) {
        int m = curve.size();
        if (m < 2) return new double[m];
        List<Point2D> points = new ArrayList<>(curve);
        List<int[]> links = new ArrayList<>();
        for (int i = 0; i + 1 < m; i++) {
            links.add(new int[]{i, i + 1});
            if (twoWay) links.add(new int[]{i + 1, i});
        }
        neighbours(points, links, m, startIns, 0, true);
        neighbours(points, links, m, startOuts, 0, false);
        neighbours(points, links, m, endIns, m - 1, true);
        neighbours(points, links, m, endOuts, m - 1, false);

        int n = points.size();
        double[] x = new double[n], z = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = points.get(i).getX();
            z[i] = points.get(i).getY();
        }
        int[] count = new int[n];
        for (int[] l : links) count[l[0]]++;
        int[][] out = new int[n][];
        for (int i = 0; i < n; i++) out[i] = new int[count[i]];
        int[] fill = new int[n];
        for (int[] l : links) out[l[0]][fill[l[0]]++] = l[1];

        NetworkSnapshot snapshot = NetworkSnapshot.ofPoints(x, z, out);
        double[] all = sharpest ? NetworkChecks.sharpestTurnAngles(snapshot) : NetworkChecks.turnAngles(snapshot);
        double[] turns = new double[m];
        System.arraycopy(all, 0, turns, 0, m);
        return turns;
    }

    // A two-way neighbour comes in both as an arrival and as a way on: it must be one node, or going
    // straight back to it would count as a 180 degree way on (a road ending at the curve end).
    // The same goes for a neighbour that is the curve's other end node, or a neighbour of both ends.
    private static void neighbours(List<Point2D> points, List<int[]> links, int curveSize, List<? extends Point2D> others, int node, boolean into) {
        for (Point2D p : others) {
            int k = junctionIndex(points, curveSize, p);
            if (k < 0) {
                k = points.size();
                points.add(p);
            }
            if (k == node) continue;
            int[] link = into ? new int[]{k, node} : new int[]{node, k};
            if (!hasLink(links, link)) links.add(link);
        }
    }

    // only the curve's end nodes and the neighbours are junction nodes: inner curve nodes are new
    private static int junctionIndex(List<Point2D> points, int curveSize, Point2D p) {
        if (points.get(0).equals(p)) return 0;
        if (points.get(curveSize - 1).equals(p)) return curveSize - 1;
        for (int i = curveSize; i < points.size(); i++) if (points.get(i).equals(p)) return i;
        return -1;
    }

    private static boolean hasLink(List<int[]> links, int[] link) {
        for (int[] l : links) if (l[0] == link[0] && l[1] == link[1]) return true;
        return false;
    }

    /** @return AutoDrive's corner speed at each node, infinite where it does not slow down */
    public static double[] speeds(double[] turns) {
        double[] speeds = new double[turns.length];
        for (int i = 0; i < turns.length; i++) speeds[i] = NetworkChecks.cornerSpeedKmh(turns[i]);
        return speeds;
    }

    /** @return the index of the sharpest turn that slows AutoDrive down, or -1 when none does */
    public static int slowestIndex(double[] turns) {
        int slowest = -1;
        for (int i = 0; i < turns.length; i++) {
            if (NetworkChecks.cornerSpeedKmh(turns[i]) == Double.POSITIVE_INFINITY) continue;
            if (slowest < 0 || turns[i] > turns[slowest]) slowest = i;
        }
        return slowest;
    }

    /** How hard AutoDrive brakes at a node: the colour of its ring on the map. */
    public enum Band {
        /** under 5 degrees: no ring */
        NONE,
        /** 5 to 30 degrees, 60 down to 12 km/h: yellow */
        SLOWER,
        /** 30 to 50 degrees, 12 km/h: orange */
        SLOW,
        /** 50 degrees or more, 3 km/h: red */
        CRAWL
    }

    public static Band band(double speedKmh) {
        if (speedKmh == Double.POSITIVE_INFINITY) return Band.NONE;
        if (speedKmh <= 3) return Band.CRAWL;
        if (speedKmh <= 12) return Band.SLOW;
        return Band.SLOWER;
    }
}
