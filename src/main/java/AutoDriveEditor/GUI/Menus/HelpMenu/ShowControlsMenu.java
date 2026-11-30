package AutoDriveEditor.GUI.Menus.HelpMenu;

import AutoDriveEditor.GUI.Menus.JCheckBoxMenuItemBase;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;

import java.awt.event.ItemEvent;

/** Help menu entry that shows the Help panel: tool guides, mouse rules and shortcuts. */
public class ShowControlsMenu extends JCheckBoxMenuItemBase {

    public ShowControlsMenu() {
        makeCheckBoxMenuItem("menu_help_controls", ViewState.isShown(ViewItem.HELP_PANEL), true);
        ViewState.addListener(() -> {
            if (isSelected() != ViewState.isShown(ViewItem.HELP_PANEL)) setSelected(ViewState.isShown(ViewItem.HELP_PANEL));
        });
    }

    @Override
    public void itemStateChanged(ItemEvent e) {
        super.itemStateChanged(e);
        if (isSelected() != ViewState.isShown(ViewItem.HELP_PANEL)) ViewState.setShown(ViewItem.HELP_PANEL, isSelected());
    }
}
