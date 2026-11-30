package AutoDriveEditor.GUI.Checks;

import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * The warning badge drawn on flagged nodes: the editor's overlap warning icon, recoloured by
 * severity (error red, warning yellow as before, info blue), one per node.
 */
public final class CheckBadges {

    public static final Color ERROR = new Color(0xd2, 0x48, 0x3e), INFO = new Color(0x3d, 0x7f, 0xc4);

    private CheckBadges() {}

    /**
     * The badge a node shows: the worst of what the checks found, of the overlap mark left by a
     * scan and of the old Y = -1 badge; null when it shows none.
     */
    public static CheckStatus severity(NodeFindings findings, boolean overlapMarked, boolean heightMinusOne) {
        CheckStatus s = findings == null ? null : findings.severity;
        if (overlapMarked || heightMinusOne) s = s == null ? CheckStatus.WARNING : CheckStatus.worst(s, CheckStatus.WARNING);
        return s;
    }

    /** The icon with its yellow body painted in {@code colour}, edges blended; dark pixels and every alpha kept. */
    public static BufferedImage tint(BufferedImage icon, Color colour) {
        BufferedImage out = new BufferedImage(icon.getWidth(), icon.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < icon.getHeight(); y++) {
            for (int x = 0; x < icon.getWidth(); x++) {
                int argb = icon.getRGB(x, y);
                int a = argb >>> 24, r = (argb >> 16) & 0xff, g = (argb >> 8) & 0xff, b = argb & 0xff;
                // how much of the pixel is the yellow body (anti-aliased edges are part yellow, part dark)
                double t = Math.max(0, Math.min(1, (Math.min(r, g) - b) / 252.0));
                int nr = (int) Math.round(t * colour.getRed() + (1 - t) * b);
                int ng = (int) Math.round(t * colour.getGreen() + (1 - t) * b);
                int nb = (int) Math.round(t * colour.getBlue() + (1 - t) * b);
                out.setRGB(x, y, (a << 24) | (nr << 16) | (ng << 8) | nb);
            }
        }
        return out;
    }

    /** How opaque a badge stays while the checks are being run again. */
    public static final float STALE_ALPHA = 0.4f;

    /** The badge while its checks are out of date: grey and translucent. */
    public static BufferedImage stale(BufferedImage badge) {
        BufferedImage out = new BufferedImage(badge.getWidth(), badge.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < badge.getHeight(); y++) {
            for (int x = 0; x < badge.getWidth(); x++) {
                int argb = badge.getRGB(x, y);
                int a = Math.round((argb >>> 24) * STALE_ALPHA);
                int grey = (int) Math.round(0.3 * ((argb >> 16) & 0xff) + 0.59 * ((argb >> 8) & 0xff) + 0.11 * (argb & 0xff));
                out.setRGB(x, y, a == 0 ? 0 : (a << 24) | (grey << 16) | (grey << 8) | grey);
            }
        }
        return out;
    }
}
