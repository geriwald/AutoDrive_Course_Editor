package AutoDriveEditor.GUI;

import org.junit.Test;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import static org.junit.Assert.*;

public class MapBackgroundTest {

    private static final int W = 1600, H = 900, MAP = 2048;
    // X11/XRender device coordinates are signed 16-bit
    private static final double DEVICE_LIMIT = Short.MAX_VALUE;

    private static double offset(double relativeCentre, int panel, double zoom) {
        double half = panel * 0.5 / (zoom * MAP);
        double rc = Math.max(half, Math.min(relativeCentre, 1 - half));
        return rc * MAP - (panel / zoom) / 2;
    }

    @Test
    public void staysInsideSixteenBitDeviceCoordinatesEverywhereAtMaxZoom() {
        double zoom = 30;
        for (int iy = 0; iy <= 20; iy++) {
            for (int ix = 0; ix <= 20; ix++) {
                MapBackground.Placement p = MapBackground.place(MAP, MAP, zoom, offset(ix / 20.0, W, zoom), offset(iy / 20.0, H, zoom), W, H);
                Rectangle2D drawn = p.transform.createTransformedShape(new Rectangle(0, 0, p.source.width, p.source.height)).getBounds2D();
                String at = ix / 20.0 + "," + iy / 20.0 + " -> " + drawn;
                assertTrue(at, drawn.getMinX() >= -DEVICE_LIMIT && drawn.getMaxX() <= DEVICE_LIMIT);
                assertTrue(at, drawn.getMinY() >= -DEVICE_LIMIT && drawn.getMaxY() <= DEVICE_LIMIT);
                assertTrue("covers the panel " + at, drawn.contains(new Rectangle(0, 0, W, H)));
            }
        }
    }

    @Test
    public void keepsTheWholeImageWhenItFitsTheDeviceRange() {
        MapBackground.Placement p = MapBackground.place(MAP, MAP, 2, offset(0.5, W, 2), offset(0.5, H, 2), W, H);
        assertEquals(new Rectangle(0, 0, MAP, MAP), p.source);
    }

    @Test
    public void drawsTheSamePixelsAsTheFullImageTransform() {
        BufferedImage map = new BufferedImage(MAP, MAP, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < MAP; y++) for (int x = 0; x < MAP; x++) map.setRGB(x, y, (x * 7919) ^ (y * 104729));
        for (double zoom : new double[]{1, 4.7, 30}) {
            for (double c : new double[]{0.1, 0.37, 0.5, 0.83, 1.0}) {
                double ox = offset(c, W, zoom), oy = offset(1 - c, H, zoom);
                BufferedImage expected = render(g -> {
                    AffineTransform t = new AffineTransform();
                    t.scale(zoom, zoom);
                    t.translate(-ox, -oy);
                    g.drawImage(map, t, null);
                });
                BufferedImage actual = render(g -> MapBackground.draw(g, map, zoom, ox, oy, W, H));
                for (int y = 0; y < H; y += 3)
                    for (int x = 0; x < W; x += 3)
                        assertEquals("zoom " + zoom + " centre " + c + " at " + x + "," + y, expected.getRGB(x, y), actual.getRGB(x, y));
            }
        }
    }

    private interface Painter { void paint(Graphics2D g); }

    private static BufferedImage render(Painter p) {
        BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        p.paint(g);
        g.dispose();
        return out;
    }
}
