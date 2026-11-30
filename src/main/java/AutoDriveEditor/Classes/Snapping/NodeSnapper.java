package AutoDriveEditor.Classes.Snapping;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Snaps a world position onto the existing road network ("snap to nodes").
 * <p>
 * The rules, in priority order:
 * <ol>
 *     <li><b>node</b>: within {@code tolerance} of a node, the position lands exactly on it;</li>
 *     <li><b>extension</b>: within {@code tolerance} of the straight extension of a connection,
 *     past its endpoint, when that endpoint is within {@link #EXTENSION_ENDPOINT_RANGE} of the
 *     position. The closest line wins;</li>
 *     <li><b>axis</b>: X (and independently Z) within {@code tolerance} of the X (Z) of a node
 *     within {@link #ALIGN_SEARCH_RADIUS} of the position.</li>
 * </ol>
 * Excluded nodes (the moving selection) are never targets, and connections that touch them are
 * never extended.
 * <p>
 * Nodes are bucketed into a square grid once, at construction, so a query only looks at the cells
 * around the position. Build one per gesture, or cache it until the network changes. The class has
 * no Swing dependency: the caller converts the screen radius into a world tolerance.
 *
 * @param <N> the node type
 */
public final class NodeSnapper<N> {

    /** Snap radius, in screen pixels. Callers turn it into world units with the current zoom. */
    public static final double SNAP_RADIUS_PX = 8.0;
    /** A connection is only extended when its endpoint is this close to the position, in metres. */
    public static final double EXTENSION_ENDPOINT_RANGE = 60.0;
    /** Only nodes this close to the position are considered for alignment, in metres. */
    public static final double ALIGN_SEARCH_RADIUS = 100.0;

    static final double CELL_SIZE = 50.0;

    public enum Kind { NONE, NODE, EXTENSION, AXIS }

    /** How to read the position and the connections of a node. */
    public interface Geometry<N> {
        double x(N node);
        double z(N node);
        /** Every node connected to this one, in either direction. */
        Iterable<N> neighbours(N node);
    }

    public static final class SnapResult<N> {
        public final Kind kind;
        /** The snapped position (the query position when nothing snapped). */
        public final double x, z;
        /** NODE: the node snapped onto. */
        public final N target;
        /** EXTENSION: the line runs from {@code lineFrom} through {@code lineTo} and beyond. */
        public final N lineFrom, lineTo;
        /** AXIS: the nodes whose X and Z were matched, or null. */
        public final N alignX, alignZ;
        public final boolean snappedX, snappedZ;

        private SnapResult(Kind kind, double x, double z, N target, N lineFrom, N lineTo,
                           N alignX, N alignZ, boolean snappedX, boolean snappedZ) {
            this.kind = kind;
            this.x = x;
            this.z = z;
            this.target = target;
            this.lineFrom = lineFrom;
            this.lineTo = lineTo;
            this.alignX = alignX;
            this.alignZ = alignZ;
            this.snappedX = snappedX;
            this.snappedZ = snappedZ;
        }

        static <N> SnapResult<N> none(double x, double z) {
            return new SnapResult<>(Kind.NONE, x, z, null, null, null, null, null, false, false);
        }
    }

    private final Geometry<N> geometry;
    private final Set<N> excluded;
    private final ArrayList<N> nodes = new ArrayList<>();
    private final double[] xs;
    private final double[] zs;
    private final Map<Long, int[]> cells = new HashMap<>();

    public NodeSnapper(Collection<N> network, Geometry<N> geometry, Set<N> excluded) {
        this.geometry = geometry;
        this.excluded = excluded;
        for (N node : network) {
            if (!excluded.contains(node)) nodes.add(node);
        }
        xs = new double[nodes.size()];
        zs = new double[nodes.size()];
        Map<Long, ArrayList<Integer>> building = new HashMap<>();
        for (int i = 0; i < nodes.size(); i++) {
            xs[i] = geometry.x(nodes.get(i));
            zs[i] = geometry.z(nodes.get(i));
            building.computeIfAbsent(key(cell(xs[i]), cell(zs[i])), k -> new ArrayList<>()).add(i);
        }
        building.forEach((k, list) -> {
            int[] ids = new int[list.size()];
            for (int i = 0; i < ids.length; i++) ids[i] = list.get(i);
            cells.put(k, ids);
        });
    }

    public int size() { return nodes.size(); }

    /** Full snap: node, then extension, then axis. */
    public SnapResult<N> snap(double x, double z, double tolerance, boolean bypass) {
        if (bypass || nodes.isEmpty()) return SnapResult.none(x, z);

        SnapResult<N> r = snapNode(x, z, tolerance);
        if (r != null) return r;
        r = snapExtension(x, z, tolerance);
        if (r != null) return r;
        return snapAxis(x, z, tolerance, true, true);
    }

    /** Axis snap only, restricted to the given axes (for moves locked to one axis). */
    public SnapResult<N> snapAxisOnly(double x, double z, double tolerance, boolean bypass, boolean allowX, boolean allowZ) {
        if (bypass || nodes.isEmpty()) return SnapResult.none(x, z);
        return snapAxis(x, z, tolerance, allowX, allowZ);
    }

    private SnapResult<N> snapNode(double x, double z, double tolerance) {
        int best = -1;
        double bestD2 = tolerance * tolerance;
        for (int i : near(x, z, tolerance)) {
            double dx = xs[i] - x, dz = zs[i] - z;
            double d2 = dx * dx + dz * dz;
            if (d2 <= bestD2) {
                bestD2 = d2;
                best = i;
            }
        }
        if (best < 0) return null;
        return new SnapResult<>(Kind.NODE, xs[best], zs[best], nodes.get(best), null, null, null, null, true, true);
    }

    private SnapResult<N> snapExtension(double x, double z, double tolerance) {
        double bestPerp = tolerance;
        double bestX = 0, bestZ = 0;
        N bestFrom = null, bestTo = null;
        double range2 = EXTENSION_ENDPOINT_RANGE * EXTENSION_ENDPOINT_RANGE;
        for (int i : near(x, z, EXTENSION_ENDPOINT_RANGE)) {
            double ex = xs[i], ez = zs[i];
            double vx = x - ex, vz = z - ez;
            if (vx * vx + vz * vz > range2) continue;
            N end = nodes.get(i);
            for (N from : geometry.neighbours(end)) {
                if (from == null || from == end || excluded.contains(from)) continue;
                double dx = ex - geometry.x(from), dz = ez - geometry.z(from);
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len < 1e-6) continue;
                dx /= len;
                dz /= len;
                double t = vx * dx + vz * dz;
                if (t <= 0) continue;
                double perp = Math.abs(vx * dz - vz * dx);
                if (perp <= bestPerp) {
                    bestPerp = perp;
                    bestX = ex + t * dx;
                    bestZ = ez + t * dz;
                    bestFrom = from;
                    bestTo = end;
                }
            }
        }
        if (bestTo == null) return null;
        return new SnapResult<>(Kind.EXTENSION, bestX, bestZ, null, bestFrom, bestTo, null, null, true, true);
    }

    private SnapResult<N> snapAxis(double x, double z, double tolerance, boolean allowX, boolean allowZ) {
        int bestX = -1, bestZ = -1;
        double bestDx = tolerance, bestDz = tolerance;
        double radius2 = ALIGN_SEARCH_RADIUS * ALIGN_SEARCH_RADIUS;
        for (int i : near(x, z, ALIGN_SEARCH_RADIUS)) {
            double dx = xs[i] - x, dz = zs[i] - z;
            if (dx * dx + dz * dz > radius2) continue;
            if (allowX && Math.abs(dx) <= bestDx && (bestX < 0 || Math.abs(dx) < bestDx || closer(i, bestX, x, z))) {
                bestDx = Math.abs(dx);
                bestX = i;
            }
            if (allowZ && Math.abs(dz) <= bestDz && (bestZ < 0 || Math.abs(dz) < bestDz || closer(i, bestZ, x, z))) {
                bestDz = Math.abs(dz);
                bestZ = i;
            }
        }
        if (bestX < 0 && bestZ < 0) return SnapResult.none(x, z);
        return new SnapResult<>(Kind.AXIS,
                bestX >= 0 ? xs[bestX] : x,
                bestZ >= 0 ? zs[bestZ] : z,
                null, null, null,
                bestX >= 0 ? nodes.get(bestX) : null,
                bestZ >= 0 ? nodes.get(bestZ) : null,
                bestX >= 0, bestZ >= 0);
    }

    // on a tie, prefer the node closer to the position: its guide is shorter
    private boolean closer(int a, int b, double x, double z) {
        double da = (xs[a] - x) * (xs[a] - x) + (zs[a] - z) * (zs[a] - z);
        double db = (xs[b] - x) * (xs[b] - x) + (zs[b] - z) * (zs[b] - z);
        return da < db;
    }

    // indices of the nodes in the cells overlapping the square of half side r around (x, z)
    private Iterable<Integer> near(double x, double z, double r) {
        ArrayList<Integer> out = new ArrayList<>();
        long cx0 = cell(x - r), cx1 = cell(x + r);
        long cz0 = cell(z - r), cz1 = cell(z + r);
        for (long cx = cx0; cx <= cx1; cx++) {
            for (long cz = cz0; cz <= cz1; cz++) {
                int[] ids = cells.get(key(cx, cz));
                if (ids != null) for (int id : ids) out.add(id);
            }
        }
        return out;
    }

    private static long cell(double v) { return (long) Math.floor(v / CELL_SIZE); }

    private static long key(long cx, long cz) { return (cx << 32) ^ (cz & 0xffffffffL); }
}
