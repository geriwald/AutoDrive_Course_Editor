package AutoDriveEditor.GUI.Menus.HelpMenu;

import AutoDriveEditor.GUI.Help.ControlsWindow;
import AutoDriveEditor.GUI.Menus.JCheckBoxMenuItemBase;

import java.awt.event.ItemEvent;

public class ShowControlsMenu extends JCheckBoxMenuItemBase {

    public ShowControlsMenu() {
        makeCheckBoxMenuItem("menu_help_controls", ControlsWindow.isOpen(), true);
        ControlsWindow.addStateListener(() -> {
            if (isSelected() != ControlsWindow.isOpen()) setSelected(ControlsWindow.isOpen());
        });
    }

    @Override
    public void itemStateChanged(ItemEvent e) {
        super.itemStateChanged(e);
        ControlsWindow.setOpen(isSelected());
    }
}
