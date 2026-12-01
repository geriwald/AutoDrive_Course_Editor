package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.Help.ToolGuides;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

import static org.junit.Assert.*;

/**
 * A tool's tooltip is its short name, the same "what" sentence as the Help panel, and its shortcut
 * as an SVG key cap: no text of its own, nothing that changes with the tool's settings.
 */
public class ToolTooltipsTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    private static List<BaseButton> guidedTools() {
        List<BaseButton> tools = new ArrayList<>();
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) if (ToolGuides.forButton(b.getButtonID()) != null) tools.add(b);
        return tools;
    }

    private static <T> List<T> all(Container c, Class<T> type) {
        List<T> into = new ArrayList<>();
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) into.addAll(all((Container) ch, type));
        }
        return into;
    }

    @Test
    public void theTooltipIsTheNameTheHelpDescriptionAndTheShortcut() {
        List<BaseButton> tools = guidedTools();
        assertTrue(tools.size() >= 15);
        for (BaseButton b : tools) {
            String id = b.getButtonID();
            String what = LocaleManager.getLocaleString(ToolGuides.forButton(id).whatKey);
            assertEquals(id, what, b.toolTipDescription());
            String raw = b.rawToolTip();
            assertTrue(id + ": " + raw, raw.startsWith(ToolPanel.toolName(b) + "\n" + what));
            JToolTip tip = b.getButton().createToolTip();
            assertTrue(id + " custom tooltip", tip instanceof ToolToolTip);
            List<String> texts = new ArrayList<>();
            for (JLabel l : all(tip, JLabel.class)) texts.add(l.getText());
            for (AutoDriveEditor.GUI.Help.WrappedText t : all(tip, AutoDriveEditor.GUI.Help.WrappedText.class)) texts.add(t.getText());
            assertTrue(id + " " + texts, texts.contains(ToolPanel.toolName(b)));
            assertTrue(id + " " + texts, texts.contains(what));
            if (!b.getShortcutKey().isEmpty()) {
                assertTrue(id + " " + texts, texts.contains("Shortcut:"));
                assertFalse(id, all(tip, LegendSymbols.KeyCaps.class).isEmpty());
            }
        }
    }

    private static final String[] STALE = {"right click this button", "right click the tool button", "continuous", "click to turn",
            "game control", "mode", "{", "( left click", "legacy"};

    private static void assertOneSource(BaseButton b) {
        String id = b.getButtonID(), description = b.toolTipDescription();
        assertNotNull(id + " has one description", description);
        assertTrue(id + ": " + b.rawToolTip(), b.rawToolTip().startsWith(b.toolTipName() + "\n" + description));
        assertTrue(id, b.getButton().createToolTip() instanceof ToolToolTip);
        String lower = b.rawToolTip().toLowerCase();
        for (String stale : STALE) assertFalse(id + " stale \"" + stale + "\": " + b.rawToolTip(), lower.contains(stale));
    }

    @Test
    public void everyToolbarAndActionBarButtonHasOneDescription() {
        int n = 0;
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) { assertOneSource(b); n++; }
        for (BaseButton b : ActionBar.barButtons()) { assertOneSource(b); n++; }
        assertTrue(n >= 30);
    }

    @Test
    public void theToolPanelButtonsShareTheirDescriptions() {
        JComponent page = SharedToolbar.byId("LinkButton").createToolOptions();
        Map<String, String> expected = new HashMap<>();
        expected.put(EN.getString("toolpanel_pending_reverse"), EN.getString("help_action_PendingFlip_what"));
        expected.put(EN.getString("toolpanel_pending_reset"), EN.getString("help_action_PendingReset_what"));
        expected.put(EN.getString("toolpanel_pending_cancel"), EN.getString("help_action_PendingCancel_what"));
        expected.put(EN.getString("toolpanel_pending_apply"), EN.getString("controls_link_enter"));
        int seen = 0;
        for (JButton button : all(page, JButton.class)) {
            String description = expected.get(button.getText());
            if (description == null) continue;
            seen++;
            JToolTip tip = button.createToolTip();
            assertTrue(button.getText(), tip instanceof ToolToolTip);
            List<String> texts = new ArrayList<>();
            for (AutoDriveEditor.GUI.Help.WrappedText t : all(tip, AutoDriveEditor.GUI.Help.WrappedText.class)) texts.add(t.getText());
            assertTrue(button.getText() + " " + texts, texts.contains(description));
        }
        assertEquals(4, seen);
    }

    @Test
    public void menuAcceleratorsShowAsTheShortcut() {
        SharedToolbar.get();
        // other tests swap these menu items for plain stubs: build the real ones again
        new AutoDriveEditor.GUI.Menus.EditMenu.UndoMenu();
        new AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu();
        for (BaseButton b : ActionBar.barButtons()) b.updateTooltip();
        Map<String, JMenuItem> items = new HashMap<>();
        items.put("UndoButton", AutoDriveEditor.GUI.Menus.EditMenu.UndoMenu.menu_Undo);
        items.put("RedoButton", AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu.menu_Redo);
        for (BaseButton b : ActionBar.barButtons()) {
            JMenuItem item = items.get(b.getButtonID());
            if (item == null) continue;
            KeyStroke k = item.getAccelerator();
            assertNotNull(b.getButtonID(), k);
            String expected = AutoDriveEditor.Classes.KeyBinds.Shortcut.keyText(k);
            assertTrue(b.getButtonID() + ": " + b.rawToolTip(), b.rawToolTip().contains("( Shortcut: " + expected));
            JToolTip tip = b.getButton().createToolTip();
            List<LegendSymbols.KeyCaps> caps = all(tip, LegendSymbols.KeyCaps.class);
            assertEquals(b.getButtonID(), Arrays.asList(expected.split("\\s+\\+\\s+")), caps.get(0).keys());
            items.remove(b.getButtonID());
        }
        assertTrue("Undo and Redo found: " + items.keySet(), items.isEmpty());
    }

    @Test
    public void redoIsCtrlYWithCtrlShiftZAsSecondKey() {
        SharedToolbar.get();
        new AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu();
        JMenuItem redo = AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu.menu_Redo;
        assertEquals(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_Y, java.awt.event.InputEvent.CTRL_DOWN_MASK), redo.getAccelerator());
        KeyStroke second = KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_Z, java.awt.event.InputEvent.CTRL_DOWN_MASK | java.awt.event.InputEvent.SHIFT_DOWN_MASK);
        assertEquals(second, AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu.ALTERNATE);
        InputMap map = AutoDriveEditor.AutoDriveEditor.getMapPanel().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        Object name = map.get(second);
        assertNotNull("Ctrl + Shift + Z is bound on the map", name);
        assertNotNull(AutoDriveEditor.AutoDriveEditor.getMapPanel().getActionMap().get(name));
        assertNull("a bare Shift + Z does nothing", map.get(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_Z, java.awt.event.InputEvent.SHIFT_DOWN_MASK)));
        BaseButton button = null;
        for (BaseButton b : ActionBar.barButtons()) if (b.getButtonID().equals("RedoButton")) button = b;
        button.updateTooltip();
        assertTrue(button.rawToolTip(), button.rawToolTip().endsWith("( Shortcut: Ctrl + Y / Ctrl + Shift + Z )"));
        assertEquals(2, all(button.getButton().createToolTip(), LegendSymbols.KeyCaps.class).size());
    }

    @Test
    public void theTooltipDoesNotFollowTheToolSettings() {
        BaseButton link = SharedToolbar.byId("LinkButton");
        LinkType saved = ToolSettings.getLinkType();
        try {
            ToolSettings.setLinkType(LinkType.ONE_WAY);
            link.updateTooltip();
            String before = link.rawToolTip();
            ToolSettings.setLinkType(LinkType.TWO_WAY);
            link.updateTooltip();
            assertEquals(before, link.rawToolTip());
            assertFalse(before, before.contains("One-way"));
        } finally {
            ToolSettings.setLinkType(saved);
        }
    }

    @Test
    public void theOldTooltipTextsAreGone() {
        for (String key : new String[]{"toolbar_nodes_select_name_tooltip", "toolbar_nodes_node_tooltip", "toolbar_link_tooltip",
                "toolbar_nodes_rotate_tooltip", "toolbar_nodes_remove_tooltip", "toolbar_nodes_flip_tooltip", "toolbar_nodes_cut_link_tooltip",
                "toolbar_nodes_merge_tooltip", "toolbar_markers_add_tooltip", "toolbar_markers_delete_tooltip", "toolbar_markers_edit_tooltip",
                "toolbar_align_horizontal_tooltip", "toolbar_align_vertical_tooltip", "toolbar_align_depth_tooltip", "toolbar_align_line_tooltip",
                "toolbar_align_distribute_tooltip", "toolbar_align_fix_height_tooltip", "toolbar_align_edit_tooltip"}) {
            assertFalse(key, EN.containsKey(key));
        }
    }
}
