package AutoDriveEditor.GUI.RenderThreads;

import org.junit.Test;

import java.awt.*;
import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class LinkPairingTest {

    private static ConnectionDrawThread.ConnectionDrawList link(Point2D a, Point2D b, boolean dual) {
        return new ConnectionDrawThread.ConnectionDrawList(a, b, Color.GREEN, dual, false, false);
    }

    private final Point2D a = new Point2D.Double(0, 0), b = new Point2D.Double(100, 0), c = new Point2D.Double(0, 100);

    @Test
    public void aOneWayLinkWithAnotherOneWayBackIsPaired() {
        List<ConnectionDrawThread.ConnectionDrawList> links = Arrays.asList(link(a, b, false), link(b, a, false), link(a, c, false));
        assertArrayEquals(new boolean[]{true, true, false}, ConnectionDrawThread.pairedLinks(links));
    }

    @Test
    public void dualLinksAreNeverPaired() {
        List<ConnectionDrawThread.ConnectionDrawList> links = Arrays.asList(link(a, b, true), link(b, a, true));
        assertArrayEquals(new boolean[]{false, false}, ConnectionDrawThread.pairedLinks(links));
    }

    @Test
    public void aLoneLinkIsNotPaired() {
        assertArrayEquals(new boolean[]{false}, ConnectionDrawThread.pairedLinks(Arrays.asList(link(a, b, false))));
    }

    private static AutoDriveEditor.RoadNetwork.MapNode node(int id) {
        return new AutoDriveEditor.RoadNetwork.MapNode(id, id * 10, 0, 0, 0, false);
    }

    private static ConnectionDrawThread.ConnectionDrawList entry(AutoDriveEditor.RoadNetwork.MapNode s, AutoDriveEditor.RoadNetwork.MapNode t) {
        return ConnectionDrawThread.linkEntry(s, t, new Point2D.Double(s.x, s.z), new Point2D.Double(t.x, t.z), s.flag, t.flag, false, false);
    }

    @Test
    public void aOneWayAndAReverseTheOtherWayMeetBaseToBaseInTheirOwnColours() {
        AutoDriveEditor.RoadNetwork.MapNode a = node(1), b = node(2);
        // a -> b forward (b knows a as incoming), b -> a reverse (a does not)
        a.outgoing.add(b);
        b.incoming.add(a);
        b.outgoing.add(a);
        ConnectionDrawThread.ConnectionDrawList forward = entry(a, b), back = entry(b, a);
        assertNotNull("the forward one-way is drawn", forward);
        assertNotNull("the reverse one is drawn", back);
        assertFalse(forward.isDual);
        assertFalse(back.isDual);
        assertEquals(AutoDriveEditor.XMLConfig.EditorXML.colourConnectRegular, forward.colour);
        assertEquals(AutoDriveEditor.XMLConfig.EditorXML.colourConnectReverse, back.colour);
        assertArrayEquals(new boolean[]{true, true}, ConnectionDrawThread.pairedLinks(Arrays.asList(forward, back)));
    }

    @Test
    public void twoReverseLinksTheOppositeWayAreDrawnAndPaired() {
        AutoDriveEditor.RoadNetwork.MapNode a = node(1), b = node(2);
        a.outgoing.add(b);
        b.outgoing.add(a);
        ConnectionDrawThread.ConnectionDrawList there = entry(a, b), back = entry(b, a);
        assertNotNull(there);
        assertNotNull(back);
        assertEquals(AutoDriveEditor.XMLConfig.EditorXML.colourConnectReverse, there.colour);
        assertEquals(AutoDriveEditor.XMLConfig.EditorXML.colourConnectReverse, back.colour);
        assertArrayEquals(new boolean[]{true, true}, ConnectionDrawThread.pairedLinks(Arrays.asList(there, back)));
    }
}
