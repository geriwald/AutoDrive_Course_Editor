package AutoDriveEditor.GUI;

import java.awt.*;
import java.util.function.LongSupplier;

/**
 * Small label drawn next to the cursor after the node spacing changed with Ctrl + wheel,
 * while a line or a curve is drawn. It is hidden by default, shows for {@link #HOLD_MS},
 * then fades out over {@link #FADE_MS}.
 */
public final class SpacingOverlay {

    public static final int HOLD_MS = 1000;
    public static final int FADE_MS = 500;
    private static final int FRAME_MS = 40;

    private static LongSupplier clock = System::currentTimeMillis;
    private static long changedAt = Long.MIN_VALUE;
    private static javax.swing.Timer repaintTimer;

    private SpacingOverlay() {}

    /** For tests: the time source, in milliseconds. */
    static void useClock(LongSupplier source) { clock = source; }

    /** For tests: back to never changed. */
    static void reset() { changedAt = Long.MIN_VALUE; }

    /** Records a spacing change: the label shows, then fades out. */
    static void markChanged() { changedAt = clock.getAsLong(); }

    /** Records a spacing change and repaints the map until the label has faded out. */
    public static void flash() {
        markChanged();
        if (repaintTimer == null) {
            repaintTimer = new javax.swing.Timer(FRAME_MS, e -> {
                AutoDriveEditor.AutoDriveEditor.getMapPanel().repaint();
                if (!isShown()) ((javax.swing.Timer) e.getSource()).stop();
            });
        }
        repaintTimer.restart();
    }

    /** @return 1 just after a change, fading to 0; 0 when the spacing has not changed lately */
    public static float opacity() {
        if (changedAt == Long.MIN_VALUE) return 0f;
        long elapsed = clock.getAsLong() - changedAt;
        if (elapsed < 0) return 0f;
        if (elapsed <= HOLD_MS) return 1f;
        if (elapsed >= HOLD_MS + FADE_MS) return 0f;
        return 1f - (elapsed - HOLD_MS) / (float) FADE_MS;
    }

    public static boolean isShown() { return opacity() > 0f; }

    /** Draws the label at its current opacity; nothing when it is hidden. */
    public static void drawIfShown(Graphics g, String text, int mouseX, int mouseY) {
        float opacity = opacity();
        if (opacity <= 0f) return;
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setComposite(AlphaComposite.SrcOver.derive(opacity));
        draw(g2d, text, mouseX, mouseY);
        g2d.dispose();
    }

    /** Draws the label fully opaque (the Help figures show it as it appears after a change). */
    public static void draw(Graphics g, String text, int mouseX, int mouseY) {
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2d.setFont(g2d.getFont().deriveFont(Font.BOLD, 13f));
        FontMetrics fm = g2d.getFontMetrics();
        int padding = 5;
        int width = fm.stringWidth(text) + padding * 2;
        int height = fm.getHeight() + 2;
        int x = mouseX + 16;
        int y = mouseY + 20;
        g2d.setColor(new Color(0, 0, 0, 170));
        g2d.fillRoundRect(x, y, width, height, 8, 8);
        g2d.setColor(Color.WHITE);
        g2d.drawString(text, x + padding, y + fm.getAscent() + 1);
        g2d.dispose();
    }
}
