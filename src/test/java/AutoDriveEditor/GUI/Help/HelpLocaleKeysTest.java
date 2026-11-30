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
    public void everyActionBarButtonHasALabel() {
        for (String id : new String[]{"UndoButton", "RedoButton", "CutButton", "CopyButton", "PasteButton", "MapInfoButton",
                "AutosaveButton", "SelectHiddenButton", "DisplayGridButton", "GridSnapSelectButton", "NodeSnapButton",
                "NodeSizeUpButton", "NodeSizeDownButton", "RotationSnapButton", "ContinuousConnectButton", "OpenConfigButton",
                "HelpToggle"}) assertKey("actionbar_label_" + id);
        assertKey("actionbar_group_snap");
    }

    @Test
    public void legendKeysExist() {
        LegendColours c = LegendColours.fromEditorSettings();
        for (LegendModel.NodeEntry e : LegendModel.nodeEntries(c)) assertKey(e.labelKey);
        for (LegendModel.ConnectionEntry e : LegendModel.connectionEntries(c)) assertKey(e.labelKey);
        for (LegendModel.ConnectionRow r : LegendModel.connectionRows(c)) assertKey(r.labelKey);
        assertKey("help_legend_column_main");
        assertKey("help_legend_column_secondary");
    }

    @Test
    public void mouseAndGameKeysExist() {
        List<GestureRow> rows = new ArrayList<>();
        rows.addAll(MouseControls.rows(false, false));
        rows.addAll(MouseControls.rows(true, false));
        rows.addAll(MouseControls.rows(false, true));
        rows.addAll(MouseControls.rows(true, true));
        rows.addAll(GameControlRows.rows(true));
        for (GestureRow r : rows) assertKey(r.meaningKey);
        for (GestureRow.Mouse m : GestureRow.Mouse.values()) assertKey("help_gesture_" + m.name().toLowerCase());
    }

    @Test
    public void panelKeysExist() {
        for (String k : new String[]{KeyBindingRows.GROUP_NODES, KeyBindingRows.GROUP_CURVES, KeyBindingRows.GROUP_MARKERS,
                KeyBindingRows.GROUP_ALIGN, KeyBindingRows.GROUP_EDIT, KeyBindingRows.GROUP_VIEW, KeyBindingRows.GROUP_OTHER,
                "help_panel_tooltip", "menu_help_controls", "help_section_nodes", "help_section_connections",
                "help_section_mouse", "help_keys_unassigned", "help_textpanel_tool_mode", "help_textpanel_game_mode", "help_textpanel_game_none", "help_textpanel_game_nudge", "help_textpanel_game_active", "help_textpanel_shortcuts", "help_textpanel_no_tool_hint", "panel_help_title", "panel_legend_title", "panel_close_tooltip", "panel_float", "panel_dock"}) assertKey(k);
    }
}
