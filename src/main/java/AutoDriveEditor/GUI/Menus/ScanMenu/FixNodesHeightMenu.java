package AutoDriveEditor.GUI.Menus.ScanMenu;

import AutoDriveEditor.GUI.Checks.NodeHeightFix;
import AutoDriveEditor.GUI.Menus.JMenuItemBase;

import javax.swing.*;
import java.awt.event.ActionEvent;

public class FixNodesHeightMenu extends JMenuItemBase {

    public static JMenuItem menu_FixNodesHeight;

    public FixNodesHeightMenu() {
        menu_FixNodesHeight = makeMenuItem("menu_scan_fix_node_height", false);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        super.actionPerformed(e);
        NodeHeightFix.confirmAndFix();
    }
}
