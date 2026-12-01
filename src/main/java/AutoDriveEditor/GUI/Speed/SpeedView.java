package AutoDriveEditor.GUI.Speed;

import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.HoverRow;
import AutoDriveEditor.Locale.LocaleManager;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static AutoDriveEditor.XMLConfig.EditorXML.bSpeedView;

/**
 * The speed view: each node drawn in the colour of AutoDrive's corner speed there. The speeds come
 * from the checks' background pass ({@code ChecksRunner.speedOf}); this class turns them into node
 * images and the hover box row.
 */
public final class SpeedView {

    // node images by size and colour (render thread, EDT); a few dozen colours, a few sizes as the zoom changes
    private static final int MAX_IMAGES = 1024;
    private static final Map<Long, BufferedImage> images = new ConcurrentHashMap<>();

    private SpeedView() {}

    /** @return true while the map shows the speed view (View › Speed View) */
    public static boolean isOn() { return bSpeedView; }

    /** @return the node colour for this speed, from the speed in whole km/h so few colours exist */
    public static Color colourOf(NodeSpeed speed) {
        return SpeedRamp.colourOf(speed.isUnlimited() ? speed.kmh : Math.round(speed.kmh));
    }

    /** A node of this colour at this size in pixels: a disc with a thin dark edge so light colours read on any ground. */
    public static BufferedImage nodeImage(Color colour, int size) {
        if (images.size() > MAX_IMAGES) images.clear();
        return images.computeIfAbsent(((long) size << 32) | (colour.getRGB() & 0xffffffffL), k -> draw(colour, size));
    }

    private static BufferedImage draw(Color colour, int size) {
        BufferedImage image = new BufferedImage(Math.max(1, size), Math.max(1, size), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(colour);
        g.fill(new Ellipse2D.Double(0, 0, size, size));
        // below 5 px the edge would eat the colour
        if (size >= 5) {
            float edge = Math.max(1f, size / 9f);
            g.setStroke(new BasicStroke(edge));
            // a dark fill (3 km/h) gets a light edge, or it would vanish on dark ground
            double luma = 0.299 * colour.getRed() + 0.587 * colour.getGreen() + 0.114 * colour.getBlue();
            g.setColor(luma < 80 ? new Color(255, 255, 255, 190) : new Color(0, 0, 0, 150));
            g.draw(new Ellipse2D.Double(edge / 2, edge / 2, size - edge, size - edge));
        }
        g.dispose();
        return image;
    }

    /** @return the hover box row "Speed: 24 km/h, turn 18°", led by a dot of the node's colour; null when the view is off or the speed unknown */
    public static HoverRow hoverRow(NodeSpeed speed) {
        if (!isOn() || speed == null) return null;
        String turn = String.valueOf(Math.round(speed.turnDegrees));
        String text = speed.isUnlimited()
                ? String.format(LocaleManager.getLocaleString("speedview_hover_no_limit"), turn)
                : String.format(LocaleManager.getLocaleString("speedview_hover"), SpeedRamp.kmhText(speed.kmh), turn);
        Color colour = colourOf(speed);
        return new HoverRow(true, null, size -> draw(colour, size), MapLabelRenderer.hoverSegments(text, false));
    }
}
