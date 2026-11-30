package AutoDriveEditor.GUI.Menus.ScanMenu;

import AutoDriveEditor.GUI.Checks.OutOfBoundsFix;
import AutoDriveEditor.GUI.Menus.JMenuItemBase;

import javax.swing.*;
import java.awt.event.ActionEvent;

public class OutOfBoundsFixMenu extends JMenuItemBase {

    public static JMenuItem menu_OutOfBoundsFix;

    public OutOfBoundsFixMenu() {
        menu_OutOfBoundsFix = makeMenuItem("menu_scan_fix_oob_nodes", false);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        super.actionPerformed(e);
        OutOfBoundsFix.confirmAndCentre();
    }
}
