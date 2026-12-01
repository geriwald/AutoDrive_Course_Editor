package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

/** A hovered node, or a hovered link, rings the nodes it is linked to with a thinner ring. */
public class HoverHighlightTest {

    private static MapNode node(int id, double x, double z) { return new MapNode(id, x, 0, z, MapNode.NODE_FLAG_REGULAR, false); }

    private static void regular(MapNode s, MapNode e) { s.outgoing.add(e); e.incoming.add(s); }

    private static void dual(MapNode s, MapNode e) { regular(s, e); regular(e, s); }

    // a reverse link is only in the start node's outgoing list
    private static void reverse(MapNode s, MapNode e) { s.outgoing.add(e); }

    @Test
    public void aHoveredNodeRingsEveryNodeLinkedToItInEitherDirection() {
        MapNode h = node(1, 0, 0), out = node(2, 10, 0), in = node(3, -10, 0), two = node(4, 0, 10),
                revOut = node(5, 0, -10), revIn = node(6, 10, 10), far = node(7, 50, 50);
        regular(h, out);
        regular(in, h);
        dual(h, two);
        reverse(h, revOut);
        reverse(revIn, h);
        regular(out, far);
        List<MapNode> all = Arrays.asList(h, out, in, two, revOut, revIn, far);

        Set<MapNode> expected = new HashSet<>(Arrays.asList(out, in, two, revOut, revIn));
        assertEquals(expected, HoverHighlight.neighboursOf(h, null, all));
    }

    @Test
    public void nothingHoveredRingsNothing() {
        MapNode a = node(1, 0, 0), b = node(2, 10, 0);
        regular(a, b);
        assertTrue(HoverHighlight.neighboursOf(null, null, Arrays.asList(a, b)).isEmpty());
        assertFalse(HoverHighlight.isNeighbour(b, null, null));
    }

    @Test
    public void aHoveredLinkRingsItsTwoEnds() {
        MapNode a = node(1, 0, 0), b = node(2, 10, 0), c = node(3, 20, 0);
        regular(a, b);
        regular(b, c);
        HoverHighlight.HoveredLink link = new HoverHighlight.HoveredLink(a, b);
        assertEquals(new HashSet<>(Arrays.asList(a, b)), HoverHighlight.neighboursOf(null, link, Arrays.asList(a, b, c)));
    }

    @Test
    public void aHoveredLinkIsTheClosestLinkToThePointer() {
        MapNode a = node(1, 0, 0), b = node(2, 100, 0), c = node(3, 0, 1), d = node(4, 100, 1);
        regular(a, b);
        regular(c, d);
        List<MapNode> all = Arrays.asList(a, b, c, d);
        HoverHighlight.HoveredLink link = HoverHighlight.linkUnderPointer(null, all, 50, 0.6);
        assertNotNull(link);
        assertTrue("the pointer is nearer c-d", link.joins(c, d));
        assertNull("far from every link", HoverHighlight.linkUnderPointer(null, all, 50, 5));
    }

    @Test
    public void aHoveredNodeWinsOverTheLinkUnderIt() {
        MapNode a = node(1, 0, 0), b = node(2, 100, 0);
        regular(a, b);
        assertNull(HoverHighlight.linkUnderPointer(a, Arrays.asList(a, b), 0.1, 0));
    }

    @Test
    public void aHoveredLinkMarksBothHalvesOfItsPairOnly() {
        MapNode a = node(1, 0, 0), b = node(2, 10, 0), c = node(3, 20, 0);
        HoverHighlight.HoveredLink link = new HoverHighlight.HoveredLink(a, b);
        assertTrue(ConnectionDrawThread.isMarked(a, b, null, link, false, false));
        assertTrue(ConnectionDrawThread.isMarked(b, a, null, link, false, false));
        assertFalse(ConnectionDrawThread.isMarked(b, c, null, link, false, false));
    }

    @Test
    public void theNeighbourRingIsThinnerThanTheHoveredRing() {
        for (double size : new double[]{3, 5, 11, 30, 60}) {
            double hovered = SelectionHighlight.ringStroke(size), neighbour = HoverHighlight.neighbourRingStroke(size);
            assertTrue("size " + size + ": " + neighbour + " vs " + hovered, neighbour < hovered);
            assertTrue("still visible at size " + size, neighbour >= 1);
        }
    }

    @Test
    public void theNeighbourRingHugsTheNodeWithoutCoveringIt() {
        for (double size : new double[]{7, 11, 30}) {
            double stroke = HoverHighlight.neighbourRingStroke(size);
            double inner = SelectionHighlight.ringRadius(size, stroke) - stroke / 2;
            assertTrue(inner >= size / 2 - 1e-6);
        }
    }

    @Test
    public void theNeighbourRingStaysInsideTheHoveredRingAndWithin1Point6TimesASmallNode() {
        for (double size : new double[]{3, 5, 7, 11, 13, 30}) {
            double neighbour = SelectionHighlight.ringOuterRadius(size, HoverHighlight.neighbourRingStroke(size));
            assertTrue(neighbour <= SelectionHighlight.ringOuterRadius(size, SelectionHighlight.ringStroke(size)));
            if (size <= 7) assertTrue("size " + size, 2 * neighbour / size <= 1.6 + 1e-6);
        }
    }

    @Test
    public void atFullSizeTheNeighbourRingIsHalfTheHoveredRing() {
        for (double size : new double[]{13, 30}) {
            assertEquals(SelectionHighlight.ringStroke(size) / 2, HoverHighlight.neighbourRingStroke(size), 1e-9);
        }
    }
}
