package AutoDriveEditor.Tools.TestTrack;

import org.junit.Test;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import static org.junit.Assert.*;

/** Choosing the area: free cells only, the hub nearest the spawn, mirrored as needed. */
public class FlatAreaFinderTest {

    // a 200 m map, 2 m per pixel, world -100..100
    private static FlatAreaFinder empty() { return new FlatAreaFinder(101, 200); }

    private static final Rectangle2D LOCAL = new Rectangle2D.Double(0, 0, 40, 20);

    private static void assertFree(FlatAreaFinder f, Rectangle2D area) {
        for (double x = area.getMinX(); x <= area.getMaxX(); x += 1) {
            for (double z = area.getMinY(); z <= area.getMaxY(); z += 1) assertFalse(x + "," + z, f.isBlocked(x, z));
        }
    }

    @Test
    public void theHubLandsOnTheSpawnWhenNothingIsInTheWay() {
        FlatAreaFinder.Result r = empty().find(LOCAL, new Point2D.Double(5, 5), new Point2D.Double(11, 21));
        assertNotNull(r);
        assertEquals(0, r.hubDistance, 1e-9);
        Point2D hub = r.placement.world(new Point2D.Double(5, 5));
        assertEquals(11, hub.getX(), 1e-9);
        assertEquals(21, hub.getY(), 1e-9);
    }

    @Test
    public void theAreaKeepsClearOfABlockedDiskAndPutsItsHubOnTheSpawnSide() {
        FlatAreaFinder f = empty();
        f.blockDisk(0, 0, 30);
        // the hub is a corner of the layout: the layout is mirrored so that corner faces the spawn
        FlatAreaFinder.Result r = f.find(LOCAL, new Point2D.Double(0, 0), new Point2D.Double(0, 0));
        assertNotNull(r);
        Rectangle2D area = r.placement.worldBounds();
        assertFree(f, area);
        Point2D hub = r.placement.world(new Point2D.Double(0, 0));
        assertEquals(r.hubDistance, hub.distance(0, 0), 1e-9);
        assertTrue(r.hubDistance >= 30 && r.hubDistance < 36);
    }

    @Test
    public void theMirrorIsChosenToBringTheHubNearest() {
        // the spawn is at the map's west edge: the hub must be on the rectangle's west side
        FlatAreaFinder f = empty();
        f.blockEdge(10);
        FlatAreaFinder.Result r = f.find(LOCAL, new Point2D.Double(40, 10), new Point2D.Double(-100, 0));
        Point2D hub = r.placement.world(new Point2D.Double(40, 10));
        assertEquals(r.placement.worldBounds().getMinX(), hub.getX(), 1e-9);
        assertTrue(r.placement.flipX);
    }

    @Test
    public void nothingFitsInATooSmallMap() {
        assertNull(empty().find(new Rectangle2D.Double(0, 0, 300, 10), new Point2D.Double(0, 0), new Point2D.Double(0, 0)));
        FlatAreaFinder f = empty();
        f.blockDisk(0, 0, 200);
        assertNull(f.find(LOCAL, new Point2D.Double(0, 0), new Point2D.Double(0, 0)));
    }

    @Test
    public void heightmapPixelsOffTheCommonValueAreBlocked() {
        BufferedImage img = new BufferedImage(101, 101, BufferedImage.TYPE_USHORT_GRAY);
        for (int j = 0; j < 101; j++) for (int i = 0; i < 101; i++) img.getRaster().setSample(i, j, 0, 17219);
        img.getRaster().setSample(50, 60, 0, 17224);
        FlatAreaFinder f = FlatAreaFinder.fromHeightmap(img, 200, 0);
        assertEquals(17219, f.flatValue());
        assertTrue(f.isBlocked(0, 20));
        assertFalse(f.isBlocked(0, 18));
        assertFalse(FlatAreaFinder.fromHeightmap(img, 200, 5).isBlocked(0, 20));
    }

    @Test
    public void aPolygonBlocksItsInsideAndItsMargin() {
        FlatAreaFinder f = empty();
        f.blockPolygon(new double[]{-20, 20, 20, -20}, new double[]{-20, -20, 20, 20}, 6);
        assertTrue(f.isBlocked(0, 0));
        assertTrue(f.isBlocked(24, 0));
        assertFalse(f.isBlocked(30, 0));
    }
}
