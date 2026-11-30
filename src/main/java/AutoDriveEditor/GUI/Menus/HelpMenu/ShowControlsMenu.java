package AutoDriveEditor.GUI.Menus.HelpMenu;

import AutoDriveEditor.GUI.Menus.JCheckBoxMenuItemBase;
import AutoDriveEditor.GUI.TextPanel;

import java.awt.event.ItemEvent;

/** Help menu entry that shows the text panel, where the tool help, controls and legend live. */
public class ShowControlsMenu extends JCheckBoxMenuItemBase {

    public ShowControlsMenu() {
        makeCheckBoxMenuItem("menu_help_controls", TextPanel.isPanelVisible(), true);
        TextPanel.addStateListener(() -> {
            if (isSelected() != TextPanel.isPanelVisible()) setSelected(TextPanel.isPanelVisible());
        });
    }

    @Override
    public void itemStateChanged(ItemEvent e) {
        super.itemStateChanged(e);
        if (isSelected() != TextPanel.isPanelVisible()) TextPanel.setPanelVisible(isSelected());
    }
}
