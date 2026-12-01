package AutoDriveEditor.GUI.View;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.GUI.Labels.MapTooltips;
import AutoDriveEditor.Managers.ShortcutManager;

import javax.swing.*;
import java.awt.event.KeyEvent;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The View menu: one checkbox per {@link ViewItem}, kept in step with the buttons that toggle
 * the same items, then the Map tooltips modes.
 */
public final class ViewMenu {

    private ViewMenu() {}

    public static JMenu create() {
        JMenu menu = new JMenu(getLocaleString("menu_view"));
        menu.setMnemonic(KeyEvent.VK_V);
        for (ViewItem item : ViewItem.values()) {
            if (item == ViewItem.ACTION_BAR) menu.addSeparator();
            JCheckBoxMenuItem checkBox = new JCheckBoxMenuItem(getLocaleString(item.localeKey), ViewState.isShown(item));
            checkBox.addActionListener(e -> ViewState.setShown(item, checkBox.isSelected()));
            ViewState.addListener(() -> checkBox.setSelected(ViewState.isShown(item)));
            menu.add(checkBox);
        }
        menu.addSeparator();
        menu.add(mapTooltipsMenu());
        return menu;
    }

    /** Off, Simple or Detailed hover boxes on the map, plus the shortcut that steps through them. */
    static JMenu mapTooltipsMenu() {
        JMenu sub = new JMenu(getLocaleString("menu_view_map_tooltips"));
        ButtonGroup group = new ButtonGroup();
        for (MapTooltips mode : MapTooltips.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(getLocaleString(mode.localeKey), MapTooltips.current() == mode);
            item.addActionListener(e -> MapTooltips.set(mode));
            MapTooltips.addListener(() -> item.setSelected(MapTooltips.current() == mode));
            group.add(item);
            sub.add(item);
        }
        sub.addSeparator();
        JMenuItem next = new JMenuItem(getLocaleString("menu_view_map_tooltips_next"));
        next.addActionListener(e -> MapTooltips.next());
        Shortcut shortcut = ShortcutManager.getUserShortcutByID(ShortcutManager.ShortcutID.MAP_TOOLTIPS_SHORTCUT);
        if (shortcut != null) ShortcutManager.registerMenuShortcut(next, shortcut, shortcut.getKeyCode(), shortcut.getModifier());
        sub.add(next);
        return sub;
    }
}
