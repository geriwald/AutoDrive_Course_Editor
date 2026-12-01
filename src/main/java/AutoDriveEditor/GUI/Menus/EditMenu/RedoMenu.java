package AutoDriveEditor.GUI.Menus.EditMenu;

import AutoDriveEditor.GUI.Menus.JMenuItemBase;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import static AutoDriveEditor.AutoDriveEditor.changeManager;

public class RedoMenu extends JMenuItemBase {

    public static JMenuItem menu_Redo;
    /** The second key of Redo, bound on the map panel like the other alternate keys. */
    public static final KeyStroke ALTERNATE = KeyStroke.getKeyStroke(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK);

    public RedoMenu() {
        menu_Redo = makeMenuItem("menu_edit_redo", KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK, false);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        super.actionPerformed(e);
        changeManager.redo();
    }
}
