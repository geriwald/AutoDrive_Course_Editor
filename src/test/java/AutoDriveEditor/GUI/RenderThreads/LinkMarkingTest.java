package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Collections;

import static org.junit.Assert.*;

/** Hovered and selected nodes mark their links with a thin white edge (option B of the link highlight board). */
public class LinkMarkingTest {

    private static MapNode node(int id) { return new MapNode(id, id * 10, 0, 0, 0, false); }

    @Test
    public void aHoveredNodeMarksEveryLinkTouchingIt() {
        MapNode a = node(1), b = node(2), c = node(3);
        assertTrue(ConnectionDrawThread.isMarked(a, b, a, null, false, false));
        assertTrue(ConnectionDrawThread.isMarked(b, a, a, null, false, false));
        assertFalse(ConnectionDrawThread.isMarked(b, c, a, null, false, false));
    }

    @Test
    public void theSelectionMarksOnlyTheLinksBetweenTwoSelectedNodes() {
        MapNode a = node(1), b = node(2);
        assertTrue(ConnectionDrawThread.isMarked(a, b, null, null, true, true));
        assertFalse(ConnectionDrawThread.isMarked(a, b, null, null, true, false));
        assertFalse(ConnectionDrawThread.isMarked(a, b, null, null, false, false));
    }

    private static int whiteAt(boolean marked, int dy) {
        BufferedImage img = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, 200, 100);
        ConnectionDrawThread.ConnectionDrawList link = new ConnectionDrawThread.ConnectionDrawList(
                new Point2D.Double(20, 50), new Point2D.Double(180, 50), Color.GREEN, false, false, false, marked);
        ConnectionDrawThread.drawLinks(g, Collections.singletonList(link), 13, 18, true, 1f, true);
        g.dispose();
        return img.getRGB(60, 50 + dy) & 0xffffff;
    }

    @Test
    public void aMarkedLinkKeepsItsColourInsideAThinWhiteEdge() {
        assertEquals("the link keeps its colour", Color.GREEN.getRGB() & 0xffffff, whiteAt(true, 0));
        int edge = whiteAt(true, 2);
        assertTrue("a white edge beside it: " + Integer.toHexString(edge), (edge >> 16 & 0xff) > 200 && (edge >> 8 & 0xff) > 200 && (edge & 0xff) > 200);
        assertEquals("an unmarked link has no edge", 0, whiteAt(false, 2));
    }
}
