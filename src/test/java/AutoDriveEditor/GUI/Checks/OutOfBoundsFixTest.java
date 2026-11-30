package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

public class OutOfBoundsFixTest {

    @Test
    public void outOfBoundsNodesMoveToTheMapCentreKeepingTheirHeight() {
        MapNode inside = new MapNode(1, 500, 40, -500, 0, false);
        MapNode outside = new MapNode(2, 1500, 42, 20, 0, false);
        ChangeManager.Changeable change = OutOfBoundsFix.moveToCentre(Arrays.asList(inside, outside), 1024, 1024);
        assertEquals(0, outside.x, 0);
        assertEquals(0, outside.z, 0);
        assertEquals(42, outside.y, 0);
        assertEquals(500, inside.x, 0);
        assertEquals(Collections.singletonList(outside), change.getChangedNodes());
    }

    @Test
    public void nothingToMoveGivesNoChange() {
        assertNull(OutOfBoundsFix.moveToCentre(Collections.singletonList(new MapNode(1, 0, 40, 0, 0, false)), 1024, 1024));
    }

    @Test
    public void theNodesToDeleteAreTheOutOfBoundsOnes() {
        MapNode inside = new MapNode(1, 500, 40, -500, 0, false);
        MapNode east = new MapNode(2, 1500, 42, 20, 0, false);
        MapNode north = new MapNode(3, 0, 42, -1478, 0, false);
        assertEquals(Arrays.asList(east, north), OutOfBoundsFix.nodesToDelete(Arrays.asList(inside, east, north), 1024, 1024));
    }
}
