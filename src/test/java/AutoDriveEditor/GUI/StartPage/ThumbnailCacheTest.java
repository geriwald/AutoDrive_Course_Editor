package AutoDriveEditor.GUI.StartPage;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import static org.junit.Assert.*;

public class ThumbnailCacheTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private File writePng(File f, int size) throws IOException {
        assertTrue(f.getParentFile().mkdirs() || f.getParentFile().isDirectory());
        ImageIO.write(new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB), "png", f);
        return f;
    }

    @Test
    public void cacheKeyChangesWithTheFileModificationTime() throws IOException {
        File png = writePng(new File(tmp.getRoot(), "a.png"), 8);
        assertTrue(png.setLastModified(1_600_000_000_000L));
        String first = ThumbnailCache.cacheKey(png);
        assertEquals(first, ThumbnailCache.cacheKey(png));

        assertTrue(png.setLastModified(1_600_000_060_000L));
        String second = ThumbnailCache.cacheKey(png);

        assertNotEquals(first, second);
        assertTrue(second.startsWith(png.getAbsolutePath()));
        assertTrue(second.endsWith("@1600000060000"));
    }

    @Test
    public void cacheKeyDiffersBetweenFiles() throws IOException {
        File a = writePng(new File(tmp.getRoot(), "a.png"), 8);
        File b = writePng(new File(tmp.getRoot(), "b.png"), 8);
        assertTrue(a.setLastModified(1_600_000_000_000L));
        assertTrue(b.setLastModified(1_600_000_000_000L));
        assertNotEquals(ThumbnailCache.cacheKey(a), ThumbnailCache.cacheKey(b));
    }

    @Test
    public void resolvesTheMapImageNextToTheJar() {
        String base = tmp.getRoot().getAbsolutePath() + File.separator;
        File expected = new File(base + "mapImages/Les_Alpes/Les_Alpes.png");
        assertEquals(expected, ThumbnailCache.mapImageFile(base, "Les_Alpes"));
        assertNull(ThumbnailCache.mapImageFile(base, null));
    }

    @Test
    public void loadsAScaledThumbnailAndCachesIt() throws IOException {
        File png = writePng(new File(tmp.getRoot(), "mapImages/M/M.png"), 512);
        ThumbnailCache cache = new ThumbnailCache(128);

        BufferedImage thumb = cache.load(png);

        assertNotNull(thumb);
        assertEquals(128, thumb.getWidth());
        assertEquals(128, thumb.getHeight());
        assertSame(thumb, cache.load(png));
    }

    @Test
    public void reloadsWhenTheImageChanges() throws IOException {
        File png = writePng(new File(tmp.getRoot(), "m.png"), 256);
        assertTrue(png.setLastModified(1_600_000_000_000L));
        ThumbnailCache cache = new ThumbnailCache(64);
        BufferedImage first = cache.load(png);

        writePng(png, 256);
        assertTrue(png.setLastModified(1_600_000_120_000L));

        assertNotSame(first, cache.load(png));
    }

    @Test
    public void missingImageGivesNoThumbnail() {
        ThumbnailCache cache = new ThumbnailCache(64);
        assertNull(cache.load(new File(tmp.getRoot(), "none.png")));
        assertNull(cache.load(null));
    }
}
