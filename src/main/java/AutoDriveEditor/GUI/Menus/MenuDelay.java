package AutoDriveEditor.GUI.Menus;

import javax.swing.JMenu;

public final class MenuDelay {

    /**
     * Delay in milliseconds before a menu opens or switches to another one on hover.
     * Swing's default is 200 ms, which is too short to move diagonally toward a submenu
     * without the sibling items under the pointer taking over.
     */
    public static final int SUBMENU_DELAY_MS = 400;

    private MenuDelay() {}

    public static <T extends JMenu> T apply(T menu) {
        menu.setDelay(SUBMENU_DELAY_MS);
        return menu;
    }
}
