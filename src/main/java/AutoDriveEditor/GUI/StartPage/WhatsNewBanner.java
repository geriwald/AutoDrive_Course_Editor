package AutoDriveEditor.GUI.StartPage;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The start page banner that presents what this edition of the editor adds: a title, one sentence,
 * and four cards side by side (two by two, or one per row, when the page is narrow), each with an
 * illustration on top. Its Hide button turns it off for good (Settings › Editor brings it back).
 */
public class WhatsNewBanner extends JComponent {

    static final int PAD = 16, GAP = 14, MIN_CARD = 196, MAX_WIDTH = 1060;
    private static final int ARC = 16, CARD_ARC = 12, ART_HEIGHT = 98, TEXT_PAD = 14;
    private static final String[] KEYS = {"controls", "paths", "autodrive", "checks"};

    final JButton hide = new JButton();
    private final List<FeatureCard> cards = new ArrayList<>();

    /** @param onHide what the Hide button does once the setting is off: the page drops the banner */
    public WhatsNewBanner(Runnable onHide) {
        setOpaque(false);
        hide.setText(getLocaleString("whatsnew_hide") + "  ×");
        hide.setToolTipText(getLocaleString("whatsnew_hide_tooltip"));
        hide.putClientProperty("JButton.buttonType", "borderless");
        hide.setFocusable(false);
        hide.addActionListener(e -> onHide.run());
        add(hide);
        for (int i = 0; i < KEYS.length; i++) {
            FeatureCard card = new FeatureCard(i, getLocaleString("whatsnew_" + KEYS[i] + "_title"), getLocaleString("whatsnew_" + KEYS[i] + "_text"));
            cards.add(card);
            add(card);
        }
        setLayout(new BannerLayout());
    }

    public List<FeatureCard> getCards() { return Collections.unmodifiableList(cards); }

    /** Cards per row at this banner width: four, else two, else one. */
    static int columns(int width) {
        int inner = width - 2 * PAD;
        if (inner >= 4 * MIN_CARD + 3 * GAP) return 4;
        if (inner >= 2 * MIN_CARD + GAP) return 2;
        return 1;
    }

    private Font titleFont() {
        Font base = baseFont();
        return base.deriveFont(Font.BOLD, base.getSize2D() + 4f);
    }

    private Font subtitleFont() { return baseFont(); }

    private int headerHeight(int width) {
        FontMetrics t = getFontMetrics(titleFont());
        FontMetrics s = getFontMetrics(subtitleFont());
        int lines = wrap(s, getLocaleString("whatsnew_subtitle"), textWidth(width)).size();
        return t.getHeight() + 4 + lines * s.getHeight();
    }

    private int textWidth(int width) {
        return width - 2 * PAD - hide.getPreferredSize().width - 12;
    }

    /** The banner's height at this width. */
    public int preferredHeight(int width) {
        int cols = columns(width);
        int cw = cardWidth(width, cols);
        int h = PAD + headerHeight(width) + GAP;
        for (int row = 0; row < (cards.size() + cols - 1) / cols; row++) h += rowHeight(row, cols, cw) + (row > 0 ? GAP : 0);
        return h + PAD;
    }

    private static int cardWidth(int width, int cols) {
        return (width - 2 * PAD - (cols - 1) * GAP) / cols;
    }

    private int rowHeight(int row, int cols, int cw) {
        int h = 0;
        for (int i = row * cols; i < Math.min(cards.size(), (row + 1) * cols); i++) h = Math.max(h, cards.get(i).getPreferredHeight(cw));
        return h;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Color panel = colour("Panel.background", new Color(0xF2F2F2));
        Color accent = colour("Component.accentColor", new Color(38, 117, 191));
        Shape shape = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, ARC, ARC);
        g2.setColor(mix(panel, accent, 0.07f));
        g2.fill(shape);
        g2.setColor(mix(panel, accent, 0.35f));
        g2.draw(shape);

        g2.setFont(titleFont());
        FontMetrics t = g2.getFontMetrics();
        g2.setColor(colour("Label.foreground", Color.DARK_GRAY));
        g2.drawString(getLocaleString("whatsnew_title"), PAD, PAD + t.getAscent());
        g2.setFont(subtitleFont());
        FontMetrics s = getFontMetrics(subtitleFont());
        g2.setColor(secondaryText());
        int y = PAD + t.getHeight() + 4 + s.getAscent();
        for (String line : wrap(s, getLocaleString("whatsnew_subtitle"), textWidth(getWidth()))) {
            g2.drawString(line, PAD, y);
            y += s.getHeight();
        }
        g2.dispose();
    }

    private class BannerLayout implements LayoutManager {
        @Override
        public void layoutContainer(Container parent) {
            int width = parent.getWidth();
            Dimension hs = hide.getPreferredSize();
            hide.setBounds(width - PAD - hs.width + 6, PAD - 4, hs.width, hs.height);
            int cols = columns(width);
            int cw = cardWidth(width, cols);
            int top = PAD + headerHeight(width) + GAP;
            int rows = (cards.size() + cols - 1) / cols;
            for (int row = 0; row < rows; row++) {
                int rh = rowHeight(row, cols, cw);
                for (int col = 0; col < cols; col++) {
                    int i = row * cols + col;
                    if (i >= cards.size()) break;
                    cards.get(i).setBounds(PAD + col * (cw + GAP), top, cw, rh);
                }
                top += rh + GAP;
            }
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            int w = parent.getWidth() > 0 ? parent.getWidth() : MAX_WIDTH;
            return new Dimension(w, preferredHeight(w));
        }

        @Override public Dimension minimumLayoutSize(Container parent) { return preferredLayoutSize(parent); }
        @Override public void addLayoutComponent(String name, Component comp) {}
        @Override public void removeLayoutComponent(Component comp) {}
    }

    /** One card: an illustration on top, then the title and two or three short sentences. */
    public static class FeatureCard extends JComponent {
        private final int art;
        private final String title;
        private final String text;

        FeatureCard(int art, String title, String text) {
            this.art = art;
            this.title = title;
            this.text = text;
            setOpaque(false);
        }

        public String getTitle() { return title; }

        public String getText() { return text; }

        private Font titleFont() {
            Font base = baseFont();
            return base.deriveFont(Font.BOLD, base.getSize2D() + 1.5f);
        }

        /** The height this card needs at this width for its illustration and its whole text. */
        public int getPreferredHeight(int width) {
            FontMetrics t = getFontMetrics(titleFont());
            FontMetrics b = getFontMetrics(baseFont());
            int lines = wrap(b, text, width - 2 * TEXT_PAD).size();
            return ART_HEIGHT + 10 + t.getHeight() + 4 + lines * b.getHeight() + TEXT_PAD;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            Shape shape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, CARD_ARC, CARD_ARC);
            g2.setColor(colour("TextField.background", Color.WHITE));
            g2.fill(shape);

            Shape oldClip = g2.getClip();
            g2.clip(shape);
            g2.clipRect(0, 0, w, ART_HEIGHT);
            WhatsNewArt.paint(g2, art, w, ART_HEIGHT);
            g2.setClip(oldClip);
            Color border = colour("Component.borderColor", new Color(0xC2C2C2));
            g2.setColor(border);
            g2.drawLine(1, ART_HEIGHT, w - 2, ART_HEIGHT);

            g2.setFont(titleFont());
            FontMetrics t = g2.getFontMetrics();
            int y = ART_HEIGHT + 10 + t.getAscent();
            g2.setColor(colour("Label.foreground", Color.DARK_GRAY));
            g2.drawString(title, TEXT_PAD, y);
            y += t.getDescent() + 4;
            g2.setFont(baseFont());
            // break the lines with the metrics the height was measured with, so they always fit
            FontMetrics b = getFontMetrics(baseFont());
            y += b.getAscent();
            g2.setColor(colour("Label.foreground", Color.DARK_GRAY));
            for (String line : wrap(b, text, w - 2 * TEXT_PAD)) {
                g2.drawString(line, TEXT_PAD, y);
                y += b.getHeight();
            }
            g2.setColor(border);
            g2.draw(shape);
            g2.dispose();
        }
    }

    //
    // Helpers
    //

    /** Breaks text into lines no wider than maxWidth, at spaces; a word too long for a line keeps its own. */
    static List<String> wrap(FontMetrics fm, String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && fm.stringWidth(next) > maxWidth) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(next);
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }

    private static Font baseFont() {
        Font f = UIManager.getFont("Label.font");
        return f != null ? f : new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    }

    private static Color mix(Color a, Color b, float t) {
        return new Color(Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    private static Color colour(String key, Color fallback) {
        Color c = UIManager.getColor(key);
        return c != null ? c : fallback;
    }

    private static Color secondaryText() { return colour("Label.disabledForeground", new Color(0x8C8C8C)); }
}
