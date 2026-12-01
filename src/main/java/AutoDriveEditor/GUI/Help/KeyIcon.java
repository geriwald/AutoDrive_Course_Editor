package AutoDriveEditor.GUI.Help;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import javax.swing.*;
import java.awt.*;
import java.awt.font.FontRenderContext;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;

/**
 * A key cap as an SVG icon, built from the template {@code editor/keys/key_cap.svg}: the cap, its
 * ledge, and the key's label, with a small L or R before the label for a left or right modifier
 * (L-Ctrl), or a drawn symbol (Backspace, Enter). Every view that shows a key uses it: the Help
 * panel, the Tool panel, the Shortcuts view and the help prose. The template's colours are mapped
 * to the current theme when the icon paints, so the caps follow a theme switch.
 */
public final class KeyIcon implements Icon {

    static final int BASE_HEIGHT = 14;
    private static final float LABEL_SIZE = 9f, SIDE_SIZE = 6.5f, BASELINE = 9.9f, SIDE_GAP = 1f;
    private static final int PAD = 4, SYMBOL_WIDTH = 11, SYMBOL_GAP = 2;

    // the placeholder colours of the template
    private static final Color CAP = new Color(0xE6E8EC), BORDER = new Color(0x9AA0A6),
            LEDGE = new Color(0x7F868D), LABEL = new Color(0x202124);

    private static final Map<String, KeyIcon> CACHE = new HashMap<>();
    private static String template;

    private final String label, side;
    private final Symbol symbol;
    private final int width, height;
    private final FlatSVGIcon svg;

    private enum Symbol {
        // a long arrow to the left, as printed on PC keyboards
        BACKSPACE(true, "M{X} 6.5 H{X11} M{X3.5} 3.3 L{X} 6.5 L{X3.5} 9.7"),
        // the return arrow, after the word Enter
        ENTER(false, "M{X10} 2.6 V6.8 H{X} M{X3.2} 3.6 L{X} 6.8 L{X3.2} 10");

        final boolean replacesLabel;
        final String path;

        Symbol(boolean replacesLabel, String path) {
            this.replacesLabel = replacesLabel;
            this.path = path;
        }

        String at(float x) {
            String p = path;
            for (String n : new String[]{"11", "10", "3.5", "3.2"}) p = p.replace("{X" + n + "}", fmt(x + Float.parseFloat(n)));
            return p.replace("{X}", fmt(x));
        }
    }

    private KeyIcon(String key, int height) {
        String k = key.trim();
        String s = null;
        if (k.matches("[LR]-.+")) {
            s = k.substring(0, 1);
            k = k.substring(2);
        }
        side = s;
        symbol = k.equalsIgnoreCase("Backspace") ? Symbol.BACKSPACE : k.equalsIgnoreCase("Enter") ? Symbol.ENTER : null;
        label = symbol == Symbol.BACKSPACE ? "" : displayName(k);
        this.height = height;
        int baseWidth = baseWidth();
        float scale = height / (float) BASE_HEIGHT;
        width = Math.round(baseWidth * scale);
        svg = load(baseWidth).derive(width, height);
        svg.setColorFilter(new FlatSVGIcon.ColorFilter(KeyIcon::themeColour));
    }

    /** @return the cap of a key name such as "N", "Shift", "L-Ctrl", "Delete", at this height in pixels */
    public static KeyIcon of(String key, int height) {
        return CACHE.computeIfAbsent(key + "@" + height, k -> new KeyIcon(key, height));
    }

    private static String displayName(String k) {
        if (k.equalsIgnoreCase("Escape")) return "Esc";
        if (k.equalsIgnoreCase("Delete")) return "Del";
        return k;
    }

    public String label() { return label; }

    /** @return "L" or "R" for a left or right modifier, null otherwise */
    public String side() { return side; }

    public boolean hasSymbol() { return symbol != null; }

    FlatSVGIcon svg() { return svg; }

    private static Font labelFont(float size, int style) {
        Font ui = UIManager.getFont("Label.font");
        String family = ui != null ? ui.getFamily() : Font.SANS_SERIF;
        return new Font(family, style, 1).deriveFont(size);
    }

    private static String family() {
        Font ui = UIManager.getFont("Label.font");
        return ui != null ? ui.getFamily() : Font.SANS_SERIF;
    }

    private static final FontRenderContext FRC = new FontRenderContext(null, true, true);

    private static float textWidth(String text, Font font) {
        return text.isEmpty() ? 0 : (float) font.getStringBounds(text, FRC).getWidth();
    }

    private float sideWidth() { return side == null ? 0 : textWidth(side, labelFont(SIDE_SIZE, Font.BOLD)) + SIDE_GAP; }

    private float labelWidth() { return textWidth(label, labelFont(LABEL_SIZE, Font.BOLD)); }

    private float contentWidth() {
        float w = sideWidth() + labelWidth();
        if (symbol != null) w += SYMBOL_WIDTH + (label.isEmpty() ? 0 : SYMBOL_GAP);
        return w;
    }

    private int baseWidth() {
        return Math.max(BASE_HEIGHT, (int) Math.ceil(contentWidth()) + PAD * 2);
    }

    private FlatSVGIcon load(int w) {
        float x = (w - contentWidth()) / 2f;
        StringBuilder content = new StringBuilder();
        String fam = escape(family());
        if (side != null) {
            content.append(text(x, SIDE_SIZE, fam, side));
            x += sideWidth();
        }
        if (!label.isEmpty()) {
            content.append(text(x, LABEL_SIZE, fam, escape(label)));
            x += labelWidth() + (symbol != null ? SYMBOL_GAP : 0);
        }
        if (symbol != null) {
            content.append("<path d=\"").append(symbol.at(x)).append("\" fill=\"none\" stroke=\"#202124\" stroke-width=\"1.3\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/>");
        }
        String svgText = template()
                .replace("{W}", Integer.toString(w))
                .replace("{W1}", fmt(w - 1f))
                .replace("{CONTENT}", content.toString());
        try (InputStream in = new ByteArrayInputStream(svgText.getBytes(StandardCharsets.UTF_8))) {
            return new FlatSVGIcon(in);
        } catch (IOException e) {
            throw new IllegalStateException("key cap SVG", e);
        }
    }

    private static String text(float x, float size, String family, String text) {
        return "<text x=\"" + fmt(x) + "\" y=\"" + BASELINE + "\" font-family=\"" + family + "\" font-size=\"" + fmt(size)
                + "\" font-weight=\"bold\" fill=\"#202124\">" + text + "</text>";
    }

    private static synchronized String template() {
        if (template == null) {
            InputStream in = KeyIcon.class.getResourceAsStream("/editor/keys/key_cap.svg");
            if (in == null) throw new IllegalStateException("missing /editor/keys/key_cap.svg");
            try (Scanner s = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
                // the template's leading comment documents the placeholders; the parser does not need it
                template = s.next().replaceFirst("(?s)^\\s*<!--.*?-->\\s*", "");
            }
        }
        return template;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String fmt(float f) {
        return String.format(java.util.Locale.ROOT, "%.2f", f);
    }

    /** The template's placeholder colours, mapped to the current theme. */
    private static Color themeColour(Color c) {
        int rgb = c.getRGB() & 0xFFFFFF;
        if (rgb == (CAP.getRGB() & 0xFFFFFF)) return ControlText.keyBackground();
        Color border = UIManager.getColor("Component.borderColor");
        if (border == null) border = BORDER;
        if (rgb == (BORDER.getRGB() & 0xFFFFFF)) return border;
        if (rgb == (LEDGE.getRGB() & 0xFFFFFF)) return dim(border);
        if (rgb == (LABEL.getRGB() & 0xFFFFFF)) {
            Color fg = UIManager.getColor("Label.foreground");
            return fg != null ? fg : LABEL;
        }
        return c;
    }

    // the ledge under the cap: the border, a step further from the background
    private static Color dim(Color border) {
        Color bg = UIManager.getColor("Panel.background");
        boolean dark = bg != null && (bg.getRed() + bg.getGreen() + bg.getBlue()) / 3 < 128;
        return dark ? border.darker() : new Color(Math.max(0, border.getRed() - 30), Math.max(0, border.getGreen() - 30), Math.max(0, border.getBlue() - 30));
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) { svg.paintIcon(c, g, x, y); }

    @Override
    public int getIconWidth() { return width; }

    @Override
    public int getIconHeight() { return height; }
}
