package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Test;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

import static org.junit.Assert.*;

/** The Detailed hover box's small drawing: the hovered node or link with one ring of neighbours, fitted to its frame. */
public class HoverSchemaTest {

    private static MapNode node(int id, double x, double z) {
        return new MapNode(id, x, 50, z, MapNode.NODE_FLAG_REGULAR, false);
    }

    private static void oneWay(MapNode a, MapNode b) {
        a.outgoing.add(b);
        b.incoming.add(a);
    }

    @Test
    public void aNodesRingIsItselfAndEveryNodeLinkedToItEitherWay() {
        MapNode n = node(1, 0, 0), out = node(2, 10, 0), in = node(3, -10, 0), rev = node(4, 0, 10), far = node(5, 20, 0);
        oneWay(n, out);
        oneWay(in, n);
        rev.outgoing.add(n);   // a reverse link into n is only in rev's list
        oneWay(out, far);
        List<MapNode> all = Arrays.asList(n, out, in, rev, far);
        assertEquals(new HashSet<>(Arrays.asList(n, out, in, rev)), HoverSchema.ringOf(n, all));
    }

    @Test
    public void aLinksRingIsBothEndsRings() {
        MapNode a = node(1, 0, 0), b = node(2, 10, 0), c = node(3, 20, 0), d = node(4, 30, 0), z = node(5, -10, 0);
        oneWay(z, a);
        oneWay(a, b);
        oneWay(b, c);
        oneWay(c, d);
        List<MapNode> all = Arrays.asList(a, b, c, d, z);
        assertEquals(new HashSet<>(Arrays.asList(z, a, b, c)), HoverSchema.ringOf(new HoverHighlight.HoveredLink(a, b), all));
    }

    @Test
    public void theFitKeepsEveryNodeInsideThePaddedFrameAndTheShape() {
        MapNode a = node(1, 100, 200), b = node(2, 140, 200), c = node(3, 120, 210);
        HoverSchema.Fit fit = HoverSchema.fit(Arrays.asList(a, b, c), 120, 80, 10);
        for (MapNode n : Arrays.asList(a, b, c)) {
            Point2D p = fit.apply(n);
            assertTrue(p.toString(), p.getX() >= 10 - 1e-9 && p.getX() <= 110 + 1e-9);
            assertTrue(p.toString(), p.getY() >= 10 - 1e-9 && p.getY() <= 70 + 1e-9);
        }
        // one scale for X and Z: 40 m across fills the 100 px width, 10 m down takes 25 px
        assertEquals(100, fit.apply(b).getX() - fit.apply(a).getX(), 1e-6);
        assertEquals(25, fit.apply(c).getY() - fit.apply(a).getY(), 1e-6);
    }

    @Test
    public void aLoneNodeSitsInTheMiddle() {
        MapNode a = node(1, 100, 200);
        Point2D p = HoverSchema.fit(Collections.singletonList(a), 120, 80, 10).apply(a);
        assertEquals(60, p.getX(), 1e-9);
        assertEquals(40, p.getY(), 1e-9);
    }

    @Test
    public void itDrawsTheLinksInTheMapsColoursAndTheNodes() {
        Color oldLink = EditorXML.colourConnectRegular, oldNode = EditorXML.colourNodeRegular;
        EditorXML.colourConnectRegular = new Color(0x10, 0xd0, 0x20);
        EditorXML.colourNodeRegular = new Color(0xe0, 0x10, 0x10);
        try {
            MapNode a = node(1, 0, 0), b = node(2, 50, 0);
            oneWay(a, b);
            BufferedImage img = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            HoverSchema.paint(g, 120, 80, new HashSet<>(Arrays.asList(a, b)), null, null);
            g.dispose();
            boolean link = false, nodeDot = false;
            for (int y = 0; y < 80; y++)
                for (int x = 0; x < 120; x++) {
                    Color c = new Color(img.getRGB(x, y), true);
                    link |= c.getGreen() > 180 && c.getRed() < 60 && c.getBlue() < 80;
                    nodeDot |= c.getRed() > 200 && c.getGreen() < 50 && c.getBlue() < 50;
                }
            assertTrue("the link in the one-way colour", link);
            assertTrue("the nodes in the node colour", nodeDot);
        } finally {
            EditorXML.colourConnectRegular = oldLink;
            EditorXML.colourNodeRegular = oldNode;
        }
    }

    @Test
    public void theGroundIsTheStartPageBannersTileWithALightGreyGrid() {
        MapNode a = node(1, 0, 0);
        BufferedImage img = new BufferedImage(200, 120, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        HoverSchema.paint(g, 200, 120, new HashSet<>(Collections.singletonList(a)), null, null);
        g.dispose();
        Color tile = AutoDriveEditor.GUI.ArtColours.TILE;
        int ground = 0, grid = 0;
        for (int y = 5; y < 115; y++)
            for (int x = 5; x < 195; x++) {
                Color c = new Color(img.getRGB(x, y), true);
                if (c.equals(tile)) ground++;
                // a grid line: lighter than the tile, grey (no green cast)
                else if (c.getRed() > tile.getRed() + 30 && Math.abs(c.getRed() - c.getGreen()) < 25 && Math.abs(c.getGreen() - c.getBlue()) < 25) grid++;
            }
        assertTrue("mostly the banner's green tile", ground > 200 * 120 / 2);
        assertTrue("light grey grid lines", grid > 150);
    }

    @Test
    public void theHeightFollowsTheWidthWithAMinimum() {
        assertEquals(80, HoverSchema.heightFor(120));
        assertEquals(150, HoverSchema.heightFor(250));
    }

    @Test
    public void theMarksGrowWithTheDrawingUpToTheMapsLargestNode() {
        HoverSchema.Marks small = HoverSchema.marks(HoverSchema.MIN_WIDTH), mid = HoverSchema.marks(160), wide = HoverSchema.marks(600);
        assertEquals(7, small.node, 1e-9);
        assertEquals("in proportion to the width", 7 * 160.0 / 120, mid.node, 1e-9);
        assertEquals(mid.node / small.node, mid.arrow / small.arrow, 1e-9);
        assertEquals(mid.node / small.node, mid.line / small.line, 1e-9);
        assertEquals(mid.node / small.node, mid.ring / small.ring, 1e-9);
        double max = AutoDriveEditor.GUI.NodeScreenSize.MAX_NODE_SIZE;
        assertEquals("never beyond the map's 13 px node", max, wide.hoveredNode, 1e-9);
        assertTrue(wide.node <= max && wide.hoveredNode <= max);
        assertTrue("the hovered node stays the larger", small.hoveredNode > small.node && wide.hoveredNode > wide.node);
    }

    private static int dotWidth(int width) {
        Color old = EditorXML.colourNodeRegular;
        EditorXML.colourNodeRegular = new Color(0xe0, 0x10, 0x10);
        try {
            MapNode a = node(1, 0, 0);
            int h = HoverSchema.heightFor(width);
            BufferedImage img = new BufferedImage(width, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            HoverSchema.paint(g, width, h, new HashSet<>(Collections.singletonList(a)), null, null);
            g.dispose();
            int minX = Integer.MAX_VALUE, maxX = -1;
            for (int x = 0; x < width; x++) {
                Color c = new Color(img.getRGB(x, h / 2), true);
                if (c.getRed() > 150 && c.getGreen() < 80) { minX = Math.min(minX, x); maxX = Math.max(maxX, x); }
            }
            return maxX - minX + 1;
        } finally {
            EditorXML.colourNodeRegular = old;
        }
    }

    @Test
    public void aWiderDrawingDrawsLargerNodes() {
        assertTrue(dotWidth(240) > dotWidth(120) + 3);
    }
}
