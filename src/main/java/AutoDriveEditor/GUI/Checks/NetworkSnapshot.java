package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.Collection;

/**
 * The nodes and their coordinates copied on the EDT, so that the checks can run on a worker
 * while the user keeps editing. The node references are only handed back to the EDT.
 */
public final class NetworkSnapshot {

    final MapNode[] nodes;
    final double[] x, y, z;

    private NetworkSnapshot(MapNode[] nodes) {
        this.nodes = nodes;
        int n = nodes.length;
        x = new double[n];
        y = new double[n];
        z = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = nodes[i].x;
            y[i] = nodes[i].y;
            z[i] = nodes[i].z;
        }
    }

    public static NetworkSnapshot of(Collection<MapNode> nodes) {
        return new NetworkSnapshot(nodes == null ? new MapNode[0] : nodes.toArray(new MapNode[0]));
    }

    public int size() { return nodes.length; }
}
