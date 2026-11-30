package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class OutOfBoundsFixTest {

    @Test
    public void theNodesToDeleteAreTheOutOfBoundsOnes() {
        MapNode inside = new MapNode(1, 500, 40, -500, 0, false);
        MapNode east = new MapNode(2, 1500, 42, 20, 0, false);
        MapNode north = new MapNode(3, 0, 42, -1478, 0, false);
        assertEquals(Arrays.asList(east, north), OutOfBoundsFix.nodesToDelete(Arrays.asList(inside, east, north), 1024, 1024));
    }
}
