package AutoDriveEditor.GUI.Buttons.Toolbar.Alignment;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static AutoDriveEditor.Classes.Util_Classes.MathUtils.limitDoubleToDecimalPlaces;

/**
 * Geometry of the "align on line" tool: moves the selected nodes onto the
 * straight segment joining the first and the last one. Kept free of any GUI
 * state so it can be unit tested.
 */
public final class LineAligner {

    /** Terrain height at a world X/Z position. A negative or non-finite value means "no heightmap". */
    public interface HeightLookup {
        double heightAt(double worldX, double worldZ);
    }

    /** Same contract as MapPanel.getYValueFromHeightMap() when no heightmap is loaded. */
    public static final HeightLookup NO_HEIGHTMAP = (x, z) -> -1;

    private LineAligner() {}

    /** One node's position before and after the alignment. */
    public static final class NodeMove {
        public final MapNode node;
        final double oldX, oldY, oldZ;
        final double newX, newY, newZ;

        NodeMove(MapNode node, double newX, double newY, double newZ) {
            this.node = node;
            this.oldX = node.x;
            this.oldY = node.y;
            this.oldZ = node.z;
            this.newX = newX;
            this.newY = newY;
            this.newZ = newZ;
        }

        void applyNew() {
            node.x = newX;
            node.y = newY;
            node.z = newZ;
        }

        void applyOld() {
            node.x = oldX;
            node.y = oldY;
            node.z = oldZ;
        }
    }

    /**
     * The two nodes that define the line. When the selection is a single open
     * chain (each node connected to at most two others in the selection, no
     * loop), they are the two ends of the chain, first one first. Otherwise
     * they are the two nodes farthest apart in X/Z. Returns null for fewer
     * than two nodes.
     */
    public static MapNode[] findEndpoints(List<MapNode> nodes) {
        if (nodes.size() < 2) return null;
        List<MapNode> chain = chainOrder(nodes);
        if (chain != null) return new MapNode[]{chain.get(0), chain.get(chain.size() - 1)};
        return farthestPair(nodes);
    }

    /**
     * Computes where each node between the endpoints goes: its orthogonal
     * projection on the segment in X/Z, clamped between the endpoints. For a
     * chain, the nodes also keep their chain order along the line. The height
     * is read from the heightmap at the new position when there is one, and
     * interpolated between the endpoints otherwise. The endpoints never move
     * and are not part of the result.
     */
    public static List<NodeMove> computeMoves(List<MapNode> nodes, HeightLookup heights) {
        if (nodes.size() < 3) return Collections.emptyList();
        List<MapNode> chain = chainOrder(nodes);
        MapNode[] ends = chain != null ? new MapNode[]{chain.get(0), chain.get(chain.size() - 1)} : farthestPair(nodes);
        MapNode start = ends[0];
        MapNode end = ends[1];

        double dx = end.x - start.x;
        double dz = end.z - start.z;
        double lengthSquared = dx * dx + dz * dz;
        if (lengthSquared < 1e-12) return Collections.emptyList();

        List<MapNode> ordered = chain != null ? chain : nodes;
        List<NodeMove> moves = new ArrayList<>();
        double previousT = 0;
        for (MapNode node : ordered) {
            if (node == start || node == end) continue;
            double t = ((node.x - start.x) * dx + (node.z - start.z) * dz) / lengthSquared;
            t = Math.max(0, Math.min(1, t));
            if (chain != null) {
                // a chain must not fold back on itself once it is straight
                t = Math.max(t, previousT);
                previousT = t;
            }
            double x = start.x + t * dx;
            double z = start.z + t * dz;
            double y = heights.heightAt(x, z);
            if (!(y >= 0) || Double.isInfinite(y)) {
                y = start.y + t * (end.y - start.y);
            }
            moves.add(new NodeMove(node, round(x), round(y), round(z)));
        }
        return moves;
    }

    /** The axis alignments (Align H, V, Z): each node takes one coordinate of the reference. */
    public enum Axis { X, Y, Z }

    /**
     * Moves every node onto the reference's {@code axis} coordinate; the reference itself and the
     * nodes already there are left out. Exact old positions are kept, so undo works whatever the value.
     */
    public static List<NodeMove> axisMoves(List<MapNode> nodes, Axis axis, MapNode reference) {
        List<NodeMove> moves = new ArrayList<>();
        for (MapNode node : nodes) {
            if (node == reference) continue;
            double x = axis == Axis.X ? reference.x : node.x;
            double y = axis == Axis.Y ? reference.y : node.y;
            double z = axis == Axis.Z ? reference.z : node.z;
            if (x != node.x || y != node.y || z != node.z) moves.add(new NodeMove(node, x, y, z));
        }
        return moves;
    }

    public static void apply(List<NodeMove> moves) {
        for (NodeMove move : moves) move.applyNew();
    }

    public static void revert(List<NodeMove> moves) {
        for (NodeMove move : moves) move.applyOld();
    }

    static double round(double value) {
        return limitDoubleToDecimalPlaces(value, 3, RoundingMode.HALF_UP);
    }

    /** The selection as an ordered open chain, or null if it is not one. */
    static List<MapNode> chainOrder(List<MapNode> nodes) {
        Set<MapNode> selected = Collections.newSetFromMap(new IdentityHashMap<>());
        selected.addAll(nodes);
        if (selected.size() < 2) return null;

        // undirected links inside the selection, whatever the connection type
        Map<MapNode, Set<MapNode>> links = new IdentityHashMap<>();
        for (MapNode node : selected) links.put(node, Collections.newSetFromMap(new IdentityHashMap<>()));
        for (MapNode node : selected) {
            for (MapNode other : node.outgoing) link(links, selected, node, other);
            for (MapNode other : node.incoming) link(links, selected, node, other);
        }

        int edges = 0;
        MapNode first = null;
        for (MapNode node : nodes) {
            int degree = links.get(node).size();
            if (degree > 2 || degree == 0) return null;
            if (degree == 1 && first == null) first = node;
            edges += degree;
        }
        if (first == null || edges / 2 != selected.size() - 1) return null;

        List<MapNode> order = new ArrayList<>();
        MapNode previous = null;
        MapNode current = first;
        while (current != null) {
            order.add(current);
            MapNode next = null;
            for (MapNode candidate : links.get(current)) {
                if (candidate != previous) next = candidate;
            }
            previous = current;
            current = next;
        }
        return order.size() == selected.size() ? order : null;
    }

    private static void link(Map<MapNode, Set<MapNode>> links, Set<MapNode> selected, MapNode a, MapNode b) {
        if (a == b || !selected.contains(b)) return;
        links.get(a).add(b);
        links.get(b).add(a);
    }

    static MapNode[] farthestPair(List<MapNode> nodes) {
        MapNode[] best = {nodes.get(0), nodes.get(1)};
        double bestDistance = -1;
        for (int i = 0; i < nodes.size(); i++) {
            for (int j = i + 1; j < nodes.size(); j++) {
                MapNode a = nodes.get(i);
                MapNode b = nodes.get(j);
                double distance = (a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z);
                if (distance > bestDistance) {
                    bestDistance = distance;
                    best[0] = a;
                    best[1] = b;
                }
            }
        }
        return best;
    }
}
