package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.Classes.Links.LinkEdit;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedList;

import static org.junit.Assert.*;

/** Subdivide (Checks › Long links): nodes along every long link at the spacing, its type kept, one undo step (spec 7). */
public class SubdivideTest {

    private MapNode a, b, c, d;

    @Before
    public void setUp() {
        AutoDriveEditor.GUI.MapPanel.stale = true;
        a = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        b = new MapNode(2, 40, 8, 0, MapNode.NODE_FLAG_SUBPRIO, false);
        c = new MapNode(3, 0, 0, 10, MapNode.NODE_FLAG_REGULAR, false);
        d = new MapNode(4, 0, 0, 50, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(a, b, c, d));
    }

    @Test
    public void aLongLinkGetsNodesAtTheSpacingAndKeepsItsTypeAndHeights() {
        LinkKinds.set(a, b, LinkType.REVERSE_PLUS_ONE_WAY);
        LinkEdit edit = LongLinkSubdivider.subdivide(RoadMap.networkNodesList, 30, 10);
        assertEquals("three nodes split 40 m into four", 7, RoadMap.networkNodesList.size());
        MapNode prev = a;
        double x = 0;
        for (MapNode n : RoadMap.networkNodesList.subList(4, 7)) {
            assertTrue(n.x > x);
            x = n.x;
        }
        // walk the chain from a to b: every step keeps Reverse + one-way
        MapNode at = a;
        int steps = 0;
        while (at != b) {
            MapNode next = null;
            for (MapNode o : at.outgoing) if (LinkKinds.kindOf(at, o) == LinkType.REVERSE_PLUS_ONE_WAY) next = o;
            assertNotNull("chain broken after " + at.id, next);
            assertTrue(Math.abs(next.y - next.x / 40 * 8) < 1e-6);
            at = next;
            steps++;
        }
        assertEquals(4, steps);
        assertTrue("the new nodes take the type of the node the link enters", MapNode.isSubprio(RoadMap.networkNodesList.get(4).flag));
        edit.undo();
        assertEquals(4, RoadMap.networkNodesList.size());
        assertEquals(LinkType.REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(a, b));
    }

    @Test
    public void shortLinksAreLeftAlone() {
        LinkKinds.set(a, c, LinkType.TWO_WAY);
        LinkKinds.set(c, d, LinkType.ONE_WAY);
        LinkEdit edit = LongLinkSubdivider.subdivide(RoadMap.networkNodesList, 30, 10);
        assertEquals("only c-d (40 m) is long", 7, RoadMap.networkNodesList.size());
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(a, c));
        assertFalse(edit.isEmpty());
        assertTrue(LongLinkSubdivider.subdivide(Arrays.asList(a, c), 30, 10).isEmpty());
    }
}
