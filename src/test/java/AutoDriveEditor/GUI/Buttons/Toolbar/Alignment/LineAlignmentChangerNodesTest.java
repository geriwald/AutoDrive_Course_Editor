package AutoDriveEditor.GUI.Buttons.Toolbar.Alignment;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;

public class LineAlignmentChangerNodesTest {

    @Test
    public void reportsTheMovedNodes() {
        MapNode a = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        MapNode b = new MapNode(2, 5, 0, 5, MapNode.NODE_FLAG_REGULAR, false);
        LineAlignmentChanger changer = new LineAlignmentChanger(Arrays.asList(
                new LineAligner.NodeMove(a, 1, 0, 1), new LineAligner.NodeMove(b, 6, 0, 6)));
        assertEquals(Arrays.asList(a, b), changer.getChangedNodes());
    }
}
