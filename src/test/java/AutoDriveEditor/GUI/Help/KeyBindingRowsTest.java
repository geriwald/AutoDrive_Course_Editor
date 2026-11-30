package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.GUI.Help.KeyBindingRows.Binding;
import AutoDriveEditor.GUI.Help.KeyBindingRows.Group;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.ShortcutManager;
import org.junit.BeforeClass;
import org.junit.Test;

import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.*;
import static org.junit.Assert.*;

public class KeyBindingRowsTest {

    @BeforeClass
    public static void loadLocale() {
        LocaleManager.setLocale();
    }

    private static Binding b(String id, String... keys) {
        return new Binding(id, id.toLowerCase(), Arrays.asList(keys));
    }

    @Test
    public void groupsFollowTheToolbarOrder() {
        List<Group> groups = KeyBindingRows.build(Arrays.asList(
                b("TOGGLE_SHOW_GRID_SHORTCUT", "G"),
                b("CUT_SHORTCUT", "Ctrl", "X"),
                b("ADD_MARKER_SHORTCUT", "W"),
                b("MOVE_NODE_SHORTCUT", "M")));
        assertEquals(4, groups.size());
        assertEquals(KeyBindingRows.GROUP_NODES, groups.get(0).titleKey);
        assertEquals(KeyBindingRows.GROUP_MARKERS, groups.get(1).titleKey);
        assertEquals(KeyBindingRows.GROUP_EDIT, groups.get(2).titleKey);
        assertEquals(KeyBindingRows.GROUP_VIEW, groups.get(3).titleKey);
    }

    @Test
    public void unknownShortcutsGoToTheLastGroup() {
        List<Group> groups = KeyBindingRows.build(Arrays.asList(b("SOMETHING_NEW_SHORTCUT", "Q"), b("COPY_SHORTCUT", "Ctrl", "C")));
        assertEquals(KeyBindingRows.GROUP_OTHER, groups.get(groups.size() - 1).titleKey);
    }

    @Test
    public void nodeRowsFollowTheToolbarOrder() {
        Group nodes = KeyBindingRows.build(Arrays.asList(b("DELETE_SHORTCUT", "Delete"), b("ROTATE_NODES_SHORTCUT", "R"),
                b("NODE_PRIORITY_SHORTCUT", "P"), b("MOVE_NODE_SHORTCUT", "M"), b("FLIP_CONNECTION_SHORTCUT", "F"),
                b("NEW_LINEAR_LINE_SHORTCUT", "L"), b("NEW_NODE_SHORTCUT", "N"))).get(0);
        List<String> ids = new java.util.ArrayList<>();
        for (Binding row : nodes.rows) ids.add(row.id);
        assertEquals(Arrays.asList("NEW_NODE_SHORTCUT", "NODE_PRIORITY_SHORTCUT",
                "MOVE_NODE_SHORTCUT", "ROTATE_NODES_SHORTCUT", "DELETE_SHORTCUT"), ids);
    }

    @Test
    public void linkRowsShareTheLinksGroupWithTheCurves() {
        List<Group> groups = KeyBindingRows.build(Arrays.asList(b("BEZIER_CURVE_SHORTCUT", "B"), b("FLIP_CONNECTION_SHORTCUT", "F"),
                b("CYCLE_CONNECTION_TYPE_SHORTCUT", "C"), b("CUT_LINK_SHORTCUT", "X"), b("NEW_LINEAR_LINE_SHORTCUT", "L"), b("MOVE_NODE_SHORTCUT", "M")));
        assertEquals(KeyBindingRows.GROUP_LINKS, groups.get(1).titleKey);
        List<String> ids = new java.util.ArrayList<>();
        for (Binding row : groups.get(1).rows) ids.add(row.id);
        assertEquals(Arrays.asList("NEW_LINEAR_LINE_SHORTCUT", "CYCLE_CONNECTION_TYPE_SHORTCUT", "FLIP_CONNECTION_SHORTCUT",
                "CUT_LINK_SHORTCUT", "BEZIER_CURVE_SHORTCUT"), ids);
    }

    @Test
    public void alignRowsFollowTheToolbarOrder() {
        Group align = KeyBindingRows.build(Arrays.asList(b("DISTRIBUTE_NODES_EVENLY_SHORTCUT", "Shift", "E"),
                b("ALIGN_NODES_ON_LINE_SHORTCUT", "Shift", "L"))).get(0);
        assertEquals("ALIGN_NODES_ON_LINE_SHORTCUT", align.rows.get(0).id);
    }

    @Test
    public void unknownRowsKeepTheInputOrder() {
        Group other = KeyBindingRows.build(Arrays.asList(b("NEW_B_SHORTCUT", "B"), b("NEW_A_SHORTCUT", "A"))).get(0);
        assertEquals("NEW_B_SHORTCUT", other.rows.get(0).id);
        assertEquals("NEW_A_SHORTCUT", other.rows.get(1).id);
    }

    @Test
    public void noBindingsGiveNoGroups() {
        assertTrue(KeyBindingRows.build(Collections.emptyList()).isEmpty());
    }

    @Test
    public void everyDefaultShortcutHasAToolbarGroup() {
        new ShortcutManager();
        for (Shortcut s : ShortcutManager.getDefaultShortcutList()) {
            assertTrue("no group for " + s.getId(), KeyBindingRows.GROUP_OF.containsKey(s.getId().name()));
        }
    }

    @Test
    public void bindingSplitsModifiersAndKey() {
        Shortcut s = new Shortcut(DELETE_MARKER_SHORTCUT, "panel_config_tab_keybinds_shortcut_delete_marker", KeyEvent.VK_D, KeyEvent.SHIFT_DOWN_MASK);
        Binding binding = Binding.of(s);
        assertEquals(Arrays.asList("Shift", "D"), binding.keys);
        assertEquals("DELETE_MARKER_SHORTCUT", binding.id);
        assertFalse(binding.label.isEmpty());
    }

    @Test
    public void clearedShortcutHasNoKeys() {
        Shortcut s = new Shortcut(MOVE_NODE_SHORTCUT, "panel_config_tab_keybinds_shortcut_move_node", 0, 0);
        assertTrue(Binding.of(s).keys.isEmpty());
    }

    @Test
    public void rowsFollowARebind() {
        new ShortcutManager();
        ShortcutManager.addAllDefaultShortcuts();
        Shortcut move = ShortcutManager.getUserShortcutByID(MOVE_NODE_SHORTCUT);
        move.setKeyCode(KeyEvent.VK_K);
        move.setModifiers(KeyEvent.CTRL_DOWN_MASK);
        Binding row = null;
        for (Group g : KeyBindingRows.fromShortcuts(ShortcutManager.getAllShortcuts())) {
            for (Binding r : g.rows) if (r.id.equals("MOVE_NODE_SHORTCUT")) row = r;
        }
        assertNotNull(row);
        assertEquals(Arrays.asList("Ctrl", "K"), row.keys);
    }
}
