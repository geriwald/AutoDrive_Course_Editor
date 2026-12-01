package AutoDriveEditor.GUI.StartPage;

import AutoDriveEditor.GUI.Menus.FileMenu.RecentFilesMenu;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.GUI.MapPanel.CONFIG_SAVEGAME;
import static org.junit.Assert.*;

public class StartPageFooterTest {

    @Before
    public void list() {
        RecentFilesMenu.recentFilesList.clear();
        RecentFilesMenu.recentFilesList.add(new RecentFilesMenu.RecentEntry("/nowhere/a/AutoDrive_config.xml", CONFIG_SAVEGAME, 1L));
    }

    @After
    public void clear() {
        StartPage.setFooterFactory(null);
        RecentFilesMenu.recentFilesList.clear();
    }

    @Test
    public void footerSitsBelowTheCardsAlignedWithTheGrid() {
        JPanel footer = new JPanel();
        footer.setPreferredSize(new Dimension(300, 60));
        StartPage.setFooterFactory(() -> footer);
        StartPage page = new StartPage("/nowhere/");
        page.setSize(1280, 800);
        page.doLayout();

        assertSame(page, footer.getParent());
        int cardsBottom = 0;
        int gridLeft = Integer.MAX_VALUE;
        int gridRight = 0;
        for (Component c : page.getComponents()) {
            if (c == footer || c instanceof JLabel) continue;
            cardsBottom = Math.max(cardsBottom, c.getY() + c.getHeight());
            gridLeft = Math.min(gridLeft, c.getX());
            gridRight = Math.max(gridRight, c.getX() + c.getWidth());
        }
        assertTrue("footer below the cards", footer.getY() >= cardsBottom + 16);
        assertEquals(gridLeft, footer.getX());
        assertEquals("footer spans the grid", gridRight - gridLeft, footer.getWidth());
        assertEquals(60, footer.getHeight());
    }

    @Test
    public void noFooterByDefault() {
        StartPage page = new StartPage("/nowhere/");
        page.setSize(1280, 800);
        page.doLayout();
        for (Component c : page.getComponents()) assertTrue(c instanceof JLabel || c instanceof WhatsNewBanner || c.getHeight() == 234);
    }
}
