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

    // five cards in a row down to MIN_CARD each; three in a row only when each keeps THREE_CARD
    static final int PAD = 16, GAP = 14, MIN_CARD = 190, THREE_CARD = 260, MAX_WIDTH = 1180;
    private static final int ARC = 16, CARD_ARC = 12, ART_HEIGHT = 98, TEXT_PAD = 14, PARAGRAPH_GAP = 5;
    // "tools" (Smart tools) is kept in reserve: its title only, an empty tile and no text yet
    private static final String[] KEYS = {"controls", "paths", "autodrive", "checks", "tools"};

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

    /** Cards per row at this banner width: all five, else three (3 + 2), else two, else one. */
    static int columns(int width) {
        int inner = width - 2 * PAD;
        if (inner >= 5 * MIN_CARD + 4 * GAP) return 5;
        if (inner >= 3 * THREE_CARD + 2 * GAP) return 3;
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

    /**
     * One card: an illustration on top, then the title and one sentence per paragraph. In the
     * text, "\n" starts a new sentence and **words** are highlighted (bold, in the accent colour).
     */
    public static class FeatureCard extends JComponent {
        private final int art;
        private final String title;
        // one list of runs per sentence; a run is highlighted or not
        private final List<List<Run>> paragraphs;

        FeatureCard(int art, String title, String markup) {
            this.art = art;
            this.title = title;
            this.paragraphs = parse(markup);
            setOpaque(false);
        }

        public String getTitle() { return title; }

        /** The plain text, sentences separated by "\n", without the highlight marks. */
        public String getText() {
            StringBuilder sb = new StringBuilder();
            for (List<Run> p : paragraphs) {
                if (sb.length() > 0) sb.append('\n');
                for (Run r : p) sb.append(r.text);
            }
            return sb.toString();
        }

        /** How many highlights each sentence has. */
        public List<Integer> highlightsPerParagraph() {
            List<Integer> counts = new ArrayList<>();
            for (List<Run> p : paragraphs) {
                int n = 0;
                for (Run r : p) if (r.highlight) n++;
                counts.add(n);
            }
            return counts;
        }

        private Font titleFont() {
            Font base = baseFont();
            return base.deriveFont(Font.BOLD, base.getSize2D() + 1.5f);
        }

        private List<List<List<Word>>> layoutText(int width) {
            FontMetrics plain = getFontMetrics(baseFont());
            FontMetrics bold = getFontMetrics(baseFont().deriveFont(Font.BOLD));
            List<List<List<Word>>> out = new ArrayList<>();
            for (List<Run> p : paragraphs) out.add(wrapRuns(p, plain, bold, width));
            return out;
        }

        /** The height this card needs at this width for its illustration and its whole text. */
        public int getPreferredHeight(int width) {
            FontMetrics t = getFontMetrics(titleFont());
            FontMetrics b = getFontMetrics(baseFont());
            int lines = 0;
            List<List<List<Word>>> text = layoutText(width - 2 * TEXT_PAD);
            for (List<List<Word>> p : text) lines += p.size();
            int gaps = Math.max(0, text.size() - 1) * PARAGRAPH_GAP;
            return ART_HEIGHT + 10 + t.getHeight() + 4 + lines * b.getHeight() + gaps + TEXT_PAD;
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

            Color fg = colour("Label.foreground", Color.DARK_GRAY);
            g2.setFont(titleFont());
            FontMetrics t = g2.getFontMetrics();
            int y = ART_HEIGHT + 10 + t.getAscent();
            g2.setColor(fg);
            g2.drawString(title, TEXT_PAD, y);
            y += t.getDescent() + 4;
            // lay the lines out with the metrics the height was measured with, so they always fit
            Font plain = baseFont(), bold = plain.deriveFont(Font.BOLD);
            FontMetrics b = getFontMetrics(plain);
            y += b.getAscent();
            Color highlight = highlightColour();
            for (List<List<Word>> p : layoutText(w - 2 * TEXT_PAD)) {
                for (List<Word> line : p) {
                    for (Word word : line) {
                        g2.setFont(word.highlight ? bold : plain);
                        g2.setColor(word.highlight ? highlight : fg);
                        g2.drawString(word.text, TEXT_PAD + word.x, y);
                    }
                    y += b.getHeight();
                }
                y += PARAGRAPH_GAP;
            }
            g2.setColor(border);
            g2.draw(shape);
            g2.dispose();
        }
    }

    /** A piece of a sentence, highlighted or not. */
    static final class Run {
        final String text;
        final boolean highlight;

        Run(String text, boolean highlight) {
            this.text = text;
            this.highlight = highlight;
        }
    }

    /** A word placed on a line, at x from the line's start. */
    static final class Word {
        final String text;
        final boolean highlight;
        final int x;

        Word(String text, boolean highlight, int x) {
            this.text = text;
            this.highlight = highlight;
            this.x = x;
        }
    }

    /** Splits the markup into sentences ("\n") and runs ("**" toggles the highlight). */
    static List<List<Run>> parse(String markup) {
        List<List<Run>> out = new ArrayList<>();
        if (markup == null || markup.trim().isEmpty()) return out;
        for (String sentence : markup.split("\n")) {
            List<Run> runs = new ArrayList<>();
            String[] parts = sentence.split("\\*\\*", -1);
            for (int i = 0; i < parts.length; i++) if (!parts[i].isEmpty()) runs.add(new Run(parts[i], i % 2 == 1));
            out.add(runs);
        }
        return out;
    }

    /** Breaks a sentence into lines no wider than maxWidth, at spaces, each word in its own font's width. */
    static List<List<Word>> wrapRuns(List<Run> runs, FontMetrics plain, FontMetrics bold, int maxWidth) {
        List<List<Word>> lines = new ArrayList<>();
        List<Word> line = new ArrayList<>();
        int x = 0;
        boolean spaceBefore = false;
        int space = plain.charWidth(' ');
        for (Run run : runs) {
            FontMetrics fm = run.highlight ? bold : plain;
            String text = run.text;
            // a run that starts with a space separates from the previous one; the rest split at spaces
            boolean leading = text.startsWith(" ");
            String[] words = text.trim().split(" +");
            for (int i = 0; i < words.length; i++) {
                String word = words[i];
                if (word.isEmpty()) continue;
                boolean gap = !line.isEmpty() && (i > 0 || leading || spaceBefore);
                int start = x + (gap ? space : 0);
                int ww = fm.stringWidth(word);
                if (!line.isEmpty() && start + ww > maxWidth && gap) {
                    lines.add(line);
                    line = new ArrayList<>();
                    start = 0;
                }
                line.add(new Word(word, run.highlight, start));
                x = start + ww;
            }
            spaceBefore = text.endsWith(" ");
        }
        if (!line.isEmpty()) lines.add(line);
        return lines;
    }

    private static Color highlightColour() {
        Color accent = colour("Component.accentColor", new Color(38, 117, 191));
        Color bg = colour("TextField.background", Color.WHITE);
        // on a dark card the accent is lifted towards white, so the highlighted words keep their contrast
        boolean dark = (bg.getRed() * 299 + bg.getGreen() * 587 + bg.getBlue() * 114) / 1000 < 128;
        return dark ? mix(accent, Color.WHITE, 0.35f) : accent;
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
