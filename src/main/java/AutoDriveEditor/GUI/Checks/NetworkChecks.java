package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleBiFunction;

/** The checks themselves: pure functions of a snapshot, safe to run off the EDT. */
public final class NetworkChecks {

    /** Above this the heightmap scale is a broken estimate (issue #112 gave Integer.MAX_VALUE). */
    public static final double MAX_PLAUSIBLE_SCALE = 64;

    private NetworkChecks() {}

    public static CheckResult heightmap(boolean present, String type, int width, int height) {
        if (!present) return new CheckResult(CheckStatus.ERROR, "checks_heightmap_missing", null);
        return new CheckResult(CheckStatus.OK, "checks_heightmap_ok", null, type, width, height);
    }

    public static CheckResult heightmapScale(boolean heightmapPresent, double scale) {
        if (!heightmapPresent) return new CheckResult(CheckStatus.NOT_APPLICABLE, "checks_scale_no_heightmap", null);
        if (!isScalePlausible(scale)) {
            return new CheckResult(CheckStatus.ERROR, "checks_scale_broken", null, formatScale(scale));
        }
        if (scale == 1) return new CheckResult(CheckStatus.OK, "checks_scale_ok", null, formatScale(scale));
        return new CheckResult(CheckStatus.WARNING, "checks_scale_legacy", null, formatScale(scale));
    }

    public static boolean isScalePlausible(double scale) {
        return Double.isFinite(scale) && scale >= 1 && scale <= MAX_PLAUSIBLE_SCALE;
    }

    private static String formatScale(double scale) {
        if (!Double.isFinite(scale)) return String.valueOf(scale);
        return scale == Math.rint(scale) && Math.abs(scale) < 1e15 ? String.valueOf((long) scale) : String.valueOf(scale);
    }

    /**
     * Nodes whose height the "Fix" action would change, with the rule of
     * {@link NodeHeightFix#isNodeHeightInvalid}. Arguments: total, Y = -1, other Y &lt;= 0 or
     * not a number, more than the threshold under the terrain.
     */
    public static CheckResult nodeHeights(NetworkSnapshot s, ToDoubleBiFunction<Double, Double> terrain, boolean heightmapPresent) {
        if (!heightmapPresent) return new CheckResult(CheckStatus.NOT_APPLICABLE, "checks_heights_no_heightmap", null);
        List<MapNode> invalid = new ArrayList<>();
        int minusOne = 0, nonPositive = 0, buried = 0;
        for (int i = 0; i < s.size(); i++) {
            double y = s.y[i];
            double ground = terrain.applyAsDouble(s.x[i], s.z[i]);
            if (!NodeHeightFix.isNodeHeightInvalid(y, ground)) continue;
            invalid.add(s.nodes[i]);
            if (y == -1) minusOne++;
            else if (!Double.isFinite(y) || y <= 0) nonPositive++;
            else buried++;
        }
        if (invalid.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_heights_ok", null);
        return new CheckResult(CheckStatus.WARNING, invalid.size() == 1 ? "checks_heights_invalid_one" : "checks_heights_invalid", invalid, invalid.size(), minusOne, nonPositive, buried);
    }

    /**
     * Nodes that have another node within {@code distance} metres (3D), found with a grid of
     * cubes one distance wide, so each node is compared with the nodes of its 27 neighbouring
     * cubes only. Arguments: nodes, places (groups of nodes that touch each other).
     */
    public static CheckResult overlaps(NetworkSnapshot s, double distance) {
        int n = s.size();
        if (!(distance > 0)) return new CheckResult(CheckStatus.NOT_APPLICABLE, "checks_overlap_no_distance", null);
        long[] cx = new long[n], cy = new long[n], cz = new long[n];
        boolean[] usable = new boolean[n];
        Map<Long, List<Integer>> grid = new HashMap<>();
        for (int i = 0; i < n; i++) {
            if (!Double.isFinite(s.x[i]) || !Double.isFinite(s.y[i]) || !Double.isFinite(s.z[i])) continue;
            usable[i] = true;
            cx[i] = (long) Math.floor(s.x[i] / distance);
            cy[i] = (long) Math.floor(s.y[i] / distance);
            cz[i] = (long) Math.floor(s.z[i] / distance);
            grid.computeIfAbsent(key(cx[i], cy[i], cz[i]), k -> new ArrayList<>(2)).add(i);
        }
        double d2 = distance * distance;
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;
        boolean[] overlapping = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (!usable[i]) continue;
            for (long dx = -1; dx <= 1; dx++) for (long dy = -1; dy <= 1; dy++) for (long dz = -1; dz <= 1; dz++) {
                List<Integer> cell = grid.get(key(cx[i] + dx, cy[i] + dy, cz[i] + dz));
                if (cell == null) continue;
                for (int j : cell) {
                    // each pair once; different cells can share a key, the distance test settles it
                    if (j <= i) continue;
                    double ex = s.x[i] - s.x[j], ey = s.y[i] - s.y[j], ez = s.z[i] - s.z[j];
                    if (ex * ex + ey * ey + ez * ez <= d2) {
                        overlapping[i] = overlapping[j] = true;
                        union(parent, i, j);
                    }
                }
            }
        }
        List<MapNode> found = new ArrayList<>();
        int places = 0;
        for (int i = 0; i < n; i++) {
            if (!overlapping[i]) continue;
            found.add(s.nodes[i]);
            if (find(parent, i) == i) places++;
        }
        if (found.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_overlap_ok", null);
        return new CheckResult(CheckStatus.WARNING, places == 1 ? "checks_overlap_found_one" : "checks_overlap_found", found, found.size(), places);
    }

    private static long key(long x, long y, long z) {
        return x * 73856093L ^ y * 19349663L ^ z * 83492791L;
    }

    private static int find(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static void union(int[] parent, int a, int b) {
        int ra = find(parent, a), rb = find(parent, b);
        if (ra != rb) parent[Math.max(ra, rb)] = Math.min(ra, rb);
    }

    /**
     * Nodes beyond the map edge, the rule of the old "Centre Out-Of-Bounds Nodes" item: X outside
     * ±halfX or Z outside ±halfZ metres. Arguments: count, halfX, halfZ.
     */
    public static CheckResult outOfBounds(NetworkSnapshot s, int halfX, int halfZ) {
        List<MapNode> outside = new ArrayList<>();
        for (int i = 0; i < s.size(); i++) {
            if (s.x[i] > halfX || s.x[i] < -halfX || s.z[i] > halfZ || s.z[i] < -halfZ) outside.add(s.nodes[i]);
        }
        if (outside.isEmpty()) return new CheckResult(CheckStatus.OK, "checks_bounds_ok", null, halfX, halfZ);
        return new CheckResult(CheckStatus.ERROR, outside.size() == 1 ? "checks_bounds_found_one" : "checks_bounds_found", outside, outside.size(), halfX, halfZ);
    }
}
