package AutoDriveEditor.GUI.Help;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/** The mode the Help panel's steps are written for, as a small tinted chip under the title. */
public class ModeChip extends JComponent {

    private final String text;

    public ModeChip(String text) {
        this.text = text;
        setFont(UIManager.getFont("Label.font").deriveFont(Font.BOLD, UIManager.getFont("Label.font").getSize2D() - 2f));
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(text) + 16, fm.getHeight() + 4);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Color accent = ControlText.mouseColour();
        g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 40));
        g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
        g2.setColor(accent.darker());
        g2.setFont(getFont());
        g2.drawString(text, 8, 2 + g2.getFontMetrics().getAscent());
        g2.dispose();
    }
}
