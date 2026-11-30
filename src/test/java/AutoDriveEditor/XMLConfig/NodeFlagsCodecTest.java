package AutoDriveEditor.XMLConfig;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class NodeFlagsCodecTest {

    private static List<MapNode> nodesFrom(int[] flags) {
        List<MapNode> nodes = new ArrayList<>();
        for (int i = 0; i < flags.length; i++) nodes.add(new MapNode(i + 1, i, 0, 0, flags[i], false));
        return nodes;
    }

    @Test
    public void trafficSystemAndFieldPointFlagsSurviveAGameConfigRoundTrip() {
        String saved = "0,1,2,3,4,8";
        int[] flags = NodeFlagsCodec.parse(saved, ",");
        assertArrayEquals(new int[]{0, 1, 2, 3, 4, 8}, flags);
        assertEquals(saved, NodeFlagsCodec.format(nodesFrom(flags), ","));
    }

    @Test
    public void routeManagerFilesUseSemicolons() {
        String saved = "2;3;4;8";
        assertEquals(saved, NodeFlagsCodec.format(nodesFrom(NodeFlagsCodec.parse(saved, ";")), ";"));
    }
}
