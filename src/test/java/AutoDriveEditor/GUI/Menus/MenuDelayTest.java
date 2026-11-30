package AutoDriveEditor.GUI.Menus;

import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.JMenu;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MenuDelayTest {

    @BeforeClass
    public static void headless() {
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    public void applySetsLongerSwitchDelay() {
        JMenu menu = new JMenu("test");
        assertTrue(menu.getDelay() < MenuDelay.SUBMENU_DELAY_MS);
        assertEquals(menu, MenuDelay.apply(menu));
        assertEquals(MenuDelay.SUBMENU_DELAY_MS, menu.getDelay());
    }
}
