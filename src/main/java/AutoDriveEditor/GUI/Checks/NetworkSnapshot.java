package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The nodes, their coordinates and links copied on the EDT, so that the checks can run on a worker
 * while the user keeps editing. The node references are only handed back to the EDT.
 */
public final class NetworkSnapshot {

    final MapNode[] nodes;
    final double[] x, y, z;
    /** outgoing and incoming lists as indices into {@link #nodes}, entries outside the network dropped */
    final int[][] out, in;
    /** the node is a destination (has a map marker) */
    final boolean[] marker;

    private NetworkSnapshot(MapNode[] nodes) {
        this.nodes = nodes;
        int n = nodes.length;
        x = new double[n];
        y = new double[n];
        z = new double[n];
        out = new int[n][];
        in = new int[n][];
        marker = new boolean[n];
        Map<MapNode, Integer> index = new IdentityHashMap<>(n * 2);
        for (int i = 0; i < n; i++) index.put(nodes[i], i);
        for (int i = 0; i < n; i++) {
            x[i] = nodes[i].x;
            y[i] = nodes[i].y;
            z[i] = nodes[i].z;
            out[i] = indices(nodes[i].outgoing, index);
            in[i] = indices(nodes[i].incoming, index);
            marker[i] = nodes[i].hasMapMarker();
        }
    }

    // a network given by plain coordinates and outgoing links, with no editor node behind it
    private NetworkSnapshot(double[] x, double[] z, int[][] out) {
        int n = x.length;
        this.nodes = new MapNode[n];
        this.x = x;
        this.y = new double[n];
        this.z = z;
        this.out = out;
        this.marker = new boolean[n];
        int[] count = new int[n];
        for (int[] links : out) for (int j : links) count[j]++;
        in = new int[n][];
        for (int i = 0; i < n; i++) in[i] = new int[count[i]];
        int[] fill = new int[n];
        for (int i = 0; i < n; i++) for (int j : out[i]) in[j][fill[j]++] = i;
    }

    /**
     * A small network built from coordinates (X and Z) and outgoing links as indices, used to
     * measure a curve that is not in the road network yet.
     */
    static NetworkSnapshot ofPoints(double[] x, double[] z, int[][] out) {
        return new NetworkSnapshot(x, z, out);
    }

    private static int[] indices(List<MapNode> list, Map<MapNode, Integer> index) {
        int[] tmp = new int[list.size()];
        int k = 0;
        for (MapNode m : list) {
            Integer i = index.get(m);
            if (i != null) tmp[k++] = i;
        }
        return k == tmp.length ? tmp : java.util.Arrays.copyOf(tmp, k);
    }

    public static NetworkSnapshot of(Collection<MapNode> nodes) {
        return new NetworkSnapshot(nodes == null ? new MapNode[0] : nodes.toArray(new MapNode[0]));
    }

    public int size() { return nodes.length; }
}
