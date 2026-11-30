package AutoDriveEditor.GUI.Help;

import org.junit.Test;

import java.util.*;

import static org.junit.Assert.assertTrue;

/** Every text the Controls &amp; Legend panel shows has an English string. */
public class HelpLocaleKeysTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    private static void assertKey(String key) {
        assertTrue("missing locale key " + key, EN.containsKey(key));
    }

    @Test
    public void legendKeysExist() {
        LegendColours c = LegendColours.fromEditorSettings();
        for (LegendModel.NodeEntry e : LegendModel.nodeEntries(c)) assertKey(e.labelKey);
        for (LegendModel.ConnectionEntry e : LegendModel.connectionEntries(c)) assertKey(e.labelKey);
    }

    @Test
    public void mouseAndGameKeysExist() {
        List<GestureRow> rows = new ArrayList<>();
        rows.addAll(MouseControls.rows(false));
        rows.addAll(MouseControls.rows(true));
        rows.addAll(GameControlRows.rows(true));
        for (GestureRow r : rows) assertKey(r.meaningKey);
        for (GestureRow.Mouse m : GestureRow.Mouse.values()) assertKey("help_gesture_" + m.name().toLowerCase());
    }

    @Test
    public void panelKeysExist() {
        for (String k : new String[]{KeyBindingRows.GROUP_NODES, KeyBindingRows.GROUP_CURVES, KeyBindingRows.GROUP_MARKERS,
                KeyBindingRows.GROUP_ALIGN, KeyBindingRows.GROUP_EDIT, KeyBindingRows.GROUP_VIEW, KeyBindingRows.GROUP_OTHER,
                "help_panel_title", "help_panel_tooltip", "menu_help_controls", "help_section_nodes", "help_section_connections",
                "help_section_mouse", "help_section_keyboard", "help_section_game", "help_keys_unassigned"}) assertKey(k);
    }
}
