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

    private final String text;
    private int laidOutLines = -1;

    public WrappedText(String text) {
        this.text = text == null ? "" : text;
        setFont(UIManager.getFont("Label.font"));
        setForeground(UIManager.getColor("Label.foreground"));
    }

    public String getText() { return text; }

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

    private List<String> lines() {
        return wrapLines(text, getFontMetrics(getFont()), wrapWidth());
    }

    @Override
    public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) return super.getPreferredSize();
        FontMetrics fm = getFontMetrics(getFont());
        Insets in = getInsets();
        // narrow on purpose: the layout stretches the text to the column, then the height follows
        int width = Math.min(fm.stringWidth(text), 120) + in.left + in.right;
        return new Dimension(width, lines().size() * fm.getHeight() + in.top + in.bottom);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(20, getPreferredSize().height);
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        super.setBounds(x, y, width, height);
        int count = lines().size();
        if (laidOutLines >= 0 && count != laidOutLines) SwingUtilities.invokeLater(this::revalidate);
        laidOutLines = count;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Object aa = UIManager.get(RenderingHints.KEY_TEXT_ANTIALIASING);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, aa != null ? aa : RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setFont(getFont());
        g2.setColor(getForeground());
        FontMetrics fm = g2.getFontMetrics();
        Insets in = getInsets();
        int y = in.top + fm.getAscent();
        for (String line : lines()) {
            g2.drawString(line, in.left, y);
            y += fm.getHeight();
        }
        g2.dispose();
    }
}
