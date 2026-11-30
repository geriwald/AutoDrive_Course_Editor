package AutoDriveEditor.Classes.Util_Classes;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

public class MapImageAliasesTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private File mapImagesWithImportedAlps(String... extensions) throws IOException {
        File mapImages = tmp.newFolder("mapImages");
        File alps = new File(mapImages, "The_Alps");
        assertTrue(alps.mkdirs());
        for (String ext : extensions) {
            assertTrue(new File(alps, "The_Alps" + ext + ".png").createNewFile());
        }
        MapImageAliases.writeAliases(alps, Arrays.asList("The Alps", "Les Alpes", "Die Alpen", "FS25_Alpine"));
        return mapImages;
    }

    @Test
    public void folderNameReplacesSpacesAndDotsLikeTheZipImport() {
        assertEquals("Les_Alpes", MapImageAliases.toFolderName("Les Alpes"));
        assertEquals("Map_v1_2", MapImageAliases.toFolderName("Map v1.2"));
    }

    @Test
    public void localizedMapNameResolvesToTheImportedFolder() throws IOException {
        File mapImages = mapImagesWithImportedAlps("", "_HeightMap");

        assertEquals("The_Alps", MapImageAliases.findFolder(mapImages, Collections.singletonList("Les_Alpes"), ""));
        assertEquals("The_Alps", MapImageAliases.findFolder(mapImages, Collections.singletonList("Les_Alpes"), "_HeightMap"));
    }

    @Test
    public void aliasMatchIgnoresCaseAndSpaces() throws IOException {
        File mapImages = mapImagesWithImportedAlps("");

        assertEquals("The_Alps", MapImageAliases.findFolder(mapImages, Collections.singletonList("die alpen"), ""));
    }

    @Test
    public void modNameResolvesToTheImportedFolder() throws IOException {
        File mapImages = mapImagesWithImportedAlps("");

        assertEquals("The_Alps", MapImageAliases.findFolder(mapImages, Arrays.asList("Alpes_Suisses", "FS25_Alpine"), ""));
    }

    @Test
    public void unknownNameOrMissingImageGivesNoFolder() throws IOException {
        File mapImages = mapImagesWithImportedAlps("");

        assertNull(MapImageAliases.findFolder(mapImages, Collections.singletonList("Riverbend_Springs"), ""));
        assertNull("alias matches but the heightmap file is absent",
                MapImageAliases.findFolder(mapImages, Collections.singletonList("Les_Alpes"), "_HeightMap"));
        assertNull(MapImageAliases.findFolder(new File(tmp.getRoot(), "missing"), Collections.singletonList("Les_Alpes"), ""));
    }

    @Test
    public void foldersWithoutAliasFileAreIgnored() throws IOException {
        File mapImages = tmp.newFolder("mapImages");
        File manual = new File(mapImages, "Les_Alpes");
        assertTrue(manual.mkdirs());
        assertTrue(new File(manual, "Les_Alpes.png").createNewFile());

        assertNull(MapImageAliases.findFolder(mapImages, Collections.singletonList("The_Alps"), ""));
    }

    @Test
    public void modNameIsReadFromTheSavegameMapId() throws IOException {
        File savegame = tmp.newFolder("savegame1");
        Files.write(new File(savegame, "careerSavegame.xml").toPath(), (
                "<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"no\" ?>\n"
                        + "<careerSavegame revision=\"2\" valid=\"true\">\n"
                        + "  <settings>\n"
                        + "    <savegameName>Ferme</savegameName>\n"
                        + "    <mapId>FS25_Alpine.SampleModMap</mapId>\n"
                        + "    <mapTitle>Les Alpes</mapTitle>\n"
                        + "  </settings>\n"
                        + "</careerSavegame>\n").getBytes(StandardCharsets.UTF_8));

        assertEquals("FS25_Alpine", MapImageAliases.readModNameFromSavegame(savegame));
    }

    @Test
    public void noSavegameFileGivesNoModName() throws IOException {
        assertNull(MapImageAliases.readModNameFromSavegame(tmp.newFolder("routes")));
        assertNull(MapImageAliases.readModNameFromSavegame(null));
    }
}
