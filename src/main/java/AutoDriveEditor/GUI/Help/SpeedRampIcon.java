package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.GUI.Speed.SpeedRamp;
import AutoDriveEditor.GUI.Speed.SpeedView;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The speed view's legend: map nodes in the speed colours on a map tile, with their km/h below:
 * no limit, then the ramp from 60 down to 12 km/h joined by its gradient, then 3 km/h apart.
 */
public final class SpeedRampIcon implements Icon {

    static final int SLOT = 26;
    // the discrete ends (no limit, 3 km/h) stand a little apart from the continuous ramp
    static final int GAP = 8;
    static final int LABEL_H = 15;

    private final String noLimit = getLocaleString("help_legend_speed_no_limit");
    private final String unit = getLocaleString("help_legend_speed_unit");

    /** the x centre of each slot: no limit, then the ticks */
    static int centre(int slot) {
        int x = SLOT / 2 + slot * SLOT;
        if (slot >= 1) x += GAP;
        if (slot >= SpeedRamp.TICKS.length) x += GAP;
        return x;
    }

    private int tileWidth() { return centre(SpeedRamp.TICKS.length) + SLOT / 2; }

    @Override
    public int getIconWidth() {
        FontMetrics fm = new JLabel().getFontMetrics(font());
        return tileWidth() + 6 + fm.stringWidth(unit);
    }

    @Override
    public int getIconHeight() { return LegendSymbols.TILE_H + LABEL_H; }

    private static Font font() {
        Font f = UIManager.getFont("Label.font");
        return f != null ? f : new Font(Font.DIALOG, Font.PLAIN, 12);
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.translate(x, y);
        int h = LegendSymbols.TILE_H, mid = h / 2;
        g2.setColor(LegendSymbols.TILE);
        g2.fill(new RoundRectangle2D.Double(0, 0, tileWidth(), h, 6, 6));

        // the ramp is continuous from 60 to 12 km/h: its gradient runs behind those nodes
        int[] ticks = SpeedRamp.TICKS;
        int from = centre(1), to = centre(ticks.length - 1);
        float[] fractions = new float[ticks.length - 1];
        Color[] colours = new Color[ticks.length - 1];
        for (int i = 0; i < ticks.length - 1; i++) {
            fractions[i] = (float) (centre(i + 1) - from) / (to - from);
            colours[i] = SpeedRamp.colourOf(ticks[i]);
        }
        g2.setPaint(new LinearGradientPaint(new Point2D.Double(from, 0), new Point2D.Double(to, 0), fractions, colours));
        g2.fillRect(from, mid - 2, to - from, 4);

        int node = LegendSymbols.NODE;
        Font font = font();
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        Color text = UIManager.getColor("Label.foreground");
        if (text == null) text = Color.DARK_GRAY;
        for (int slot = 0; slot <= ticks.length; slot++) {
            Color colour = slot == 0 ? SpeedRamp.NO_LIMIT : SpeedRamp.colourOf(ticks[slot - 1]);
            int cx = centre(slot);
            g2.drawImage(SpeedView.nodeImage(colour, node), cx - node / 2, mid - node / 2, null);
            String label = slot == 0 ? noLimit : String.valueOf(ticks[slot - 1]);
            g2.setColor(text);
            g2.drawString(label, cx - fm.stringWidth(label) / 2f, h + fm.getAscent());
        }
        Color dim = UIManager.getColor("Label.disabledForeground");
        g2.setColor(dim != null ? dim : Color.GRAY);
        g2.drawString(unit, tileWidth() + 6, h + fm.getAscent());
        g2.dispose();
    }
}
