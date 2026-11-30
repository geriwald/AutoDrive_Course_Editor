package AutoDriveEditor.GUI.Buttons;

import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.Before;
import org.junit.Test;

import java.awt.geom.Rectangle2D;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

import static org.junit.Assert.*;

public class ConnectionHitTest {

    private MapNode a, b;

    @Before
    public void longLink() {
        a = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        b = new MapNode(2, 100, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        a.outgoing.add(b);
        b.incoming.add(a);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(a, b));
    }

    private List<Connection> near(double x, double z) {
        return ConnectionSelectBaseButton.connectionsNear(RoadMap.networkNodesList, x, z, 0.5);
    }

    @Test
    public void aLinkIsPickedNearItsStart() {
        assertEquals(1, near(2, 0.2).size());
    }

    @Test
    public void aLinkIsPickedHalfWay() {
        assertEquals(1, near(50, 0.3).size());
    }

    @Test
    public void aLinkIsPickedNearItsEnd() {
        assertEquals(1, near(90, -0.3).size());
    }

    @Test
    public void aPointBesideTheLinkMisses() {
        assertTrue(near(50, 3).isEmpty());
    }

    @Test
    public void anAreaCrossingTheMiddleOfALongLinkSelectsIt() {
        List<Connection> hits = ConnectionSelectBaseButton.connectionsInRectangle(RoadMap.networkNodesList, new Rectangle2D.Double(40, -5, 20, 10));
        assertEquals(1, hits.size());
        assertSame(a, hits.get(0).getStartNode());
    }
}
