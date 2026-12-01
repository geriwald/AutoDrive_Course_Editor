package AutoDriveEditor.RoadNetwork;

import org.junit.Before;
import org.junit.Test;

import static AutoDriveEditor.RoadNetwork.LinkType.*;
import static org.junit.Assert.*;

/** The one writer of link types: every type over every existing state gives the AutoDrive list memberships. */
public class LinkKindsTest {

    private MapNode a, b;

    private static MapNode node(int id) { return new MapNode(id, id * 10, 0, 0, MapNode.NODE_FLAG_REGULAR, false); }

    @Before
    public void nodes() { a = node(1); b = node(2); }

    // a.out, b.in, b.out, a.in contain the other node
    private void assertLists(boolean aOut, boolean bIn, boolean bOut, boolean aIn) {
        assertEquals("a.out", aOut, a.outgoing.contains(b));
        assertEquals("b.in", bIn, b.incoming.contains(a));
        assertEquals("b.out", bOut, b.outgoing.contains(a));
        assertEquals("a.in", aIn, a.incoming.contains(b));
    }

    private void prepare(LinkType existing, boolean fromA) {
        if (existing == null) return;
        if (fromA) LinkKinds.set(a, b, existing); else LinkKinds.set(b, a, existing);
    }

    private static final LinkType[] STATES = {null, ONE_WAY, TWO_WAY, REVERSE, REVERSE_PLUS_ONE_WAY};

    @Test
    public void everyTypeOverEveryStateWritesExactlyTheAutoDriveLists() {
        for (LinkType existing : STATES) {
            for (boolean fromA : new boolean[]{true, false}) {
                for (LinkType wanted : LinkType.values()) {
                    nodes();
                    prepare(existing, fromA);
                    LinkKinds.set(a, b, wanted);
                    String what = existing + (fromA ? " a->b" : " b->a") + " then " + wanted;
                    switch (wanted) {
                        case ONE_WAY: assertLists(true, true, false, false); break;
                        case TWO_WAY: assertLists(true, true, true, true); break;
                        case REVERSE: assertLists(true, false, false, false); break;
                        case REVERSE_PLUS_ONE_WAY: assertLists(true, true, true, false); break;
                    }
                    assertEquals(what, wanted, LinkKinds.kindOf(a, b));
                    assertEquals(what, 1, count(a.outgoing, b));
                    assertTrue(what, count(b.incoming, a) <= 1);
                }
            }
        }
    }

    private static int count(java.util.List<MapNode> list, MapNode n) {
        int c = 0;
        for (MapNode m : list) if (m == n) c++;
        return c;
    }

    @Test
    public void reversePlusOneWayMatchesTheEditorsCrossedHalves() {
        LinkKinds.set(a, b, REVERSE_PLUS_ONE_WAY);
        assertTrue(RoadMap.isCrossedRegular(a, b));
        assertTrue(RoadMap.isCrossedReverse(b, a));
        assertEquals(Connection.ConnectionType.CROSSED_REGULAR, RoadMap.getConnection(a, b));
        assertEquals(Connection.ConnectionType.CROSSED_REVERSE, RoadMap.getConnection(b, a));
    }

    @Test
    public void kindOfReadsTheTypeFromItsForwardEnd() {
        LinkKinds.set(a, b, ONE_WAY);
        assertEquals(ONE_WAY, LinkKinds.kindOf(a, b));
        assertNull(LinkKinds.kindOf(b, a));
        LinkKinds.set(a, b, REVERSE);
        assertEquals(REVERSE, LinkKinds.kindOf(a, b));
        assertNull(LinkKinds.kindOf(b, a));
        LinkKinds.set(a, b, TWO_WAY);
        assertEquals(TWO_WAY, LinkKinds.kindOf(a, b));
        assertEquals(TWO_WAY, LinkKinds.kindOf(b, a));
        LinkKinds.set(a, b, REVERSE_PLUS_ONE_WAY);
        assertEquals(REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(a, b));
        assertNull(LinkKinds.kindOf(b, a));
    }

    @Test
    public void unlinkedOrFacingReversePairsHaveNoKind() {
        assertNull(LinkKinds.kindOf(a, b));
        a.outgoing.add(b);
        b.outgoing.add(a);
        assertNull(LinkKinds.kindOf(a, b));
        assertNull(LinkKinds.kindOf(b, a));
    }

    @Test
    public void forwardEndOfAPairIsFoundFromEitherNode() {
        LinkKinds.set(b, a, REVERSE_PLUS_ONE_WAY);
        assertArrayEquals(new MapNode[]{b, a}, LinkKinds.oriented(a, b));
        assertArrayEquals(new MapNode[]{b, a}, LinkKinds.oriented(b, a));
        assertNull(LinkKinds.oriented(a, node(3)));
    }

    @Test
    public void entriesAlreadyThereKeepTheirPlaceInTheLists() {
        MapNode c = node(3), d = node(4);
        a.outgoing.add(c);
        LinkKinds.set(a, b, ONE_WAY);
        a.outgoing.add(d);
        LinkKinds.set(a, b, REVERSE_PLUS_ONE_WAY);
        assertEquals(java.util.Arrays.asList(c, b, d), a.outgoing);
    }
}
