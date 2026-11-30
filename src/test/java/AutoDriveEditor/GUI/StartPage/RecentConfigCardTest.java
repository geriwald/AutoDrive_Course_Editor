package AutoDriveEditor.GUI.StartPage;

import AutoDriveEditor.GUI.Menus.FileMenu.RecentFilesMenu.RecentEntry;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static AutoDriveEditor.GUI.MapPanel.CONFIG_ROUTEMANAGER;
import static AutoDriveEditor.GUI.MapPanel.CONFIG_SAVEGAME;
import static org.junit.Assert.*;

public class RecentConfigCardTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private File writeConfig(String folder, String name, String content) throws IOException {
        File dir = new File(tmp.getRoot(), folder);
        assertTrue(dir.mkdirs() || dir.isDirectory());
        File f = new File(dir, name);
        Files.write(f.toPath(), content.getBytes(StandardCharsets.UTF_8));
        return f;
    }

    @Test
    public void readsMapNameFromTheSavegameConfigHeader() throws IOException {
        File f = writeConfig("savegame2", "AutoDrive_config.xml",
                "<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"no\"?>\n<AutoDrive>\n  <version>3.0.1.4</version>\n  <MapName>Les_Alpes</MapName>\n</AutoDrive>\n");
        assertEquals("Les_Alpes", ConfigHeaderReader.readMapName(f));
    }

    @Test
    public void readsMapNameFromARouteManagerFile() throws IOException {
        File f = writeConfig("autoDrive", "routes.xml",
                "<?xml version=\"1.0\"?>\n<routes><route name=\"a\" map=\"The_Alps\" fileName=\"a.xml\"/></routes>\n");
        assertEquals("The_Alps", ConfigHeaderReader.readMapName(f));
    }

    @Test
    public void mapNameIsNullWhenTheHeaderHasNone() throws IOException {
        File f = writeConfig("x", "other.xml", "<?xml version=\"1.0\"?>\n<Other/>\n");
        assertNull(ConfigHeaderReader.readMapName(f));
        assertNull(ConfigHeaderReader.readMapName(new File(tmp.getRoot(), "missing.xml")));
    }

    @Test
    public void cardCarriesMapNameSavegameAndDate() throws IOException {
        File f = writeConfig("savegame2", "AutoDrive_config.xml", "<AutoDrive><MapName>Les_Alpes</MapName></AutoDrive>");
        RecentEntry entry = new RecentEntry(f.getAbsolutePath(), CONFIG_SAVEGAME, 1_700_000_000_000L);

        RecentConfigCard card = RecentConfigCard.from(entry);

        assertEquals("Les_Alpes", card.getMapName());
        assertEquals("Les Alpes", card.getDisplayName());
        assertEquals("savegame2", card.getSavegameName());
        assertEquals(1_700_000_000_000L, card.getLastOpened());
        assertFalse(card.isMissing());
        assertEquals(CONFIG_SAVEGAME, card.getConfigType());
        assertEquals(f.getAbsolutePath(), card.getPath());
    }

    @Test
    public void cardIsMissingWhenTheFileIsGone() {
        File gone = new File(tmp.getRoot(), "savegame9/AutoDrive_config.xml");
        RecentConfigCard card = RecentConfigCard.from(new RecentEntry(gone.getAbsolutePath(), CONFIG_SAVEGAME, 0L));

        assertTrue(card.isMissing());
        assertNull(card.getMapName());
        assertEquals("savegame9", card.getSavegameName());
        // without a map name the card falls back to the file name
        assertEquals("AutoDrive_config.xml", card.getDisplayName());
    }

    @Test
    public void routeManagerCardUsesTheFolderAsSavegame() throws IOException {
        File f = writeConfig("autoDrive", "routes.xml", "<routes><route map=\"The_Alps\"/></routes>");
        RecentConfigCard card = RecentConfigCard.from(new RecentEntry(f.getAbsolutePath(), CONFIG_ROUTEMANAGER, 0L));
        assertEquals("The_Alps", card.getMapName());
        assertEquals("autoDrive", card.getSavegameName());
        assertEquals(CONFIG_ROUTEMANAGER, card.getConfigType());
    }
}
