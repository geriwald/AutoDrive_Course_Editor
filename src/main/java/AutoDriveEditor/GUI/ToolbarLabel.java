package AutoDriveEditor.GUI;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds the text shown under a toolbar button: what the button does, and
 * its keyboard shortcut. Both come from the button's tooltip, which the
 * buttons rebuild from the locale strings and the current keybinds whenever
 * a keybind changes, so the label follows them.
 */
public final class ToolbarLabel {

    // tooltips end with "( Shortcut: X )", sometimes with HTML tags inside
    private static final Pattern SHORTCUT = Pattern.compile("\\(?\\s*Shortcut:\\s*(.+?)\\s*\\)?\\s*$", Pattern.DOTALL);

    private final String title;
    private final String shortcut;

    private ToolbarLabel(String title, String shortcut) {
        this.title = title;
        this.shortcut = shortcut;
    }

    public String getTitle() { return title; }

    /** The shortcut, or an empty string when the button has none. */
    public String getShortcut() { return shortcut; }

    public static ToolbarLabel fromTooltip(String tooltip) {
        if (tooltip == null) return new ToolbarLabel("", "");
        String text = tooltip.trim();
        if (text.regionMatches(true, 0, "<html>", 0, 6)) {
            text = text.replaceAll("(?i)<br\\s*/?>", "\n")
                    .replaceAll("<[^>]*>?", "")
                    .replace("&nbsp;", " ")
                    .trim();
        }
        String shortcut = "";
        Matcher m = SHORTCUT.matcher(text);
        if (m.find()) {
            shortcut = m.group(1).trim();
            text = text.substring(0, m.start()).trim();
        }
        String title = text.split("\n", 2)[0].trim();
        return new ToolbarLabel(title, shortcut);
    }

    /**
     * The label as button text: the title, wrapped to the given width, and
     * the shortcut in bold on its own line.
     */
    public String toHtml(int widthPx) {
        StringBuilder html = new StringBuilder("<html><div style='text-align:center;width:")
                .append(widthPx).append("px'>").append(escape(title));
        if (!shortcut.isEmpty()) html.append("<br><b>").append(escape(shortcut)).append("</b>");
        return html.append("</div></html>").toString();
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
