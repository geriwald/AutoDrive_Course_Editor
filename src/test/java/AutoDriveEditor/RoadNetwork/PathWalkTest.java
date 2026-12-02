package AutoDriveEditor.RoadNetwork;

import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

/** The path of a node or a link: the chain of simple nodes around it (Select and Link double-click). */
public class PathWalkTest {

    private final List<MapNode> network = new ArrayList<>();

    private MapNode node(int id) {
        MapNode n = new MapNode(id, id * 10, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        network.add(n);
        return n;
    }

    private MapNode[] nodes(int count) {
        MapNode[] n = new MapNode[count];
        for (int i = 0; i < count; i++) n[i] = node(i + 1);
        return n;
    }

    private static void oneWay(MapNode... chain) {
        for (int i = 0; i + 1 < chain.length; i++) LinkKinds.set(chain[i], chain[i + 1], LinkType.ONE_WAY);
    }

    private PathWalk walk() { return new PathWalk(network); }

    private static Set<MapNode> set(MapNode... n) { return new HashSet<>(Arrays.asList(n)); }

    @Test
    public void aDeadEndEndsThePathAndBelongsToIt() {
        MapNode[] n = nodes(4);
        oneWay(n);
        // n[3] has a way in and no way out: a dead end
        assertEquals(set(n), new HashSet<>(walk().fromNode(n[1]).nodes));
    }

    @Test
    public void aNodeWithNoWayInEndsThePathAndBelongsToIt() {
        MapNode[] n = nodes(5);
        oneWay(n[1], n[2], n[3], n[4]);
        // n[1] has two neighbours but both links leave it: no way in
        LinkKinds.set(n[1], n[0], LinkType.ONE_WAY);
        PathWalk.Path p = walk().fromNode(n[3]);
        assertTrue(p.nodes.contains(n[1]));
        assertFalse("the walk stops at the node with no way in", p.nodes.contains(n[0]));
        assertEquals(set(n[1], n[2], n[3], n[4]), new HashSet<>(p.nodes));
    }

    @Test
    public void aJunctionStopsThePathAndIsLeftOut() {
        MapNode[] n = nodes(6);
        // n0 - n1 - n2 - J(n3), and J also goes to n4 and n5
        oneWay(n[0], n[1], n[2], n[3], n[4]);
        LinkKinds.set(n[3], n[5], LinkType.ONE_WAY);
        PathWalk.Path p = walk().fromNode(n[1]);
        assertEquals(set(n[0], n[1], n[2]), new HashSet<>(p.nodes));
        assertTrue("the chain reaches the junction, for its link", p.chain.contains(n[3]));
    }

    @Test
    public void aNodeWithOneNeighbourEndsThePath() {
        MapNode[] n = nodes(3);
        LinkKinds.set(n[0], n[1], LinkType.TWO_WAY);
        LinkKinds.set(n[1], n[2], LinkType.TWO_WAY);
        assertEquals(set(n), new HashSet<>(walk().fromNode(n[1]).nodes));
        assertEquals(set(n), new HashSet<>(walk().fromNode(n[0]).nodes));
    }

    @Test
    public void aLoopStopsBackAtTheStart() {
        MapNode[] n = nodes(5);
        oneWay(n[0], n[1], n[2], n[3], n[4], n[0]);
        PathWalk.Path p = walk().fromNode(n[2]);
        assertEquals(set(n), new HashSet<>(p.nodes));
        assertEquals("each node once", 5, p.nodes.size());
        assertEquals("every link of the loop", 5, p.links().size());
    }

    @Test
    public void reverseOnlyLinksCountAsNeighboursAndAsAWayIn() {
        MapNode[] n = nodes(4);
        oneWay(n[0], n[1]);
        // a reverse link is stored on its start only: n2 does not list n1
        LinkKinds.set(n[1], n[2], LinkType.REVERSE);
        oneWay(n[2], n[3]);
        assertEquals(set(n), new HashSet<>(walk().fromNode(n[0]).nodes));
        assertEquals("seen from the far side too", set(n), new HashSet<>(walk().fromNode(n[3]).nodes));
    }

    @Test
    public void aReverseLinkIntoAJunctionMakesItAJunction() {
        MapNode[] n = nodes(5);
        oneWay(n[0], n[1], n[2], n[3]);
        // only n4 knows of this link: n2 has three neighbours
        LinkKinds.set(n[4], n[2], LinkType.REVERSE);
        assertEquals(set(n[0], n[1]), new HashSet<>(walk().fromNode(n[0]).nodes));
    }

    @Test
    public void aJunctionDoubleClickedAloneIsItsOwnPath() {
        MapNode[] n = nodes(4);
        oneWay(n[0], n[1], n[2]);
        LinkKinds.set(n[1], n[3], LinkType.ONE_WAY);
        assertEquals(Collections.singletonList(n[1]), walk().fromNode(n[1]).nodes);
    }

    @Test
    public void theLinkPathIncludesTheLinksToItsJunctions() {
        MapNode[] n = nodes(8);
        // J1(n0) - n1 - n2 - n3 - J2(n4); each junction has two more roads
        oneWay(n[0], n[1], n[2], n[3], n[4]);
        LinkKinds.set(n[5], n[0], LinkType.ONE_WAY);
        LinkKinds.set(n[0], n[6], LinkType.ONE_WAY);
        LinkKinds.set(n[4], n[7], LinkType.ONE_WAY);
        LinkKinds.set(n[7], n[4], LinkType.ONE_WAY);
        LinkKinds.set(n[4], n[5], LinkType.ONE_WAY);
        PathWalk.Path p = walk().fromLink(n[2], n[3]);
        assertEquals(set(n[1], n[2], n[3]), new HashSet<>(p.nodes));
        assertEquals(4, p.links().size());
        assertEquals("ordered from one junction to the other", Arrays.asList(n[0], n[1], n[2], n[3], n[4]), orderedForward(p.chain, n[0]));
    }

    @Test
    public void aLinkBetweenTwoJunctionsIsItsOwnPath() {
        MapNode[] n = nodes(6);
        oneWay(n[0], n[1]);
        LinkKinds.set(n[0], n[2], LinkType.ONE_WAY);
        LinkKinds.set(n[0], n[3], LinkType.ONE_WAY);
        LinkKinds.set(n[1], n[4], LinkType.ONE_WAY);
        LinkKinds.set(n[1], n[5], LinkType.ONE_WAY);
        PathWalk.Path p = walk().fromLink(n[0], n[1]);
        assertTrue(p.nodes.isEmpty());
        assertEquals(1, p.links().size());
    }

    @Test
    public void aLinkOfALoopCoversTheWholeLoopOnce() {
        MapNode[] n = nodes(4);
        oneWay(n[0], n[1], n[2], n[3], n[0]);
        PathWalk.Path p = walk().fromLink(n[1], n[2]);
        assertEquals(set(n), new HashSet<>(p.nodes));
        assertEquals(4, p.links().size());
    }

    @Test
    public void theWalkIsLinearOnALongRoad() {
        int count = 14000;
        MapNode[] n = nodes(count);
        oneWay(n);
        long t0 = System.nanoTime();
        PathWalk.Path p = walk().fromNode(n[count / 2]);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        assertEquals(count, p.nodes.size());
        assertTrue("took " + ms + " ms", ms < 1000);
    }

    private static List<MapNode> orderedForward(List<MapNode> chain, MapNode first) {
        List<MapNode> c = new ArrayList<>(chain);
        if (c.get(0) != first) Collections.reverse(c);
        return c;
    }

    @Test
    public void aFilteredWalkGoesThroughAJunctionOfLinksItDoesNotSee() {
        MapNode[] n = nodes(6);
        // n0 - n1 - n2 - n3 - n4, and n2 also goes to n5 over a link the filter hides
        oneWay(n[0], n[1], n[2], n[3], n[4]);
        LinkKinds.set(n[2], n[5], LinkType.ONE_WAY);
        assertFalse(walk().fromNode(n[1]).nodes.contains(n[3]));
        PathWalk filtered = new PathWalk(network, (a, b) -> a != n[5] && b != n[5]);
        assertEquals(set(n[0], n[1], n[2], n[3], n[4]), new HashSet<>(filtered.fromNode(n[1]).nodes));
    }
}
