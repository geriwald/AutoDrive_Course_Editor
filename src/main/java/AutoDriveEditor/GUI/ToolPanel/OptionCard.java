package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Buttons.ToolToolTip;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * One choice of the Tool panel: a small bordered card, a simple icon on top and its label under
 * it. The selected card is filled with the accent colour, its label white and bold. It is a
 * focusable toggle button; the cards of a row share a button group ({@link OptionRow}).
 * A pick runs its action, then repaints the map at once ({@link MapRefresh}).
 */
public class OptionCard extends ToolToolTip.Toggle {

    /** A card icon, painted in a 32 x 20 box; ink is the label colour, onAccent true on the selected (accent) card. */
    public interface Glyph {
        int WIDTH = 32, HEIGHT = 20;

        void paint(Graphics2D g, Color ink, boolean onAccent);
    }

    private static final int ARC = 8, ICON_TOP = 6, ICON_GAP = 3;
    private final Glyph glyph;
    private int lines = 1;

    /**
     * @param text  the label; "\n" breaks it in two lines
     * @param glyph the icon, or null for a text-only card (e.g. the control point counts)
     * @param pick  what a click does, before the map repaints
     */
    public OptionCard(String text, Glyph glyph, Runnable pick) {
        this.glyph = glyph;
        setText(text);
        // Tab reaches it; a mouse click leaves the focus where it was, so the map keeps its arrow keys
        setFocusable(true);
        setRequestFocusEnabled(false);
        setRolloverEnabled(true);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        getAccessibleContext().setAccessibleName(text.replace('\n', ' '));
        addActionListener(e -> {
            pick.run();
            MapRefresh.request();
        });
    }

    /** The card's tooltip: its label as name and its description, the same text as the Help's (single source). */
    public OptionCard describe(String descriptionKey) {
        ToolToolTip.install(this, getText().replace('\n', ' '), AutoDriveEditor.Locale.LocaleManager.getLocaleString(descriptionKey), "", null);
        return this;
    }

    public Glyph getGlyph() { return glyph; }

    /** Lines of the tallest label of its row, so the cards of a row are as tall as each other. */
    void setRowLines(int n) { lines = Math.max(1, n); }

    int textLines() { return getText().split("\n").length; }

    private Font cardFont(boolean bold) {
        // half a step under the Tool panel's text, itself one step under the editor's
        Font f = ToolPanel.textFont();
        f = f.deriveFont(f.getSize2D() - 1.5f);
        return bold ? f.deriveFont(Font.BOLD) : f;
    }

    /** The font of the label as the selected card draws it (bold, the widest). */
    public Font labelFont() { return cardFont(true); }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(cardFont(true));
        int tw = 0;
        for (String l : getText().split("\n")) tw = Math.max(tw, fm.stringWidth(l));
        int h = glyph == null ? fm.getHeight() + 10 : ICON_TOP + Glyph.HEIGHT + ICON_GAP + lines * fm.getHeight() + 5;
        return new Dimension(Math.max(tw, glyph == null ? 0 : Glyph.WIDTH) + 12, h);
    }

    @Override public Dimension getMinimumSize() { return new Dimension(20, getPreferredSize().height); }

    @Override public Dimension getMaximumSize() { return new Dimension(Short.MAX_VALUE, getPreferredSize().height); }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        // a card that cannot be used now is greyed out; its tooltip says why
        if (!isEnabled()) g2.setComposite(AlphaComposite.SrcOver.derive(0.38f));
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        boolean selected = isSelected();
        Color fg = colour("Label.foreground", Color.BLACK);
        Color accent = colour("Component.accentColor", new Color(38, 117, 191));
        Color bg = colour("Button.background", Color.WHITE);
        Color border = colour("Component.borderColor", Color.GRAY);
        int w = getWidth(), h = getHeight();
        RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, ARC, ARC);
        Color fill = selected ? accent : getModel().isRollover() && isEnabled() ? colour("Button.hoverBackground", bg) : bg;
        g2.setColor(fill);
        g2.fill(shape);
        g2.setColor(selected ? accent : border);
        g2.draw(shape);
        if (isFocusOwner()) {
            g2.setColor(colour("Component.focusColor", accent));
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new RoundRectangle2D.Float(1.5f, 1.5f, w - 3, h - 3, ARC - 2, ARC - 2));
            g2.setStroke(new BasicStroke(1f));
        }
        Color ink = selected ? Color.WHITE : fg;
        g2.setFont(cardFont(selected));
        FontMetrics fm = g2.getFontMetrics();
        String[] ls = getText().split("\n");
        int y;
        if (glyph != null) {
            Graphics2D ig = (Graphics2D) g2.create((w - Glyph.WIDTH) / 2, ICON_TOP, Glyph.WIDTH, Glyph.HEIGHT);
            glyph.paint(ig, ink, selected);
            ig.dispose();
            int textTop = ICON_TOP + Glyph.HEIGHT + ICON_GAP;
            int block = ls.length * fm.getHeight();
            y = textTop + Math.max(0, (h - textTop - 4 - block) / 2) + fm.getAscent();
        } else {
            y = (h - fm.getHeight()) / 2 + fm.getAscent();
        }
        g2.setColor(ink);
        for (String l : ls) {
            g2.drawString(l, (w - fm.stringWidth(l)) / 2, y);
            y += fm.getHeight();
        }
        g2.dispose();
    }

    static boolean isDark() {
        Color bg = UIManager.getColor("Panel.background");
        return bg != null && (bg.getRed() * 299 + bg.getGreen() * 587 + bg.getBlue() * 114) / 1000 < 128;
    }

    private static Color colour(String key, Color fallback) {
        Color c = UIManager.getColor(key);
        return c != null ? c : fallback;
    }
}
