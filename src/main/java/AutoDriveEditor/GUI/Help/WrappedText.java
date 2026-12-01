package AutoDriveEditor.GUI.Help;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Left-aligned text that wraps to the width it is given, whatever the panel width, and asks for
 * a new layout when a resize changes its number of lines. Used by the Help panel.
 */
public class WrappedText extends JComponent {

    // the width used to measure the text before the first layout
    private static final int FALLBACK_WIDTH = 300;

    private String text;
    // the line count the last preferred size was measured with, -1 before the first measure
    private int measuredLines = -1;

    public WrappedText(String text) {
        this.text = text == null ? "" : text;
        setFont(UIManager.getFont("Label.font"));
        setForeground(UIManager.getColor("Label.foreground"));
    }

    public String getText() { return text; }

    /** Changes the text; the layout follows when the number of lines changes. */
    public void setText(String text) {
        String newText = text == null ? "" : text;
        if (newText.equals(this.text)) return;
        this.text = newText;
        revalidate();
        repaint();
    }

    /** Breaks text into lines no wider than width; explicit line breaks are kept, too long words are cut. */
    public static List<String> wrapLines(String text, FontMetrics fm, int width) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.trim().split("\\s+")) {
                if (word.isEmpty()) continue;
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (fm.stringWidth(candidate) <= width) {
                    line.setLength(0);
                    line.append(candidate);
                    continue;
                }
                if (line.length() > 0) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                // a word wider than the whole line is cut where it no longer fits
                while (fm.stringWidth(word) > width && word.length() > 1) {
                    int cut = 1;
                    while (cut < word.length() && fm.stringWidth(word.substring(0, cut + 1)) <= width) cut++;
                    lines.add(word.substring(0, cut));
                    word = word.substring(cut);
                }
                line.append(word);
            }
            lines.add(line.toString());
        }
        return lines;
    }

    private int wrapWidth() {
        Insets in = getInsets();
        int w = getWidth() > 0 ? getWidth() : FALLBACK_WIDTH;
        return Math.max(20, w - in.left - in.right);
    }

    /** One word, key cap or mouse word, placed on a line. */
    private static final class Piece {
        final String text;
        final ControlText.Kind kind;
        final boolean spaceBefore;
        int x, line;

        Piece(String text, ControlText.Kind kind, boolean spaceBefore) {
            this.text = text;
            this.kind = kind;
            this.spaceBefore = spaceBefore;
        }
    }

    // a key cap is the SVG cap of KeyIcon, as high as the line minus one pixel above and below
    private KeyIcon keyIcon(String key) { return KeyIcon.of(key, lineHeight() - 2); }

    private Font boldFont() { return getFont().deriveFont(Font.BOLD); }

    // a mouse word is followed by its glyph, drawn at this share of its size
    private static final float GLYPH_SCALE = 0.68f;

    private int glyphWidth(String word) {
        return Math.round(LegendSymbols.mouse(ControlText.mouseFor(word)).getIconWidth() * GLYPH_SCALE);
    }

    private int iconSize() { return lineHeight() - 3; }

    private int pieceWidth(Piece p, FontMetrics plain, FontMetrics bold) {
        if (p.kind == ControlText.Kind.KEY) return keyIcon(p.text).getIconWidth();
        if (p.kind == ControlText.Kind.MOUSE) return bold.stringWidth(p.text) + 2 + glyphWidth(p.text);
        if (p.kind == ControlText.Kind.ICON) return iconSize();
        return plain.stringWidth(p.text);
    }

    private int lineHeight() { return getFontMetrics(getFont()).getHeight() + 3; }

    /** Lays the words out at the current width; returns them with their line and x set. */
    private List<Piece> placePieces() {
        FontMetrics plain = getFontMetrics(getFont()), bold = getFontMetrics(boldFont());
        int width = wrapWidth(), space = plain.stringWidth(" ");
        List<Piece> pieces = new ArrayList<>();
        ControlText.Kind previous = ControlText.Kind.PLAIN;
        boolean pendingSpace = false, pendingBreak = false;
        int x = 0, line = 0;
        List<Piece> all = new ArrayList<>();
        for (ControlText.Token t : ControlText.tokens(text)) {
            List<Piece> parts = new ArrayList<>();
            if (t.kind == ControlText.Kind.PLAIN) {
                StringBuilder word = new StringBuilder();
                for (char ch : t.text.toCharArray()) {
                    if (ch == '\n' || Character.isWhitespace(ch)) {
                        if (word.length() > 0) { parts.add(new Piece(word.toString(), t.kind, pendingSpace)); word.setLength(0); pendingSpace = false; }
                        if (ch == '\n') { parts.add(new Piece("\n", t.kind, false)); } else pendingSpace = true;
                    } else {
                        word.append(ch);
                    }
                }
                if (word.length() > 0) parts.add(new Piece(word.toString(), t.kind, pendingSpace));
                if (word.length() > 0) pendingSpace = false;
            } else {
                parts.add(new Piece(t.text, t.kind, pendingSpace));
                pendingSpace = false;
            }
            all.addAll(parts);
        }
        // a run of pieces with no space between them, e.g. "(", a key cap and ")", never breaks
        for (int i = 0; i < all.size(); ) {
            Piece first = all.get(i);
            if (first.text.equals("\n")) { line++; x = 0; i++; continue; }
            int end = i + 1;
            while (end < all.size() && !all.get(end).spaceBefore && !all.get(end).text.equals("\n")) end++;
            int runWidth = 0;
            for (int k = i; k < end; k++) runWidth += pieceWidth(all.get(k), plain, bold);
            // a little more air around key caps and mouse words
            boolean control = first.kind != ControlText.Kind.PLAIN || previous != ControlText.Kind.PLAIN;
            int gap = x == 0 || !first.spaceBefore ? 0 : space + (control ? 2 : 0);
            if (x > 0 && x + gap + runWidth > width) { line++; x = 0; gap = 0; }
            x += gap;
            for (int k = i; k < end; k++) {
                Piece p = all.get(k);
                p.x = x;
                p.line = line;
                x += pieceWidth(p, plain, bold);
                pieces.add(p);
                previous = p.kind;
            }
            i = end;
        }
        return pieces;
    }

    /** The text of each laid-out line, pieces joined as shown; for the tests. */
    List<String> renderedLines() {
        List<String> lines = new ArrayList<>();
        for (Piece p : placePieces()) {
            while (lines.size() <= p.line) lines.add("");
            String l = lines.get(p.line);
            lines.set(p.line, l.isEmpty() ? p.text : l + (p.spaceBefore ? " " : "") + p.text);
        }
        return lines;
    }

    /** Each laid-out piece as {x, width, line}; for the tests. */
    List<int[]> placedPieces() {
        FontMetrics plain = getFontMetrics(getFont()), bold = getFontMetrics(boldFont());
        List<int[]> out = new ArrayList<>();
        for (Piece p : placePieces()) out.add(new int[]{p.x, pieceWidth(p, plain, bold), p.line});
        return out;
    }

    int pieceEnd(int[] placed) { return placed[0] + placed[1]; }

    private int lineCount() {
        int max = 0;
        for (Piece p : placePieces()) max = Math.max(max, p.line);
        return text.isEmpty() ? 1 : max + 1;
    }

    @Override
    public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) return super.getPreferredSize();
        FontMetrics fm = getFontMetrics(getFont());
        Insets in = getInsets();
        // narrow on purpose: the layout stretches the text to the column, then the height follows
        int width = Math.min(fm.stringWidth(text), 120) + in.left + in.right;
        measuredLines = lineCount();
        return new Dimension(width, measuredLines * lineHeight() + in.top + in.bottom);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(20, getPreferredSize().height);
    }

    /** Asks the layout to measure this text again, at its new width. */
    void requestRelayout() {
        SwingUtilities.invokeLater(this::revalidate);
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        super.setBounds(x, y, width, height);
        // the preferred height was measured at another width (the fallback before the first
        // layout, or the old width after setText): measure again at this one. Once measured at
        // this width the counts agree, so it does not loop.
        if (measuredLines >= 0 && width > 0 && lineCount() != measuredLines) {
            measuredLines = -1;
            requestRelayout();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Object aa = UIManager.get(RenderingHints.KEY_TEXT_ANTIALIASING);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, aa != null ? aa : RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Font plainFont = getFont(), boldFont = boldFont();
        FontMetrics plain = g2.getFontMetrics(plainFont), bold = g2.getFontMetrics(boldFont);
        Insets in = getInsets();
        int lh = lineHeight();
        for (Piece p : placePieces()) {
            int x = in.left + p.x, top = in.top + p.line * lh;
            int baseline = top + (lh - plain.getHeight()) / 2 + plain.getAscent();
            if (p.kind == ControlText.Kind.KEY) {
                keyIcon(p.text).paintIcon(this, g2, x, top + 1);
            } else if (p.kind == ControlText.Kind.MOUSE) {
                g2.setFont(boldFont);
                g2.setColor(ControlText.mouseColour());
                g2.drawString(p.text, x, baseline);
                Icon glyph = LegendSymbols.mouse(ControlText.mouseFor(p.text));
                Graphics2D gg = (Graphics2D) g2.create();
                int gx = x + bold.stringWidth(p.text) + 2;
                int gy = top + Math.round((lh - glyph.getIconHeight() * GLYPH_SCALE) / 2f);
                gg.translate(gx, gy);
                gg.scale(GLYPH_SCALE, GLYPH_SCALE);
                glyph.paintIcon(this, gg, 0, 0);
                gg.dispose();
            } else if (p.kind == ControlText.Kind.ICON) {
                Icon icon = AutoDriveEditor.Managers.IconManager.getSVGIcon(p.text, iconSize(), iconSize());
                if (icon != null) icon.paintIcon(this, g2, x, top + 1);
            } else {
                g2.setFont(plainFont);
                g2.setColor(getForeground());
                g2.drawString(p.text, x, baseline);
            }
        }
        g2.dispose();
    }
}
