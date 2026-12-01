package AutoDriveEditor.GameControls;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.assertEquals;

public class AdeGameGraphChangerNodesTest {

    private final MapNode a = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
    private final MapNode b = new MapNode(2, 5, 0, 5, MapNode.NODE_FLAG_REGULAR, false);

    @Test
    public void aMoveReportsItsNodes() {
        double[][] before = {{1, 1, 1}, {2, 2, 2}};
        assertEquals(List.of(a, b), new ArrayList<>(new AdeGameGraph.MoveChanger(List.of(a, b), before).getChangedNodes()));
    }

}
