package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Before;
import org.junit.Test;

import static AutoDriveEditor.RoadNetwork.LinkType.*;
import static org.junit.Assert.*;

/** Applying a type to an existing link keeps its direction; a two-way link points to the end nearer the click (spec 4.3). */
public class LinkRetypeTest {

    private MapNode a, b;

    @Before
    public void nodes() {
        a = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        b = new MapNode(2, 10, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
    }

    @Test
    public void aDirectedLinkKeepsItsDirection() {
        LinkKinds.set(b, a, ONE_WAY);
        assertTrue(LinkRetype.apply(a, b, REVERSE, 9, 0));
        assertEquals(REVERSE, LinkKinds.kindOf(b, a));
        assertTrue(LinkRetype.apply(a, b, REVERSE_PLUS_ONE_WAY, 9, 0));
        assertEquals(REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(b, a));
        assertTrue(LinkRetype.apply(b, a, ONE_WAY, 1, 0));
        assertEquals(ONE_WAY, LinkKinds.kindOf(b, a));
    }

    @Test
    public void aTwoWayLinkPointsToTheEndNearerTheClick() {
        LinkKinds.set(a, b, TWO_WAY);
        assertTrue(LinkRetype.apply(a, b, ONE_WAY, 8, 0));
        assertEquals(ONE_WAY, LinkKinds.kindOf(a, b));
        LinkKinds.set(a, b, TWO_WAY);
        assertTrue(LinkRetype.apply(a, b, REVERSE, 2, 0));
        assertEquals(REVERSE, LinkKinds.kindOf(b, a));
    }

    @Test
    public void theSameTypeChangesNothing() {
        LinkKinds.set(a, b, ONE_WAY);
        assertFalse(LinkRetype.apply(a, b, ONE_WAY, 1, 0));
        assertEquals(ONE_WAY, LinkKinds.kindOf(a, b));
    }
}
