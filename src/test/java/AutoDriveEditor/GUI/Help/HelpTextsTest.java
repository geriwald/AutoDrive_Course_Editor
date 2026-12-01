package AutoDriveEditor.GUI.Help;

import org.junit.Test;

import java.util.Enumeration;
import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.*;

/** The Help says only what the single model does (spec 8, AC13). */
public class HelpTextsTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    @Test
    public void noHelpTextMentionsGameControlsChainsToolModesOrTheRightClickRule() {
        for (Enumeration<String> keys = EN.getKeys(); keys.hasMoreElements(); ) {
            String key = keys.nextElement();
            if (!key.startsWith("help_")) continue;
            String text = EN.getString(key).toLowerCase();
            for (String gone : new String[]{"game controls", "chain", "right click the tool button", "right click cancels", "{figure:", "linear line spacing", "intermediate point"}) {
                assertFalse(key + " mentions \"" + gone + "\": " + text, text.contains(gone));
            }
        }
    }

    @Test
    public void everyToolHelpKeyBelongsToAToolThatHasAGuide() {
        for (Enumeration<String> keys = EN.getKeys(); keys.hasMoreElements(); ) {
            String key = keys.nextElement();
            if (!key.startsWith("help_tool_")) continue;
            String id = key.substring("help_tool_".length(), key.indexOf('_', "help_tool_".length()));
            assertNotNull(key + " belongs to no tool", ToolGuides.forButton(id));
        }
    }
}
