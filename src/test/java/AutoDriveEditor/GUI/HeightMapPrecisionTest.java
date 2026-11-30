package AutoDriveEditor.GUI;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.*;
import java.awt.image.BufferedImage;

import static AutoDriveEditor.GUI.MapPanel.getYValueFromHeightMap;
import static AutoDriveEditor.GUI.MapPanel.worldToHeightMapPixel;
import static org.junit.Assert.assertEquals;

public class HeightMapPrecisionTest {

    @Before
    public void setUp() {
        System.setProperty("java.awt.headless", "true");
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapImage.heightMapScale = 1;
        MapImage.heightMapHeightScale = MapImage.DEFAULT_HEIGHTMAP_HEIGHT_SCALE;
        MapPanel.mapScale = 1;
    }

    @After
    public void tearDown() {
        MapImage.pdaImage = null;
        MapImage.heightMapImage = null;
        MapImage.heightMapImage16bit = null;
        MapImage.heightmapType = null;
        MapImage.heightMapHeightScale = MapImage.DEFAULT_HEIGHTMAP_HEIGHT_SCALE;
    }

    private static void load16bitHeightMap(int size) {
        BufferedImage grey = new BufferedImage(size, size, BufferedImage.TYPE_USHORT_GRAY);
        // raw values from a real FS25 terrain.heightmap.png (2049 px, map heightScale 255)
        grey.getRaster().setSample(1198, 373, 0, 8132);
        grey.getRaster().setSample(1198, 372, 0, 8139);
        MapImage.heightMapImage16bit = grey;
        MapImage.heightMapImage = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = MapImage.heightMapImage.createGraphics();
        g.drawImage(grey, 0, 0, null);
        g.dispose();
        MapImage.heightmapType = MapImage.HeightmapFormat.USHORT_GREY;
    }

    @Test
    public void defaultHeightScaleIs255() {
        assertEquals(255.0, MapImage.DEFAULT_HEIGHTMAP_HEIGHT_SCALE, 0.0);
    }

    @Test
    public void heightMapPixelsSpanTheMapEdgeToEdge() {
        // a 2049 px heightmap covers a 2048 m map, one sample per metre
        assertEquals(0, worldToHeightMapPixel(-1024, 2048, 2049));
        assertEquals(1024, worldToHeightMapPixel(0, 2048, 2049));
        assertEquals(2048, worldToHeightMapPixel(1024, 2048, 2049));
        assertEquals(1198, worldToHeightMapPixel(174, 2048, 2049));
        assertEquals(373, worldToHeightMapPixel(-651, 2048, 2049));
        assertEquals(373, worldToHeightMapPixel(-650.6, 2048, 2049));
    }

    @Test
    public void heightMapPixelsAreClampedToTheImage() {
        assertEquals(0, worldToHeightMapPixel(-5000, 2048, 2049));
        assertEquals(2048, worldToHeightMapPixel(5000, 2048, 2049));
    }

    @Test
    public void largerMapsScaleThePixelMapping() {
        // 4x map: 4096 m with a 4097 px heightmap
        assertEquals(2222, worldToHeightMapPixel(174, 4096, 4097));
    }

    @Test
    public void sixteenBitHeightMapUsesFullPrecision() {
        load16bitHeightMap(2049);
        // 8132 / 65535 * 255 = 31.6420...
        assertEquals(31.642, getYValueFromHeightMap(174, -651), 0.0005);
    }

    @Test
    public void sixteenBitHeightMapUsesTheHeightScale() {
        load16bitHeightMap(2049);
        MapImage.heightMapHeightScale = 300;
        // 8132 / 65535 * 300 = 37.2259...
        assertEquals(37.226, getYValueFromHeightMap(174, -651), 0.0005);
    }

    @Test
    public void rgbHeightMapKeepsTheRedGreenEncoding() {
        MapImage.heightMapImage = new BufferedImage(2049, 2049, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = MapImage.heightMapImage.createGraphics();
        g.setColor(new Color(100, 50, 0));
        g.fillRect(0, 0, 2049, 2049);
        g.dispose();
        MapImage.heightmapType = MapImage.HeightmapFormat.BYTE;
        // ((100 << 8) + 50) / 256 = 100.1953125, rounded to 3 decimals
        assertEquals(100.195, getYValueFromHeightMap(174, -651), 0.0);
    }
}
