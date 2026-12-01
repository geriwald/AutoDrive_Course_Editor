package AutoDriveEditor.RoadNetwork;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Inserts a node on an existing connection.
 * <p>
 * AutoDrive stores a connection as list entries: {@code out[A] ∋ B} is a link
 * from A to B, and {@code incoming[B] ∋ A} marks it as a normal one-way link.
 * Without the incoming entry the link is a reverse one; a dual connection is a
 * one-way link in each direction. Priority is not part of the link: it is the
 * flag of the start node. Splitting A-B through N replaces every link
 * direction on its own, so each half keeps the type of the original, and the
 * replaced entries keep their position in the lists.
 */
public final class ConnectionSplitter {

    private ConnectionSplitter() {}

    /** A click projected on a connection segment between {@link #start} and {@link #end}. */
    public static final class Hit {
        public final MapNode start;
        public final MapNode end;
        /** Fraction of the way from start to end, strictly between 0 and 1. */
        public final double t;
        public final double x;
        public final double z;
        /** World distance from the click to the segment. */
        public final double distance;

        Hit(MapNode start, MapNode end, double t, double distance) {
            this.start = start;
            this.end = end;
            this.t = t;
            this.x = start.x + t * (end.x - start.x);
            this.z = start.z + t * (end.z - start.z);
            this.distance = distance;
        }

        /** Height of the connection at the hit, interpolated between its two nodes. */
        public double y() { return start.y + t * (end.y - start.y); }
    }

    /** The point at a fraction of the way along the link from start to end, strictly between its nodes. */
    public static Hit hitAt(MapNode start, MapNode end, double t) {
        return new Hit(start, end, t, 0);
    }

    /**
     * Returns the connection segment closest to the world position, or null if
     * none is within the tolerance. Only points strictly between the two nodes
     * count, so a click beyond a node never hits.
     */
    public static Hit findClosest(Collection<MapNode> nodes, double worldX, double worldZ, double tolerance) {
        Hit best = null;
        for (MapNode start : nodes) {
            for (MapNode end : start.outgoing) {
                double dx = end.x - start.x;
                double dz = end.z - start.z;
                double lengthSq = dx * dx + dz * dz;
                if (lengthSq == 0) continue;
                double t = ((worldX - start.x) * dx + (worldZ - start.z) * dz) / lengthSq;
                if (t <= 0 || t >= 1) continue;
                double px = start.x + t * dx - worldX;
                double pz = start.z + t * dz - worldZ;
                double distance = Math.sqrt(px * px + pz * pz);
                if (distance <= tolerance && (best == null || distance < best.distance)) {
                    best = new Hit(start, end, t, distance);
                }
            }
        }
        return best;
    }

    /**
     * The point where the line through (px, pz) with direction (dx, dz) crosses the
     * segment of the hit, as a hit on the same connection; null when the line is
     * parallel or crosses outside the segment or on one of its nodes. Used to keep
     * a snapped node on the connection.
     */
    public static Hit intersect(Hit hit, double px, double pz, double dx, double dz) {
        double sx = hit.end.x - hit.start.x;
        double sz = hit.end.z - hit.start.z;
        double denominator = sx * dz - sz * dx;
        if (Math.abs(denominator) < 1e-12) return null;
        double t = ((px - hit.start.x) * dz - (pz - hit.start.z) * dx) / denominator;
        if (t <= 0 || t >= 1) return null;
        return new Hit(hit.start, hit.end, t, hit.distance);
    }

    /**
     * The connection a click at the world position would split, or null: a click on a
     * node never splits, otherwise the closest connection within the tolerance.
     */
    public static Hit splitTarget(Collection<MapNode> nodes, double worldX, double worldZ, double tolerance, boolean pointerOnNode) {
        return pointerOnNode ? null : findClosest(nodes, worldX, worldZ, tolerance);
    }

    /**
     * Replaces every link between a and b with the same link through n.
     * n is expected to have no connections yet.
     *
     * @return the change, to undo or redo it
     */
    public static Split split(MapNode a, MapNode b, MapNode n) {
        Split split = new Split(a, b, n);
        splitDirection(a, b, n);
        splitDirection(b, a, n);
        split.captureAfter();
        return split;
    }

    // from -> to becomes from -> n -> to, keeping the incoming entries (normal link) or their absence (reverse link)
    private static void splitDirection(MapNode from, MapNode to, MapNode n) {
        int outIndex = from.outgoing.indexOf(to);
        if (outIndex < 0) return;
        from.outgoing.set(outIndex, n);
        n.outgoing.add(to);
        int inIndex = to.incoming.indexOf(from);
        if (inIndex >= 0) {
            to.incoming.set(inIndex, n);
            n.incoming.add(from);
        }
    }

    /** The connection lists of the three nodes before and after a split. */
    public static final class Split {
        private final Map<MapNode, List<MapNode>[]> before = new LinkedHashMap<>();
        private final Map<MapNode, List<MapNode>[]> after = new LinkedHashMap<>();

        Split(MapNode a, MapNode b, MapNode n) {
            for (MapNode node : List.of(a, b, n)) before.put(node, copy(node));
        }

        private void captureAfter() {
            for (MapNode node : before.keySet()) after.put(node, copy(node));
        }

        @SuppressWarnings("unchecked")
        private static List<MapNode>[] copy(MapNode node) {
            return new List[]{new ArrayList<>(node.incoming), new ArrayList<>(node.outgoing)};
        }

        private static void apply(Map<MapNode, List<MapNode>[]> state) {
            for (Map.Entry<MapNode, List<MapNode>[]> entry : state.entrySet()) {
                MapNode node = entry.getKey();
                node.incoming.clear();
                node.incoming.addAll(entry.getValue()[0]);
                node.outgoing.clear();
                node.outgoing.addAll(entry.getValue()[1]);
            }
        }

        /** The two nodes of the connection that was split. */
        public List<MapNode> getEnds() { return new ArrayList<>(before.keySet()).subList(0, 2); }

        public void undo() { apply(before); }

        public void redo() { apply(after); }
    }
}
