package AutoDriveEditor.GUI.Menus.Display;

import AutoDriveEditor.GUI.Menus.JCheckBoxMenuItemBase;

import javax.swing.*;
import java.awt.event.ItemEvent;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.XMLConfig.EditorXML.bCentredArrows;

/** Arrow style: centred arrowheads (checked) or classic ones at the end node. */
public class ShowCentredArrows extends JCheckBoxMenuItemBase {

    public ShowCentredArrows() {
        makeCheckBoxMenuItem("menu_display_centred_arrows", bCentredArrows, true);
    }

    @Override
    public void itemStateChanged(ItemEvent e) {
        super.itemStateChanged(e);
        AbstractButton menuItem = (AbstractButton) e.getItem();
        bCentredArrows = menuItem.isSelected();
        getMapPanel().repaint();
    }
}
