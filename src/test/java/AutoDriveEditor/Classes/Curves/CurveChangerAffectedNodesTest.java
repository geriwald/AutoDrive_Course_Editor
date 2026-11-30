package AutoDriveEditor.Classes.Curves;

import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.assertEquals;

public class CurveChangerAffectedNodesTest {

    @Test
    public void curveNodesAreChangedAndTheirEndsAreNeighbours() {
        MapNode start = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        MapNode middle = new MapNode(2, 10, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        MapNode end = new MapNode(3, 20, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(start, middle, end));
        MapNode.addConnection(new Connection(start, middle, Connection.ConnectionType.REGULAR));
        MapNode.addConnection(new Connection(middle, end, Connection.ConnectionType.REGULAR));

        CurveBase.CurveChanger changer = new CurveBase.CurveChanger(new SnapShot(middle));

        assertEquals(new HashSet<>(Collections.singletonList(middle)), new HashSet<>(changer.getChangedNodes()));
        assertEquals(new HashSet<>(Arrays.asList(start, end)), new HashSet<>(changer.getNeighbourNodes()));
    }
}
