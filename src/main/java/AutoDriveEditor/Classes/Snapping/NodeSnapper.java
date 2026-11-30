package AutoDriveEditor.Classes.Snapping;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Snaps a world position onto the existing road network ("snap to nodes").
 * <p>
 * The rules, in priority order:
 * <ol>
 *     <li><b>node</b>: within {@code tolerance} of a node, the position lands exactly on it;</li>
 *     <li><b>intersection</b>: within {@code tolerance} of the crossing of a line through two
 *     acquired nodes with another acquired line: a pair line, the X or Z axis of an acquired node, or
 *     the perpendicular to a pair line through the third acquired node, whose crossing is the
 *     orthogonal projection of that node onto the pair line;</li>
 *     <li><b>line</b>: within {@code tolerance} of the line through two acquired nodes, extended
 *     both ways;</li>
 *     <li><b>perpendicular</b>: within {@code tolerance} of the perpendicular to a pair line
 *     through another acquired node;</li>
 *     <li><b>acquired axis</b>: X (and independently Z) within {@code tolerance} of the X (Z) of an
 *     acquired node, however far;</li>
 *     <li><b>nearby geometry</b>: within {@code tolerance} of the straight extension of a
 *     connection, past its endpoint, when that endpoint is within {@link #EXTENSION_ENDPOINT_RANGE}
 *     of the position; or of the line through the two neighbours of the moving node (see
 *     {@link #setMovingNode}), which keeps it in line with them. The line whose nodes are
 *     nearest to the position wins;</li>
 *     <li><b>axis</b>: X (and independently Z) within half the {@code tolerance} of the X (Z) of a
 *     node within {@link #ALIGN_SEARCH_RADIUS} of the position, the nearest node first. Roads are
 *     rarely square to the map, so this rule is short range, tight, and can be turned off
 *     ({@link #setNearbyAxisAlignment}).</li>
 * </ol>
 * Acquired nodes are the references the user picked by hovering (see {@link HoverAcquirer}).
 * Excluded nodes (the moving selection) are never targets nor references, and connections that
 * touch them are never extended.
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
    public static final double EXTENSION_ENDPOINT_RANGE = 30.0;
    /** Only nodes this close to the position are considered for plain X/Z alignment, in metres. */
    public static final double ALIGN_SEARCH_RADIUS = 30.0;
    /** Plain X/Z alignment uses this fraction of the snap tolerance. */
    public static final double ALIGN_TOLERANCE_FACTOR = 0.5;

    static final double CELL_SIZE = 50.0;

    public enum Kind { NONE, NODE, INTERSECTION, LINE, PERPENDICULAR, EXTENSION, NEIGHBOURS, AXIS }

    /**
     * A guide line to draw: through {@code from} and {@code to} when {@code to} is set (a
     * connection extension or the line through two acquired nodes), otherwise from
     * {@code from} straight to the snapped position (an alignment). When {@code baseFrom} is
     * set, the guide is the perpendicular from {@code from} to the line through
     * {@code baseFrom} and {@code baseTo}.
     */
    public static final class Guide<N> {
        public final N from, to;
        public final N baseFrom, baseTo;

        Guide(N from, N to) {
            this(from, to, null, null);
        }

        Guide(N from, N to, N baseFrom, N baseTo) {
            this.from = from;
            this.to = to;
            this.baseFrom = baseFrom;
            this.baseTo = baseTo;
        }
    }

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
        /** True when the snap comes from acquired nodes. */
        public final boolean acquired;
        /** The guide lines to draw for this snap. */
        public final List<Guide<N>> guides;

        private SnapResult(Kind kind, double x, double z, N target, N lineFrom, N lineTo,
                           N alignX, N alignZ, boolean snappedX, boolean snappedZ) {
            this(kind, x, z, target, lineFrom, lineTo, alignX, alignZ, snappedX, snappedZ, false, defaultGuides(lineFrom, lineTo, alignX, alignZ));
        }

        private SnapResult(Kind kind, double x, double z, N target, N lineFrom, N lineTo,
                           N alignX, N alignZ, boolean snappedX, boolean snappedZ,
                           boolean acquired, List<Guide<N>> guides) {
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
            this.acquired = acquired;
            this.guides = guides;
        }

        private static <N> List<Guide<N>> defaultGuides(N lineFrom, N lineTo, N alignX, N alignZ) {
            List<Guide<N>> guides = new ArrayList<>(2);
            if (lineFrom != null) guides.add(new Guide<>(lineFrom, lineTo));
            if (alignX != null) guides.add(new Guide<>(alignX, null));
            if (alignZ != null && alignZ != alignX) guides.add(new Guide<>(alignZ, null));
            return guides;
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
    private boolean nearbyAxisAlignment = true;
    // pairs of neighbours of the moving node: the node can stay in line with them
    private final List<N[]> neighbourPairs = new ArrayList<>();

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

    /** Turns plain X/Z alignment with nearby nodes on or off. Acquired alignment is not affected. */
    public NodeSnapper<N> setNearbyAxisAlignment(boolean enabled) {
        nearbyAxisAlignment = enabled;
        return this;
    }

    /** The node being moved, whose neighbours give the line it can stay in line with. */
    @SuppressWarnings("unchecked")
    public NodeSnapper<N> setMovingNode(N node) {
        neighbourPairs.clear();
        if (node == null) return this;
        List<N> neighbours = new ArrayList<>();
        for (N n : geometry.neighbours(node)) {
            if (n != null && n != node && !excluded.contains(n) && !neighbours.contains(n)) neighbours.add(n);
        }
        for (int i = 0; i < neighbours.size(); i++) {
            for (int j = i + 1; j < neighbours.size(); j++) {
                neighbourPairs.add((N[]) new Object[]{neighbours.get(i), neighbours.get(j)});
            }
        }
        return this;
    }

    /** Full snap without acquired references: node, then extension, then axis. */
    public SnapResult<N> snap(double x, double z, double tolerance, boolean bypass) {
        return snap(x, z, tolerance, bypass, Collections.emptyList());
    }

    /** Full snap: node, acquired intersection, acquired line, acquired axis, extension, axis. */
    public SnapResult<N> snap(double x, double z, double tolerance, boolean bypass, List<N> acquired) {
        if (bypass) return SnapResult.none(x, z);
        List<N> refs = new ArrayList<>(acquired.size());
        for (N n : acquired) {
            if (n != null && !excluded.contains(n) && !refs.contains(n)) refs.add(n);
        }
        if (nodes.isEmpty() && refs.isEmpty()) return SnapResult.none(x, z);

        SnapResult<N> r = snapNode(x, z, tolerance);
        if (r != null) return r;
        if (!refs.isEmpty()) {
            List<Line<N>> lines = acquiredLines(refs);
            r = snapIntersection(x, z, tolerance, lines);
            if (r != null) return r;
            r = snapLine(x, z, tolerance, lines, LineType.PAIR, Kind.LINE);
            if (r != null) return r;
            r = snapLine(x, z, tolerance, lines, LineType.PERPENDICULAR, Kind.PERPENDICULAR);
            if (r != null) return r;
            r = snapAcquiredAxis(x, z, tolerance, refs);
            if (r != null) return r;
        }
        r = snapNearbyGeometry(x, z, tolerance);
        if (r != null) return r;
        return snapAxis(x, z, tolerance, true, true);
    }

    /** The node nearest to (x, z) within {@code tolerance}, moving nodes excepted, or null. */
    public N nodeNear(double x, double z, double tolerance) {
        SnapResult<N> r = snapNode(x, z, tolerance);
        return r != null ? r.target : null;
    }

    private enum LineType { AXIS, PAIR, PERPENDICULAR }

    // a line through (px, pz) along the unit vector (dx, dz)
    private static final class Line<N> {
        final double px, pz, dx, dz;
        final LineType type;
        final Guide<N> guide;

        Line(double px, double pz, double dx, double dz, LineType type, Guide<N> guide) {
            this.px = px;
            this.pz = pz;
            this.dx = dx;
            this.dz = dz;
            this.type = type;
            this.guide = guide;
        }
    }

    private List<Line<N>> acquiredLines(List<N> refs) {
        List<Line<N>> lines = new ArrayList<>();
        for (int i = 0; i < refs.size(); i++) {
            N a = refs.get(i);
            double ax = geometry.x(a), az = geometry.z(a);
            for (int j = i + 1; j < refs.size(); j++) {
                N b = refs.get(j);
                double dx = geometry.x(b) - ax, dz = geometry.z(b) - az;
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len < 1e-6) continue;
                lines.add(new Line<>(ax, az, dx / len, dz / len, LineType.PAIR, new Guide<>(a, b)));
            }
        }
        // the perpendicular to each pair line through each other acquired node, unless it lies on it
        int pairs = lines.size();
        for (int i = 0; i < pairs; i++) {
            Line<N> pair = lines.get(i);
            for (N p : refs) {
                if (p == pair.guide.from || p == pair.guide.to) continue;
                double px = geometry.x(p), pz = geometry.z(p);
                double offset = (px - pair.px) * pair.dz - (pz - pair.pz) * pair.dx;
                if (Math.abs(offset) < 1e-6) continue;
                lines.add(new Line<>(px, pz, -pair.dz, pair.dx, LineType.PERPENDICULAR,
                        new Guide<>(p, null, pair.guide.from, pair.guide.to)));
            }
        }
        for (N a : refs) {
            double ax = geometry.x(a), az = geometry.z(a);
            lines.add(new Line<>(ax, az, 0, 1, LineType.AXIS, new Guide<>(a, null)));
            lines.add(new Line<>(ax, az, 1, 0, LineType.AXIS, new Guide<>(a, null)));
        }
        return lines;
    }

    private SnapResult<N> snapIntersection(double x, double z, double tolerance, List<Line<N>> lines) {
        double bestD2 = tolerance * tolerance;
        double bestX = 0, bestZ = 0;
        Line<N> bestA = null, bestB = null;
        for (int i = 0; i < lines.size(); i++) {
            Line<N> a = lines.get(i);
            for (int j = i + 1; j < lines.size(); j++) {
                Line<N> b = lines.get(j);
                // two axis lines cross at an acquired-axis point, handled by the axis rule
                if (a.type == LineType.AXIS && b.type == LineType.AXIS) continue;
                double cross = a.dx * b.dz - a.dz * b.dx;
                if (Math.abs(cross) < 1e-9) continue;
                double t = ((b.px - a.px) * b.dz - (b.pz - a.pz) * b.dx) / cross;
                double ix = a.px + t * a.dx, iz = a.pz + t * a.dz;
                double d2 = (ix - x) * (ix - x) + (iz - z) * (iz - z);
                if (d2 <= bestD2) {
                    bestD2 = d2;
                    bestX = ix;
                    bestZ = iz;
                    bestA = a;
                    bestB = b;
                }
            }
        }
        if (bestA == null) return null;
        List<Guide<N>> guides = new ArrayList<>(2);
        guides.add(bestA.guide);
        guides.add(bestB.guide);
        return new SnapResult<>(Kind.INTERSECTION, bestX, bestZ, null, null, null, null, null, true, true, true, guides);
    }

    private SnapResult<N> snapLine(double x, double z, double tolerance, List<Line<N>> lines, LineType type, Kind kind) {
        double bestPerp = tolerance;
        Line<N> best = null;
        for (Line<N> l : lines) {
            if (l.type != type) continue;
            double perp = Math.abs((x - l.px) * l.dz - (z - l.pz) * l.dx);
            if (perp <= bestPerp) {
                bestPerp = perp;
                best = l;
            }
        }
        if (best == null) return null;
        double t = (x - best.px) * best.dx + (z - best.pz) * best.dz;
        return new SnapResult<>(kind, best.px + t * best.dx, best.pz + t * best.dz, null,
                best.guide.from, best.guide.to, null, null, true, true, true, Collections.singletonList(best.guide));
    }

    private SnapResult<N> snapAcquiredAxis(double x, double z, double tolerance, List<N> refs) {
        N bestX = null, bestZ = null;
        double bestXd2 = Double.MAX_VALUE, bestZd2 = Double.MAX_VALUE;
        for (N n : refs) {
            double dx = geometry.x(n) - x, dz = geometry.z(n) - z;
            double d2 = dx * dx + dz * dz;
            if (Math.abs(dx) <= tolerance && d2 < bestXd2) {
                bestXd2 = d2;
                bestX = n;
            }
            if (Math.abs(dz) <= tolerance && d2 < bestZd2) {
                bestZd2 = d2;
                bestZ = n;
            }
        }
        if (bestX == null && bestZ == null) return null;
        return new SnapResult<>(Kind.AXIS,
                bestX != null ? geometry.x(bestX) : x,
                bestZ != null ? geometry.z(bestZ) : z,
                null, null, null, bestX, bestZ, bestX != null, bestZ != null,
                true, SnapResult.defaultGuides(null, null, bestX, bestZ));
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

    // extensions and the neighbour line, ranked by how near their nodes are to the position
    private SnapResult<N> snapNearbyGeometry(double x, double z, double tolerance) {
        double bestRank = Double.MAX_VALUE;
        double bestX = 0, bestZ = 0;
        N bestFrom = null, bestTo = null;
        Kind bestKind = null;
        for (N[] pair : neighbourPairs) {
            double ax = geometry.x(pair[0]), az = geometry.z(pair[0]);
            double bx = geometry.x(pair[1]), bz = geometry.z(pair[1]);
            double dx = bx - ax, dz = bz - az;
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len < 1e-6) continue;
            dx /= len;
            dz /= len;
            double perp = Math.abs((x - ax) * dz - (z - az) * dx);
            if (perp > tolerance) continue;
            double rank = Math.min((ax - x) * (ax - x) + (az - z) * (az - z), (bx - x) * (bx - x) + (bz - z) * (bz - z));
            if (rank < bestRank) {
                double t = (x - ax) * dx + (z - az) * dz;
                bestRank = rank;
                bestX = ax + t * dx;
                bestZ = az + t * dz;
                bestFrom = pair[0];
                bestTo = pair[1];
                bestKind = Kind.NEIGHBOURS;
            }
        }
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
                if (perp > tolerance) continue;
                double rank = vx * vx + vz * vz;
                if (rank < bestRank) {
                    bestRank = rank;
                    bestX = ex + t * dx;
                    bestZ = ez + t * dz;
                    bestFrom = from;
                    bestTo = end;
                    bestKind = Kind.EXTENSION;
                }
            }
        }
        if (bestKind == null) return null;
        return new SnapResult<>(bestKind, bestX, bestZ, null, bestFrom, bestTo, null, null, true, true);
    }

    private SnapResult<N> snapAxis(double x, double z, double tolerance, boolean allowX, boolean allowZ) {
        if (!nearbyAxisAlignment) return SnapResult.none(x, z);
        tolerance *= ALIGN_TOLERANCE_FACTOR;
        // among the nodes aligned within tolerance, the one nearest to the position wins
        int bestX = -1, bestZ = -1;
        double bestXd2 = Double.MAX_VALUE, bestZd2 = Double.MAX_VALUE;
        double radius2 = ALIGN_SEARCH_RADIUS * ALIGN_SEARCH_RADIUS;
        for (int i : near(x, z, ALIGN_SEARCH_RADIUS)) {
            double dx = xs[i] - x, dz = zs[i] - z;
            double d2 = dx * dx + dz * dz;
            if (d2 > radius2) continue;
            if (allowX && Math.abs(dx) <= tolerance && d2 < bestXd2) {
                bestXd2 = d2;
                bestX = i;
            }
            if (allowZ && Math.abs(dz) <= tolerance && d2 < bestZd2) {
                bestZd2 = d2;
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
