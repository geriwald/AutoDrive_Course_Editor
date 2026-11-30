package AutoDriveEditor.GUI.Menus.ScanMenu;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;

public class HeightFixChangerNodesTest {

    @Test
    public void reportsTheFixedNodes() {
        MapNode low = new MapNode(1, 0, -1, 0, MapNode.NODE_FLAG_REGULAR, false);
        MapNode fine = new MapNode(2, 5, 40, 5, MapNode.NODE_FLAG_REGULAR, false);
        FixNodesHeightMenu.HeightFixChanger changer = new FixNodesHeightMenu.HeightFixChanger(
                FixNodesHeightMenu.fixNodes(Arrays.asList(low, fine), (x, z) -> 40.0), false);
        assertEquals(Collections.singletonList(low), changer.getChangedNodes());
    }
}
