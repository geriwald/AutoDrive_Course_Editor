package AutoDriveEditor.GUI;

import java.awt.*;

/** Small label drawn next to the cursor while the node spacing is being adjusted with the wheel. */
public final class SpacingOverlay {

    private static final int FLASH_MS = 1800;
    private static long flashUntil;

    private SpacingOverlay() {}

    /** Shows the curve label for a short while after a change; the line label is always shown. */
    public static void flash() {
        flashUntil = System.currentTimeMillis() + FLASH_MS;
        javax.swing.Timer timer = new javax.swing.Timer(FLASH_MS + 50, e -> AutoDriveEditor.AutoDriveEditor.getMapPanel().repaint());
        timer.setRepeats(false);
        timer.start();
    }

    public static boolean isFlashing() { return System.currentTimeMillis() < flashUntil; }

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
