package AutoDriveEditor.GUI.StartPage;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Square thumbnails of the map images, cached by path and modification time so a
 * re-imported map image gets a fresh thumbnail. The source PNGs are about 5 MB at
 * 2048 px, so they are decoded with subsampling and must be loaded off the EDT.
 */
public final class ThumbnailCache {

    private final int size;
    private final Map<String, BufferedImage> cache = new ConcurrentHashMap<>();

    public ThumbnailCache(int size) {
        this.size = size;
    }

    public static String cacheKey(File image) {
        return image.getAbsolutePath() + "@" + image.lastModified();
    }

    /** The default location the editor stores an imported map image in, next to the jar. */
    public static File mapImageFile(String baseLocation, String mapName) {
        if (mapName == null) return null;
        String base = baseLocation != null ? baseLocation : "./";
        return new File(base + "mapImages/" + mapName + "/" + mapName + ".png");
    }

    /** Returns the cached thumbnail or decodes it; null when there is no readable image. */
    public BufferedImage load(File image) {
        if (image == null || !image.isFile()) return null;
        String key = cacheKey(image);
        BufferedImage cached = cache.get(key);
        if (cached != null) return cached;
        BufferedImage thumb = decode(image);
        if (thumb != null) {
            // drop thumbnails of older versions of the same file
            cache.keySet().removeIf(k -> k.startsWith(image.getAbsolutePath() + "@"));
            cache.put(key, thumb);
        }
        return thumb;
    }

    private BufferedImage decode(File image) {
        try (ImageInputStream in = ImageIO.createImageInputStream(image)) {
            if (in == null) return null;
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int width = reader.getWidth(0);
                // read about twice the target size, then smooth-scale the rest of the way
                int step = Math.max(1, width / (size * 2));
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                BufferedImage source = reader.read(0, param);
                return scale(source);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private BufferedImage scale(BufferedImage source) {
        BufferedImage thumb = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = thumb.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(source, 0, 0, size, size, null);
        g.dispose();
        return thumb;
    }
}
