package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.awt.geom.Point2D;

import static AutoDriveEditor.XMLConfig.EditorXML.*;
import static org.junit.Assert.*;

public class OppositeLinkDrawingTest {

    private static MapNode node(int id) {
        return new MapNode(id, id * 10, 0, 0, 0, false);
    }

    private static ConnectionDrawThread.ConnectionDrawList entry(MapNode s, MapNode t) {
        return ConnectionDrawThread.linkEntry(s, t, new Point2D.Double(s.x, s.z), new Point2D.Double(t.x, t.z), s.flag, t.flag, false, false);
    }

    @Test
    public void aOneWayWithAReverseLinkBackDrawsBothDirections() {
        MapNode a = node(1), b = node(2);
        a.outgoing.add(b);
        b.incoming.add(a);
        b.outgoing.add(a);
        ConnectionDrawThread.ConnectionDrawList forward = entry(a, b), back = entry(b, a);
        assertNotNull("the one-way side was not drawn", forward);
        assertNotNull(back);
        assertEquals(colourConnectRegular, forward.colour);
        assertEquals(colourConnectReverse, back.colour);
        assertFalse(forward.isDual);
        assertFalse(back.isDual);
    }

    @Test
    public void twoReverseLinksInOppositeDirectionsAreDrawn() {
        MapNode a = node(1), b = node(2);
        a.outgoing.add(b);
        b.outgoing.add(a);
        assertEquals(colourConnectReverse, entry(a, b).colour);
        assertEquals(colourConnectReverse, entry(b, a).colour);
        assertArrayEquals(new boolean[]{true, true}, ConnectionDrawThread.pairedLinks(java.util.Arrays.asList(entry(a, b), entry(b, a))));
    }

    @Test
    public void aOneWayAndAReverseBackPairUpForCentredArrows() {
        MapNode a = node(1), b = node(2);
        a.outgoing.add(b);
        b.incoming.add(a);
        b.outgoing.add(a);
        assertArrayEquals(new boolean[]{true, true}, ConnectionDrawThread.pairedLinks(java.util.Arrays.asList(entry(a, b), entry(b, a))));
    }

    @Test
    public void plainLinksKeepTheirLook() {
        MapNode a = node(1), b = node(2), c = node(3);
        a.outgoing.add(b);
        b.incoming.add(a);
        b.outgoing.add(c);
        c.incoming.add(b);
        c.outgoing.add(b);
        b.incoming.add(c);
        assertEquals(colourConnectRegular, entry(a, b).colour);
        assertTrue(entry(b, c).isDual);
        assertEquals(colourConnectDual, entry(b, c).colour);
    }
}
