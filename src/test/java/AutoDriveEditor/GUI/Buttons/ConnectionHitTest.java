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

    private static MapNode node(int id, double x, double z) { return new MapNode(id, x, 0, z, MapNode.NODE_FLAG_REGULAR, false); }

    private static void link(MapNode from, MapNode to) { from.outgoing.add(to); to.incoming.add(from); }

    private List<Connection> hover(double x, double z) {
        return ConnectionSelectBaseButton.closestConnectionsNear(RoadMap.networkNodesList, x, z, 0.5);
    }

    @Test
    public void ofTwoNearParallelLinksTheClosestIsPicked() {
        MapNode c = node(3, 0, 0.4), d = node(4, 100, 0.4);
        link(c, d);
        RoadMap.networkNodesList.addAll(Arrays.asList(c, d));
        List<Connection> hits = hover(50, 0.3);
        assertEquals(1, hits.size());
        assertSame(c, hits.get(0).getStartNode());
        assertSame(a, hover(50, 0.1).get(0).getStartNode());
    }

    @Test
    public void atAJunctionAnEqualDistanceGoesToTheLinkWhoseMiddleIsNearest() {
        MapNode o = node(3, 0, 0), shortEnd = node(4, 4, 0), longEnd = node(5, 0, 20);
        link(o, shortEnd);
        link(o, longEnd);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(o, shortEnd, longEnd));
        List<Connection> hits = hover(0.2, 0.2);
        assertEquals(1, hits.size());
        assertSame(shortEnd, hits.get(0).getEndNode());
    }

    @Test
    public void bothHalvesOfTheClosestTwoWayLinkComeTogether() {
        link(b, a);
        List<Connection> hits = hover(50, 0.2);
        assertEquals(2, hits.size());
    }

    @Test
    public void nothingWithinToleranceGivesNothing() {
        assertTrue(hover(50, 3).isEmpty());
    }
}
