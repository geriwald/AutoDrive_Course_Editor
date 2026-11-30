package AutoDriveEditor.XMLConfig;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.Iterator;

/**
 * Reads and writes the waypoint flags of a config untouched. AutoDrive uses them as bits
 * (1 subprio, 2 traffic system, 4 traffic system connection, 8 field point); dropping
 * bits 2, 4 or 8 would stop AutoDrive from regenerating its traffic-system nodes.
 */
public final class NodeFlagsCodec {

    private NodeFlagsCodec() {}

    public static int[] parse(String text, String separator) {
        String[] values = text.split(separator);
        int[] flags = new int[values.length];
        for (int i = 0; i < values.length; i++) flags[i] = Integer.parseInt(values[i].trim());
        return flags;
    }

    public static String format(Iterable<MapNode> nodes, String separator) {
        StringBuilder out = new StringBuilder();
        for (Iterator<MapNode> it = nodes.iterator(); it.hasNext(); ) {
            out.append(it.next().flag);
            if (it.hasNext()) out.append(separator);
        }
        return out.toString();
    }
}
