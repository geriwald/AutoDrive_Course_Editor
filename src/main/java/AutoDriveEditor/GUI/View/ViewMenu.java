package AutoDriveEditor.GUI.View;

import javax.swing.*;
import java.awt.event.KeyEvent;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/** The View menu: one checkbox per {@link ViewItem}, kept in step with the buttons that toggle the same items. */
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
        return menu;
    }
}
