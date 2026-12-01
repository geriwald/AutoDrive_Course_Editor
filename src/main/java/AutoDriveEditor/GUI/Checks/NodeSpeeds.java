package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The speed view's figures: AutoDrive's corner speed at every node, from the sharpest turn it can
 * drive through the node ({@link NetworkChecks#sharpestTurnAngles}, {@link NetworkChecks#cornerSpeedKmh}).
 * Reverse links are driven backwards at their own speed, not as corners: they are left out.
 */
public final class NodeSpeeds {

    private NodeSpeeds() {}

    /** @return every node of the snapshot with its speed; safe on a worker thread */
    public static Map<MapNode, NodeSpeed> of(NetworkSnapshot s) {
        double[] turns = NetworkChecks.sharpestTurnAngles(s);
        Map<MapNode, NodeSpeed> speeds = new IdentityHashMap<>(s.size() * 2);
        for (int i = 0; i < s.size(); i++) speeds.put(s.nodes[i], new NodeSpeed(turns[i]));
        return speeds;
    }
}
