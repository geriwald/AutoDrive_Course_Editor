package AutoDriveEditor.GUI.Menus.FileMenu;

import org.junit.Before;
import org.junit.Test;

import static AutoDriveEditor.GUI.MapPanel.CONFIG_SAVEGAME;
import static AutoDriveEditor.GUI.Menus.FileMenu.RecentFilesMenu.*;
import static org.junit.Assert.*;

public class RecentFilesMenuTest {

    @Before
    public void clearList() {
        recentFilesList.clear();
    }

    @Test
    public void addingStampsTheOpeningTime() {
        long before = System.currentTimeMillis();
        addToRecentFiles("/a/AutoDrive_config.xml", CONFIG_SAVEGAME);
        assertTrue(recentFilesList.getFirst().getLastOpened() >= before);
    }

    @Test
    public void reopeningMovesTheEntryToTheTopAndRefreshesItsDate() {
        addToRecentFiles("/a/AutoDrive_config.xml", CONFIG_SAVEGAME);
        recentFilesList.getFirst().setLastOpened(1L);
        addToRecentFiles("/b/AutoDrive_config.xml", CONFIG_SAVEGAME);

        addToRecentFiles("/a/AutoDrive_config.xml", CONFIG_SAVEGAME);

        assertEquals(2, recentFilesList.size());
        assertEquals("/a/AutoDrive_config.xml", recentFilesList.getFirst().getConfigPath());
        assertTrue(recentFilesList.getFirst().getLastOpened() > 1L);
    }

    @Test
    public void removingDropsTheEntry() {
        addToRecentFiles("/a/AutoDrive_config.xml", CONFIG_SAVEGAME);
        addToRecentFiles("/b/AutoDrive_config.xml", CONFIG_SAVEGAME);

        removeFromRecentFiles("/a/AutoDrive_config.xml");

        assertEquals(1, recentFilesList.size());
        assertEquals("/b/AutoDrive_config.xml", recentFilesList.getFirst().getConfigPath());
    }
}
