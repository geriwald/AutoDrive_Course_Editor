package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.RoadNetwork.PathNodeRemover.Refusal;
import AutoDriveEditor.XMLConfig.WaypointLinksCodec;
import org.junit.Before;
import org.junit.Test;

import java.util.*;

import static AutoDriveEditor.RoadNetwork.LinkType.*;
import static org.junit.Assert.*;

/**
 * Removing a node from its path: A–N–B becomes A–B with the same link type and direction, as one
 * undo step. Refused for junctions, path ends, links that differ, neighbours already linked,
 * destinations and nodes of pending paths.
 */
public class PathNodeRemoverTest {

    private MapNode a, n, b, c;

    private static MapNode node(int id) { return new MapNode(id, id * 10, id * 1.5, id * 5, MapNode.NODE_FLAG_REGULAR, false); }

    @Before
    public void setUp() {
        a = node(1); n = node(2); b = node(3); c = node(4);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(a, n, b, c));
    }

    private static Refusal check(MapNode node) { return PathNodeRemover.check(node, Collections.emptySet()).refusal; }

    private void assertRemovedInto(LinkType kind, MapNode from, MapNode to) {
        PathNodeRemover.Removal removal = PathNodeRemover.remove(n, Collections.emptySet());
        assertNotNull(removal);
        assertFalse(RoadMap.networkNodesList.contains(n));
        assertEquals(kind, LinkKinds.kindOf(from, to));
        assertFalse("a plain straight link: no node between", from.outgoing.contains(n) || to.outgoing.contains(n) || from.incoming.contains(n) || to.incoming.contains(n));
    }

    // --- allowed ---

    @Test
    public void oneWayForwardBecomesOneWayFromAToB() {
        LinkKinds.set(a, n, ONE_WAY);
        LinkKinds.set(n, b, ONE_WAY);
        assertNull(check(n));
        assertRemovedInto(ONE_WAY, a, b);
    }

    @Test
    public void oneWayTheOtherWayBecomesOneWayFromBToA() {
        LinkKinds.set(b, n, ONE_WAY);
        LinkKinds.set(n, a, ONE_WAY);
        assertRemovedInto(ONE_WAY, b, a);
        assertNull("not from A to B", LinkKinds.kindOf(a, b));
    }

    @Test
    public void twoWayStaysTwoWay() {
        LinkKinds.set(a, n, TWO_WAY);
        LinkKinds.set(b, n, TWO_WAY);
        assertRemovedInto(TWO_WAY, a, b);
    }

    @Test
    public void reverseInOneRunningDirectionStaysReverse() {
        LinkKinds.set(a, n, REVERSE);
        LinkKinds.set(n, b, REVERSE);
        assertRemovedInto(REVERSE, a, b);
        assertTrue("reverse: no incoming entry", b.incoming.isEmpty());
    }

    @Test
    public void reversePlusOneWayConsistentStaysReversePlusOneWay() {
        LinkKinds.set(b, n, REVERSE_PLUS_ONE_WAY);
        LinkKinds.set(n, a, REVERSE_PLUS_ONE_WAY);
        assertRemovedInto(REVERSE_PLUS_ONE_WAY, b, a);
    }

    @Test
    public void nodeTypesHeightsAndOtherLinksOfTheNeighboursStayAsTheyAre() {
        a.flag = MapNode.NODE_FLAG_SUBPRIO;
        LinkKinds.set(a, n, ONE_WAY);
        LinkKinds.set(n, b, ONE_WAY);
        LinkKinds.set(c, a, TWO_WAY);
        double ay = a.y, by = b.y;
        PathNodeRemover.remove(n, Collections.emptySet());
        assertEquals(MapNode.NODE_FLAG_SUBPRIO, a.flag);
        assertEquals(MapNode.NODE_FLAG_REGULAR, b.flag);
        assertEquals(ay, a.y, 0);
        assertEquals(by, b.y, 0);
        assertEquals(TWO_WAY, LinkKinds.kindOf(c, a));
        assertEquals("ids close up", 3, c.id);
    }

    // --- refused ---

    @Test
    public void aJunctionIsRefused() {
        LinkKinds.set(a, n, ONE_WAY);
        LinkKinds.set(n, b, ONE_WAY);
        LinkKinds.set(n, c, ONE_WAY);
        PathNodeRemover.Check check = PathNodeRemover.check(n, Collections.emptySet());
        assertEquals(Refusal.NOT_TWO_NEIGHBOURS, check.refusal);
        assertEquals(3, check.neighbours);
        assertNull(PathNodeRemover.remove(n, Collections.emptySet()));
        assertTrue(RoadMap.networkNodesList.contains(n));
    }

    @Test
    public void aPathEndAndALoneNodeAreRefused() {
        LinkKinds.set(a, n, ONE_WAY);
        assertEquals(Refusal.NOT_TWO_NEIGHBOURS, check(n));
        assertEquals(1, PathNodeRemover.check(n, Collections.emptySet()).neighbours);
        assertEquals(Refusal.NOT_TWO_NEIGHBOURS, check(c));
        assertEquals(0, PathNodeRemover.check(c, Collections.emptySet()).neighbours);
    }

    @Test
    public void aReverseLinkInCountsAsANeighbour() {
        // a reverse link from c leaves no trace in n's own lists
        LinkKinds.set(a, n, ONE_WAY);
        LinkKinds.set(n, b, ONE_WAY);
        LinkKinds.set(c, n, REVERSE);
        assertEquals(3, PathNodeRemover.check(n, Collections.emptySet()).neighbours);
    }

    @Test
    public void linksOfDifferentTypesAreRefused() {
        LinkKinds.set(a, n, ONE_WAY);
        LinkKinds.set(n, b, TWO_WAY);
        assertEquals(Refusal.DIFFERENT_TYPES, check(n));
        LinkKinds.set(n, b, REVERSE);
        assertEquals(Refusal.DIFFERENT_TYPES, check(n));
    }

    @Test
    public void linksRunningInOppositeDirectionsAreRefused() {
        LinkKinds.set(a, n, ONE_WAY);
        LinkKinds.set(b, n, ONE_WAY);
        assertEquals(Refusal.OPPOSITE_DIRECTIONS, check(n));
        setUp();
        LinkKinds.set(n, a, REVERSE);
        LinkKinds.set(n, b, REVERSE);
        assertEquals(Refusal.OPPOSITE_DIRECTIONS, check(n));
        setUp();
        LinkKinds.set(a, n, REVERSE_PLUS_ONE_WAY);
        LinkKinds.set(b, n, REVERSE_PLUS_ONE_WAY);
        assertEquals(Refusal.OPPOSITE_DIRECTIONS, check(n));
    }

    @Test
    public void neighboursAlreadyLinkedAreRefused() {
        LinkKinds.set(a, n, ONE_WAY);
        LinkKinds.set(n, b, ONE_WAY);
        LinkKinds.set(b, a, REVERSE);
        assertEquals(Refusal.NEIGHBOURS_LINKED, check(n));
    }

    @Test
    public void aDestinationIsRefused() {
        LinkKinds.set(a, n, ONE_WAY);
        LinkKinds.set(n, b, ONE_WAY);
        n.createMapMarker("Farm", "All");
        assertEquals(Refusal.DESTINATION, check(n));
    }

    @Test
    public void aParkDestinationIsRefused() {
        LinkKinds.set(a, n, ONE_WAY);
        LinkKinds.set(n, b, ONE_WAY);
        n.createMapMarker("Shed", "All", 1, new ArrayList<>(Collections.singletonList("12")));
        assertTrue(n.isParkDestination());
        assertEquals(Refusal.DESTINATION, check(n));
        assertNull(PathNodeRemover.remove(n, Collections.emptySet()));
        assertTrue(RoadMap.networkNodesList.contains(n));
    }

    @Test
    public void aNodeOfAPendingPathIsRefused() {
        LinkKinds.set(a, n, ONE_WAY);
        LinkKinds.set(n, b, ONE_WAY);
        assertEquals(Refusal.PENDING, PathNodeRemover.check(n, Collections.singleton(n)).refusal);
        assertNull(PathNodeRemover.remove(n, Collections.singleton(n)));
    }

    // --- undo, redo, save ---

    private static List<String> lists(List<MapNode> nodes) {
        List<String> s = new ArrayList<>();
        for (MapNode m : nodes) s.add(m.id + " in" + ids(m.incoming) + " out" + ids(m.outgoing));
        return s;
    }

    private static List<Integer> ids(List<MapNode> nodes) {
        List<Integer> s = new ArrayList<>();
        for (MapNode m : nodes) s.add(m.id);
        return s;
    }

    @Test
    public void undoRestoresTheNodeAndBothLinksExactlyAndRedoRemovesItAgain() throws Throwable {
        LinkKinds.set(a, n, REVERSE_PLUS_ONE_WAY);
        LinkKinds.set(n, b, REVERSE_PLUS_ONE_WAY);
        LinkKinds.set(c, a, ONE_WAY);
        LinkKinds.set(b, c, TWO_WAY);
        List<MapNode> network = new ArrayList<>(RoadMap.networkNodesList);
        List<String> before = lists(network);
        PathNodeRemover.Removal removal = PathNodeRemover.remove(n, Collections.emptySet());
        List<String> after = lists(new ArrayList<>(RoadMap.networkNodesList));

        removal.undo();
        assertEquals(network, RoadMap.networkNodesList);
        assertEquals(before, lists(network));
        assertEquals(2, n.id);

        removal.redo();
        assertFalse(RoadMap.networkNodesList.contains(n));
        assertEquals(after, lists(new ArrayList<>(RoadMap.networkNodesList)));
        assertEquals(REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(a, b));
    }

    @Test
    public void theNewLinkIsSavedAndReloadsAsTheSameType() {
        LinkKinds.set(b, n, REVERSE_PLUS_ONE_WAY);
        LinkKinds.set(n, a, REVERSE_PLUS_ONE_WAY);
        PathNodeRemover.remove(n, Collections.emptySet());
        List<MapNode> saved = new ArrayList<>(RoadMap.networkNodesList);
        String out = WaypointLinksCodec.format(saved, false), in = WaypointLinksCodec.format(saved, true);

        List<MapNode> loaded = Arrays.asList(node(1), node(2), node(3));
        WaypointLinksCodec.link(loaded, out.split(";"), false);
        WaypointLinksCodec.link(loaded, in.split(";"), true);
        // b is now id 2
        assertEquals(REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(loaded.get(1), loaded.get(0)));
        assertTrue(loaded.get(2).outgoing.isEmpty() && loaded.get(2).incoming.isEmpty());
    }
}
