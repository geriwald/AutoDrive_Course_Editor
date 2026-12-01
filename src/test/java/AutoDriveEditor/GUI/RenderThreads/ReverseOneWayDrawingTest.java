package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

import static AutoDriveEditor.XMLConfig.EditorXML.*;
import static org.junit.Assert.*;

/**
 * A Reverse + one-way pair (a one-way A to B and a reverse B to A) is drawn as one line in its
 * own colour, with the one-way and reverse arrows on it base to base. Every other link, and
 * two separate links that only overlap, keep their own colour for line and arrow.
 */
public class ReverseOneWayDrawingTest {

    private static MapNode node(int id) {
        return new MapNode(id, id * 10, 0, 0, 0, false);
    }

    private static MapNode subprio(int id) {
        MapNode n = node(id);
        n.flag = MapNode.NODE_FLAG_SUBPRIO;
        return n;
    }

    private static ConnectionDrawThread.ConnectionDrawList entry(MapNode s, MapNode t) {
        return ConnectionDrawThread.linkEntry(s, t, new Point2D.Double(s.x, s.z), new Point2D.Double(t.x, t.z), s.flag, t.flag, false, false);
    }

    @Test
    public void theDefaultReverseOneWayColourIsViolet() {
        assertEquals(new Color(0xB0, 0x61, 0xFF), DEFAULT_COLOUR_CONNECT_REVERSE_ONE_WAY);
    }

    @Test
    public void aReversePlusOneWayPairHasAVioletLineAndBothArrows() {
        MapNode a = node(1), b = node(2);
        LinkKinds.set(a, b, LinkType.REVERSE_PLUS_ONE_WAY);
        ConnectionDrawThread.ConnectionDrawList forward = entry(a, b), back = entry(b, a);
        assertEquals(colourConnectReverseOneWay, forward.lineColour);
        assertEquals(colourConnectReverseOneWay, back.lineColour);
        assertEquals("the one-way arrow keeps its colour", colourConnectRegular, forward.colour);
        assertEquals("the reverse arrow keeps its colour", colourConnectReverse, back.colour);
        assertArrayEquals(new boolean[]{true, true}, ConnectionDrawThread.pairedLinks(Arrays.asList(forward, back)));
    }

    @Test
    public void aSecondaryPairKeepsTheTargetNodeRuleForEachArrow() {
        MapNode a = node(1), b = subprio(2);
        LinkKinds.set(a, b, LinkType.REVERSE_PLUS_ONE_WAY);
        // the one-way leads into the secondary node b, the reverse into the main node a
        assertEquals(colourConnectSubprio, entry(a, b).colour);
        assertEquals(colourConnectReverse, entry(b, a).colour);
        assertEquals(colourConnectReverseOneWay, entry(a, b).lineColour);
        assertEquals(colourConnectReverseOneWay, entry(b, a).lineColour);

        MapNode c = subprio(3), d = node(4);
        LinkKinds.set(c, d, LinkType.REVERSE_PLUS_ONE_WAY);
        assertEquals(colourConnectRegular, entry(c, d).colour);
        assertEquals(colourConnectReverseSubprio, entry(d, c).colour);
    }

    @Test
    public void otherKindsDrawTheirLineInTheirOwnColour() {
        MapNode a = node(1), b = node(2), c = node(3), d = node(4), e = node(5), f = node(6);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(c, d, LinkType.TWO_WAY);
        LinkKinds.set(e, f, LinkType.REVERSE);
        for (ConnectionDrawThread.ConnectionDrawList link : Arrays.asList(entry(a, b), entry(c, d), entry(d, c), entry(e, f))) {
            assertEquals(link.colour, link.lineColour);
        }
        assertEquals(colourConnectRegular, entry(a, b).colour);
        assertEquals(colourConnectDual, entry(c, d).colour);
        assertEquals(colourConnectReverse, entry(e, f).colour);
    }

    @Test
    public void twoFacingReverseLinksStayCyan() {
        MapNode a = node(1), b = node(2);
        a.outgoing.add(b);
        b.outgoing.add(a);
        assertEquals(colourConnectReverse, entry(a, b).lineColour);
        assertEquals(colourConnectReverse, entry(b, a).lineColour);
    }

    @Test
    public void twoSeparateOverlappingLinksKeepTodaysLook() {
        // a one-way A to C passing over B, and a reverse C to B on top of it
        MapNode a = node(1), b = node(2), c = node(3);
        LinkKinds.set(a, c, LinkType.ONE_WAY);
        LinkKinds.set(c, b, LinkType.REVERSE);
        assertEquals(colourConnectRegular, entry(a, c).lineColour);
        assertEquals(colourConnectRegular, entry(a, c).colour);
        assertEquals(colourConnectReverse, entry(c, b).lineColour);
        assertEquals(colourConnectReverse, entry(c, b).colour);
    }

    @Test
    public void aMarkedLinkKeepsItsLineColour() {
        MapNode a = node(1), b = node(2);
        LinkKinds.set(a, b, LinkType.REVERSE_PLUS_ONE_WAY);
        ConnectionDrawThread.ConnectionDrawList marked = ConnectionDrawThread.marked(entry(a, b), true);
        assertTrue(marked.marked);
        assertEquals(colourConnectReverseOneWay, marked.lineColour);
        assertEquals(colourConnectRegular, marked.colour);
    }

    @Test
    public void thePairIsDrawnAsOneVioletLineWithAGreenAndACyanArrow() {
        Color line = new Color(176, 97, 255), oneWay = Color.GREEN, reverse = Color.CYAN;
        Point2D a = new Point2D.Double(20, 50), b = new Point2D.Double(220, 50);
        List<ConnectionDrawThread.ConnectionDrawList> links = Arrays.asList(
                new ConnectionDrawThread.ConnectionDrawList(a, b, oneWay, line, false, false, false, false),
                new ConnectionDrawThread.ConnectionDrawList(b, a, reverse, line, false, false, false, false));
        BufferedImage img = new BufferedImage(240, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        ConnectionDrawThread.drawLinks(g, links, 10, 20, true, 0.5f, true);
        g.dispose();
        assertEquals("the line near A", line.getRGB(), img.getRGB(50, 50));
        assertEquals("the line near B", line.getRGB(), img.getRGB(190, 50));
        // A is on the left: the reverse arrow points back to A on the left of the middle, the one-way to B on the right
        assertEquals("the one-way arrow is whole, not crossed by the line back", oneWay.getRGB(), img.getRGB(126, 50));
        assertEquals(reverse.getRGB(), img.getRGB(114, 50));
    }
}
