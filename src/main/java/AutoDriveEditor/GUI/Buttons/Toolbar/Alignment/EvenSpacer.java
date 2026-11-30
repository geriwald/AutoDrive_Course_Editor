package AutoDriveEditor.GUI.Buttons.Toolbar.Alignment;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Geometry of the "spread evenly" tool. The two ends stay put and the nodes in
 * between are given equal spacing:
 * <ul>
 *   <li>for a selected open chain, equal arc length along the chain as it is
 *       now, so a curved lane stays curved and a straight lane gets equal
 *       steps on its line;</li>
 *   <li>for any other selection, equal steps on the segment between the two
 *       nodes farthest apart, in the order of their projection on it.</li>
 * </ul>
 * Endpoints and chain detection are the ones of LineAligner. Kept free of any
 * GUI state so it can be unit tested.
 */
public final class EvenSpacer {

    private EvenSpacer() {}

    /** The new positions of the inner nodes. Empty for fewer than 3 nodes or a zero length. */
    public static List<LineAligner.NodeMove> computeMoves(List<MapNode> nodes, LineAligner.HeightLookup heights) {
        if (nodes.size() < 3) return Collections.emptyList();
        List<MapNode> chain = LineAligner.chainOrder(nodes);
        return chain != null ? spreadAlongChain(chain, heights) : spreadOnSegment(nodes, heights);
    }

    public static void apply(List<LineAligner.NodeMove> moves) { LineAligner.apply(moves); }

    private static List<LineAligner.NodeMove> spreadAlongChain(List<MapNode> chain, LineAligner.HeightLookup heights) {
        int count = chain.size();
        // snapshot of the lane before anything moves
        double[] xs = new double[count], ys = new double[count], zs = new double[count], arc = new double[count];
        for (int i = 0; i < count; i++) {
            MapNode node = chain.get(i);
            xs[i] = node.x;
            ys[i] = node.y;
            zs[i] = node.z;
            if (i > 0) arc[i] = arc[i - 1] + Math.hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1]);
        }
        double total = arc[count - 1];
        if (total < 1e-6) return Collections.emptyList();

        List<LineAligner.NodeMove> moves = new ArrayList<>();
        int segment = 0;
        for (int i = 1; i < count - 1; i++) {
            double target = total * i / (count - 1);
            while (segment < count - 2 && arc[segment + 1] < target) segment++;
            double length = arc[segment + 1] - arc[segment];
            double t = length > 0 ? (target - arc[segment]) / length : 0;
            double x = xs[segment] + t * (xs[segment + 1] - xs[segment]);
            double z = zs[segment] + t * (zs[segment + 1] - zs[segment]);
            double fallbackY = ys[segment] + t * (ys[segment + 1] - ys[segment]);
            moves.add(move(chain.get(i), x, z, fallbackY, heights));
        }
        return moves;
    }

    private static List<LineAligner.NodeMove> spreadOnSegment(List<MapNode> nodes, LineAligner.HeightLookup heights) {
        MapNode[] ends = LineAligner.farthestPair(nodes);
        MapNode start = ends[0];
        MapNode end = ends[1];
        double dx = end.x - start.x;
        double dz = end.z - start.z;
        double lengthSquared = dx * dx + dz * dz;
        if (lengthSquared < 1e-12) return Collections.emptyList();

        List<MapNode> inner = new ArrayList<>();
        for (MapNode node : nodes) {
            if (node != start && node != end) inner.add(node);
        }
        // stable sort: nodes with the same projection keep the selection order
        inner.sort(Comparator.comparingDouble(node -> ((node.x - start.x) * dx + (node.z - start.z) * dz) / lengthSquared));

        List<LineAligner.NodeMove> moves = new ArrayList<>();
        for (int i = 0; i < inner.size(); i++) {
            double t = (double) (i + 1) / (inner.size() + 1);
            double fallbackY = start.y + t * (end.y - start.y);
            moves.add(move(inner.get(i), start.x + t * dx, start.z + t * dz, fallbackY, heights));
        }
        return moves;
    }

    private static LineAligner.NodeMove move(MapNode node, double x, double z, double fallbackY, LineAligner.HeightLookup heights) {
        double y = heights.heightAt(x, z);
        if (!(y >= 0) || Double.isInfinite(y)) y = fallbackY;
        return new LineAligner.NodeMove(node, LineAligner.round(x), LineAligner.round(y), LineAligner.round(z));
    }
}
