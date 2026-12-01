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
     * A toolbar row: the short label and the shortcut in two fixed columns,
     * the shortcut greyed and right-aligned, so they never run into each other.
     */
    public static String toRowHtml(String label, String shortcut, int labelWidth, int shortcutWidth, String shortcutColor) {
        return "<html><table cellpadding=0 cellspacing=0><tr><td nowrap width=" + labelWidth + ">" + escape(label)
                + "</td><td align=right nowrap width=" + shortcutWidth + "><font color=" + shortcutColor + ">"
                + escape(shortcut) + "</font></td></tr></table></html>";
    }

    /** A shortcut written short enough for the row: Shift becomes \u21e7, Delete becomes Del. */
    public static String compactShortcut(String shortcut) {
        // the row has room for the Key only, not the Alternate key
        return shortcut.replaceFirst(" / .*$", "").replace("Shift + ", "\u21e7").replace(" + ", "+").replace("Delete", "Del");
    }

    /** A key shared by a cycle of tools, with the tool's place in the cycle: "L 2/3". */
    public static String cycleShortcut(String key, int position, int size) {
        return key + " " + position + "/" + size;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
