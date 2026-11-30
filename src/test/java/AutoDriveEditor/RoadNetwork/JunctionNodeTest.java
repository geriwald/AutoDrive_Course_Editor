package AutoDriveEditor.RoadNetwork;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Mirrors the right-of-way centre rule of AutoDrive (Specialization.lua, getWayPointsInRange).
 */
public class JunctionNodeTest {

    private static int nextId = 1;

    private static MapNode node() {
        return new MapNode(nextId++, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
    }

    /** one-way connection a -> b */
    private static void oneWay(MapNode a, MapNode b) {
        a.outgoing.add(b);
        b.incoming.add(a);
    }

    /** two-way connection a <-> b */
    private static void dual(MapNode a, MapNode b) {
        oneWay(a, b);
        oneWay(b, a);
    }

    @Test
    public void threeWayJunctionOfOneWayRoadsIsJunction() {
        MapNode centre = node();
        oneWay(node(), centre);
        oneWay(node(), centre);
        oneWay(centre, node());
        assertTrue(centre.isJunction());
    }

    @Test
    public void threeWayJunctionOfTwoWayRoadsIsJunction() {
        MapNode centre = node();
        dual(centre, node());
        dual(centre, node());
        dual(centre, node());
        // countDual == 3 is not one of the excluded cases
        assertTrue(centre.isJunction());
    }

    @Test
    public void singleToDualIsNotJunction() {
        MapNode centre = node();
        oneWay(node(), centre);   // single incoming
        dual(centre, node());     // one dual
        assertFalse(centre.isJunction());
    }

    @Test
    public void dualToSingleIsNotJunction() {
        MapNode centre = node();
        dual(centre, node());     // one dual
        oneWay(centre, node());   // single out
        // incoming is only 1 here, so the base condition (#incoming >= 2) already fails
        assertFalse(centre.isJunction());
    }

    @Test
    public void straightDualIsNotJunction() {
        MapNode centre = node();
        dual(node(), centre);
        dual(centre, node());
        assertFalse(centre.isJunction());
    }

    @Test
    public void deadEndIsNotJunction() {
        MapNode centre = node();
        dual(centre, node());
        assertFalse(centre.isJunction());
    }

    @Test
    public void plainChainNodeIsNotJunction() {
        MapNode centre = node();
        oneWay(node(), centre);
        oneWay(centre, node());
        assertFalse(centre.isJunction());
    }

    @Test
    public void isolatedNodeIsNotJunction() {
        assertFalse(node().isJunction());
    }

    @Test
    public void cacheIsInvalidatedWhenConnectionAdded() {
        MapNode centre = node();
        oneWay(node(), centre);
        oneWay(centre, node());
        assertFalse(centre.isJunction());
        oneWay(node(), centre);
        assertTrue(centre.isJunction());
    }

    @Test
    public void cacheIsInvalidatedWhenConnectionRemoved() {
        MapNode centre = node();
        MapNode a = node();
        oneWay(a, centre);
        oneWay(node(), centre);
        oneWay(centre, node());
        assertTrue(centre.isJunction());
        centre.incoming.remove(a);
        assertFalse(centre.isJunction());
    }

    @Test
    public void cacheIsInvalidatedWhenRemovedThroughIterator() {
        MapNode centre = node();
        oneWay(node(), centre);
        oneWay(node(), centre);
        oneWay(centre, node());
        assertTrue(centre.isJunction());
        java.util.Iterator<MapNode> it = centre.incoming.iterator();
        it.next();
        it.remove();
        assertFalse(centre.isJunction());
    }

    @Test
    public void cacheIsInvalidatedWhenAnotherNodesListChanges() {
        // a neighbour change must be seen even though the centre's own lists are untouched
        MapNode centre = node();
        MapNode a = node();
        MapNode b = node();
        MapNode out = node();
        oneWay(a, centre);
        oneWay(b, centre);
        oneWay(centre, out);
        assertTrue(centre.isJunction());
        long before = MapNode.getTopologyRevision();
        out.incoming.clear();
        assertTrue(MapNode.getTopologyRevision() != before);
    }

    @Test
    public void junctionResultIsCachedBetweenCalls() {
        MapNode centre = node();
        oneWay(node(), centre);
        oneWay(node(), centre);
        oneWay(centre, node());
        long rev = MapNode.getTopologyRevision();
        assertTrue(centre.isJunction());
        assertTrue(centre.isJunction());
        assertEquals(rev, MapNode.getTopologyRevision());
    }
}
