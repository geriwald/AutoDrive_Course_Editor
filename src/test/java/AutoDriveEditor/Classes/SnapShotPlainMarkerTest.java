package AutoDriveEditor.Classes;

import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedList;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

/** A plain destination marker (created by the marker dialog, the Manoeuvre tool or routes) has no parking id. */
public class SnapShotPlainMarkerTest {

    private static MapNode plainMarkerNode() {
        MapNode n = new MapNode(1, 10, 0, 10, MapNode.NODE_FLAG_REGULAR, false);
        n.createMapMarker("Barn", "All");
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(n));
        return n;
    }

    @Test
    public void snapshotOfNodeWithPlainMarkerDoesNotThrow() {
        new SnapShot(plainMarkerNode());
    }

    @Test
    public void plainMarkerIsNotAParkDestinationAndHasNoParkingId() {
        MapNode n = plainMarkerNode();
        assertFalse(n.isParkDestination());
        assertEquals(-1, n.getParkingID());
    }
}
