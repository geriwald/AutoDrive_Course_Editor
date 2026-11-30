package AutoDriveEditor.GUI;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

/**
 * Draws the map image behind the network.
 *
 * X11 and XRender take signed 16-bit device coordinates. At high zoom the whole map
 * image spans far more than 32767 pixels (2048 px x 30 = 61440), and with the XRender
 * pipeline Java then draws nothing at all for views past the middle of the map, so the
 * background showed white. When the whole image would leave that range, only the part
 * of the image under the panel is drawn, with the same scale and position.
 */
public final class MapBackground {

    private static final double DEVICE_LIMIT = Short.MAX_VALUE;

    /** The part of the image to draw and where it goes on the panel. */
    public static final class Placement {
        public final Rectangle source;
        public final AffineTransform transform;

        Placement(Rectangle source, AffineTransform transform) {
            this.source = source;
            this.transform = transform;
        }
    }

    private MapBackground() {}

    public static Placement place(int imageWidth, int imageHeight, double zoom, double offsetX, double offsetY, int panelWidth, int panelHeight) {
        boolean fits = Math.abs(offsetX * zoom) < DEVICE_LIMIT && Math.abs((imageWidth - offsetX) * zoom) < DEVICE_LIMIT
                && Math.abs(offsetY * zoom) < DEVICE_LIMIT && Math.abs((imageHeight - offsetY) * zoom) < DEVICE_LIMIT;
        AffineTransform transform = new AffineTransform();
        transform.scale(zoom, zoom);
        if (fits) {
            transform.translate(-offsetX, -offsetY);
            return new Placement(new Rectangle(0, 0, imageWidth, imageHeight), transform);
        }
        // one spare source pixel on each side, so partly visible edge pixels are drawn too
        int x1 = clamp((int) Math.floor(offsetX) - 1, imageWidth);
        int y1 = clamp((int) Math.floor(offsetY) - 1, imageHeight);
        int x2 = clamp((int) Math.ceil(offsetX + panelWidth / zoom) + 1, imageWidth);
        int y2 = clamp((int) Math.ceil(offsetY + panelHeight / zoom) + 1, imageHeight);
        transform.translate(x1 - offsetX, y1 - offsetY);
        return new Placement(new Rectangle(x1, y1, Math.max(1, x2 - x1), Math.max(1, y2 - y1)), transform);
    }

    public static void draw(Graphics2D g, BufferedImage image, double zoom, double offsetX, double offsetY, int panelWidth, int panelHeight) {
        Placement p = place(image.getWidth(), image.getHeight(), zoom, offsetX, offsetY, panelWidth, panelHeight);
        boolean whole = p.source.x == 0 && p.source.y == 0 && p.source.width == image.getWidth() && p.source.height == image.getHeight();
        BufferedImage part = whole ? image : image.getSubimage(p.source.x, p.source.y, p.source.width, p.source.height);
        g.drawImage(part, p.transform, null);
    }

    private static int clamp(int v, int max) {
        return Math.max(0, Math.min(v, max));
    }
}
