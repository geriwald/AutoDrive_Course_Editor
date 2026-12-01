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

    public enum Kind { PLAIN, KEY, MOUSE, ICON }

    public static final class Token {
        public final String text;
        public final Kind kind;

        Token(String text, Kind kind) {
            this.text = text;
            this.kind = kind;
        }
    }

    private static final String KEY = "(?<![\\w-])(?:[LR]-)?(?:Ctrl|Shift|Alt)(?![\\w-])|\\b(?:Esc|Del|Enter|Tab|F\\d{1,2})\\b"
            // the key of a shortcut: after a modifier's "+", or right after "Shortcut:"
            + "|(?<=\\+\\s{0,2})(?:NumPad [+-]|Semicolon|Delete|Backspace|Space|[A-Z0-9])(?![\\w-])"
            + "|(?<=Shortcut:\\s{0,2})(?:[A-Z0-9]|F\\d{1,2})(?![\\w-])";
    private static final String MOUSE = "(?i)\\b(?:(?:left|right|middle|double)[ -])?(?:click|drag)(?:s|ed|ing)?\\b|(?i)\\bwheel\\b";
    // {icon:Name} puts an editor icon in the help text, e.g. a tool button in one of its states
    private static final String ICON = "\\{icon:([A-Za-z_]+)\\}";
    private static final Pattern CONTROL = Pattern.compile("(" + KEY + ")|(" + MOUSE + ")|" + ICON);

    private ControlText() {}

    /** @return the text cut into plain parts, key names and mouse words; joined back it is the text */
    public static List<Token> tokens(String text) {
        List<Token> tokens = new ArrayList<>();
        Matcher m = CONTROL.matcher(text);
        int last = 0;
        while (m.find()) {
            if (m.start() > last) tokens.add(new Token(text.substring(last, m.start()), Kind.PLAIN));
            if (m.group(3) != null) tokens.add(new Token(m.group(3), Kind.ICON));
            else tokens.add(new Token(m.group(), m.group(1) != null ? Kind.KEY : Kind.MOUSE));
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
        // keep "Shortcut:" next to its key, so the key is found even when it is set in bold
        body = body.replaceAll("Shortcut:\\s*<b>\\s*", "<b>Shortcut: ");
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
            } else if (t.kind == Kind.PLAIN) {
                sb.append(t.text);
            }
        }
        return sb.toString();
    }

    /** Styles the control names in every tooltip of a window or panel, e.g. the Settings window. */
    public static void styleTooltips(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof JComponent) {
                String tip = ((JComponent) c).getToolTipText();
                if (tip != null && !tip.contains("<span")) ((JComponent) c).setToolTipText(toHtml(tip));
            }
            if (c instanceof Container) styleTooltips((Container) c);
        }
    }

    /** @return the glyph of a mouse word: which button, click or drag, or the wheel */
    public static GestureRow.Mouse mouseFor(String word) {
        String w = word.toLowerCase();
        if (w.contains("wheel")) return GestureRow.Mouse.WHEEL;
        if (w.contains("double")) return GestureRow.Mouse.LEFT_DOUBLE_CLICK;
        boolean drag = w.contains("drag");
        if (w.startsWith("right")) return drag ? GestureRow.Mouse.RIGHT_DRAG : GestureRow.Mouse.RIGHT_CLICK;
        if (w.startsWith("middle")) return drag ? GestureRow.Mouse.MIDDLE_DRAG : GestureRow.Mouse.MIDDLE_CLICK;
        return drag ? GestureRow.Mouse.LEFT_DRAG : GestureRow.Mouse.LEFT_CLICK;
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
