package AutoDriveEditor.XMLConfig;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.Iterator;
import java.util.List;

/**
 * The {@code <out>} and {@code <incoming>} lists of AutoDrive's waypoints: one entry per node,
 * separated by ";", each a "," list of 1-based node IDs, or -1 when empty.
 */
public final class WaypointLinksCodec {

    private WaypointLinksCodec() {}

    /** The out list, or the incoming list when {@code incoming} is true, of the nodes in order. */
    public static String format(List<MapNode> nodes, boolean incoming) {
        StringBuilder all = new StringBuilder();
        for (Iterator<MapNode> it = nodes.iterator(); it.hasNext(); ) {
            MapNode node = it.next();
            List<MapNode> links = incoming ? node.incoming : node.outgoing;
            if (links.isEmpty()) {
                all.append("-1");
            } else {
                for (int i = 0; i < links.size(); i++) {
                    if (i > 0) all.append(',');
                    all.append(links.get(i).id);
                }
            }
            if (it.hasNext()) all.append(';');
        }
        return all.toString();
    }

    /**
     * Adds the links of one list to the nodes, entry i to node i. IDs of -1 or beyond the
     * node list are skipped.
     *
     * @return the number of links added
     */
    public static int link(List<MapNode> nodes, String[] perNode, boolean incoming) {
        int count = 0;
        for (int i = 0; i < nodes.size() && i < perNode.length; i++) {
            MapNode node = nodes.get(i);
            for (String entry : perNode[i].split(",")) {
                int id = Integer.parseInt(entry.trim());
                if (id == -1 || id > nodes.size()) continue;
                (incoming ? node.incoming : node.outgoing).add(nodes.get(id - 1));
                count++;
            }
        }
        return count;
    }
}
