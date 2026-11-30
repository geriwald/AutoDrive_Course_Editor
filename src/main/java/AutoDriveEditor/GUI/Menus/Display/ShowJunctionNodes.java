package AutoDriveEditor.GUI.Menus.Display;

import AutoDriveEditor.GUI.Menus.JCheckBoxMenuItemBase;

import javax.swing.*;
import java.awt.event.ItemEvent;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.XMLConfig.EditorXML.bShowJunctionNodes;

public class ShowJunctionNodes extends JCheckBoxMenuItemBase {

    public ShowJunctionNodes() {
        makeCheckBoxMenuItem("menu_display_show_junction_nodes", bShowJunctionNodes, true);
    }

    @Override
    public void itemStateChanged(ItemEvent e) {
        super.itemStateChanged(e);
        AbstractButton menuItem = (AbstractButton) e.getItem();
        bShowJunctionNodes = menuItem.isSelected();
        getMapPanel().repaint();
    }
}
