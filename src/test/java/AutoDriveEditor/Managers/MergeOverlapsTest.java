package AutoDriveEditor.Managers;

import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedList;

import static org.junit.Assert.*;

public class MergeOverlapsTest {

    private MapNode a, b, c, d, e;

    private static void connect(MapNode from, MapNode to) {
        from.outgoing.add(to);
        to.incoming.add(from);
    }

    @Before
    public void network() {
        // A and B overlap and are joined both ways; C drives into B, A drives on to D, E is elsewhere
        a = new MapNode(1, 0, 50, 0, 0, false);
        b = new MapNode(2, 0.02, 50, 0, 0, false);
        c = new MapNode(3, -20, 50, 0, 0, false);
        d = new MapNode(4, 20, 50, 0, 0, false);
        e = new MapNode(5, 100, 50, 0, 0, false);
        connect(a, b);
        connect(b, a);
        connect(c, b);
        connect(a, d);
        connect(b, e);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(a, b, c, d, e));
        ScanManager.markOverlappingNodes(RoadMap.networkNodesList, 0.1);
    }

    @After
    public void clear() { RoadMap.networkNodesList = null; }

    @Test
    public void mergingTwoConnectedOverlappingNodesKeepsEveryOtherConnection() {
        ScanManager.mergeMarkedNodes();
        assertEquals(Arrays.asList(a, c, d, e), RoadMap.networkNodesList);
        assertEquals(Arrays.asList(d, e), a.outgoing);
        assertEquals(Arrays.asList(c), a.incoming);
        assertEquals(Arrays.asList(a), c.outgoing);
        assertEquals(Arrays.asList(a), d.incoming);
        assertEquals(Arrays.asList(a), e.incoming);
        // ids stay the list positions
        assertEquals(Arrays.asList(1, 2, 3, 4), Arrays.asList(a.id, c.id, d.id, e.id));
        assertFalse(a.hasWarning());
    }

    @Test
    public void revertRestoresTheNetworkExactly() {
        OverlapMerge merge = ScanManager.mergeMarkedNodes();
        merge.revert();
        assertEquals(Arrays.asList(a, b, c, d, e), RoadMap.networkNodesList);
        assertEquals(Arrays.asList(b, d), a.outgoing);
        assertEquals(Arrays.asList(b), a.incoming);
        assertEquals(Arrays.asList(a, e), b.outgoing);
        assertEquals(Arrays.asList(a, c), b.incoming);
        assertEquals(Arrays.asList(b), c.outgoing);
        assertEquals(Arrays.asList(1, 2, 3, 4, 5), Arrays.asList(a.id, b.id, c.id, d.id, e.id));
        merge.apply();
        assertEquals(Arrays.asList(a, c, d, e), RoadMap.networkNodesList);
        assertEquals(Arrays.asList(d, e), a.outgoing);
    }

    @Test
    public void aGroupOfThreeBecomesOneNode() {
        MapNode f = new MapNode(6, 0.04, 50, 0, 0, false);
        connect(f, c);
        RoadMap.networkNodesList.add(f);
        ScanManager.markOverlappingNodes(RoadMap.networkNodesList, 0.1);
        OverlapMerge merge = ScanManager.mergeMarkedNodes();
        assertEquals(Arrays.asList(b, f), merge.getRemovedNodes());
        assertEquals(Arrays.asList(a, c, d, e), RoadMap.networkNodesList);
        assertEquals(Arrays.asList(d, e, c), a.outgoing);
        assertEquals(Arrays.asList(c), a.incoming);
        assertEquals(Arrays.asList(a), c.incoming);
    }

    @Test
    public void noMarkedNodesMeansNothingToMerge() {
        ScanManager.markOverlappingNodes(RoadMap.networkNodesList, 0.001);
        assertTrue(ScanManager.planMergeOfMarkedNodes().isEmpty());
    }
}
