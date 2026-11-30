package AutoDriveEditor.GUI.Help;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the control names in a text (keys like L-Shift or Esc, mouse words like left click or
 * wheel) so every view shows them the same distinct way: key caps and accent words in the help,
 * styled spans in tooltips.
 */
public final class ControlText {

    public enum Kind { PLAIN, KEY, MOUSE }

    public static final class Token {
        public final String text;
        public final Kind kind;

        Token(String text, Kind kind) {
            this.text = text;
            this.kind = kind;
        }
    }

    private static final String KEY = "(?<![\\w-])(?:[LR]-)?(?:Ctrl|Shift|Alt)(?![\\w-])|\\b(?:Esc|Del|Enter|Tab|F\\d{1,2})\\b";
    private static final String MOUSE = "(?i)\\b(?:(?:left|right|middle|double)[ -])?(?:click|drag)(?:s|ed|ing)?\\b|(?i)\\bwheel\\b";
    private static final Pattern CONTROL = Pattern.compile("(" + KEY + ")|(" + MOUSE + ")");

    private ControlText() {}

    /** @return the text cut into plain parts, key names and mouse words; joined back it is the text */
    public static List<Token> tokens(String text) {
        List<Token> tokens = new ArrayList<>();
        Matcher m = CONTROL.matcher(text);
        int last = 0;
        while (m.find()) {
            if (m.start() > last) tokens.add(new Token(text.substring(last, m.start()), Kind.PLAIN));
            tokens.add(new Token(m.group(), m.group(1) != null ? Kind.KEY : Kind.MOUSE));
            last = m.end();
        }
        if (last < text.length()) tokens.add(new Token(text.substring(last), Kind.PLAIN));
        return tokens;
    }

    private static boolean hasControl(String text) {
        return CONTROL.matcher(text).find();
    }

    /** A tooltip with its control names styled; tags are left alone; unchanged when it names no control. */
    public static String toHtml(String tooltip) {
        if (tooltip == null || !hasControl(tooltip.replaceAll("<[^>]*>", ""))) return tooltip;
        boolean html = tooltip.regionMatches(true, 0, "<html>", 0, 6);
        String body = html ? tooltip
                : "<html>" + tooltip.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>") + "</html>";
        StringBuilder out = new StringBuilder();
        Matcher tags = Pattern.compile("<[^>]*>").matcher(body);
        int last = 0;
        while (tags.find()) {
            out.append(style(body.substring(last, tags.start())));
            out.append(tags.group());
            last = tags.end();
        }
        out.append(style(body.substring(last)));
        return out.toString();
    }

    private static String style(String text) {
        StringBuilder sb = new StringBuilder();
        for (Token t : tokens(text)) {
            if (t.kind == Kind.KEY) {
                sb.append("<span style='background-color:").append(hex(keyBackground())).append(";font-weight:bold'>").append(t.text).append("</span>");
            } else if (t.kind == Kind.MOUSE) {
                sb.append("<span style='color:").append(hex(mouseColour())).append(";font-weight:bold'>").append(t.text).append("</span>");
            } else {
                sb.append(t.text);
            }
        }
        return sb.toString();
    }

    /** The background of a key cap. */
    public static Color keyBackground() {
        Color c = UIManager.getColor("TextField.background");
        Color border = UIManager.getColor("Component.borderColor");
        return c != null && border != null ? blend(c, border, 0.35f) : new Color(0xE6E8EC);
    }

    /** The colour of a mouse word. */
    public static Color mouseColour() {
        Color accent = UIManager.getColor("Component.accentColor");
        return accent != null ? accent : new Color(38, 117, 191);
    }

    private static Color blend(Color a, Color b, float t) {
        return new Color(Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    private static String hex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }
}
