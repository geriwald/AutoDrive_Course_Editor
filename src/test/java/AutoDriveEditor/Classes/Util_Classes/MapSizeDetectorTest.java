package AutoDriveEditor.Classes.Util_Classes;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.*;

public class MapSizeDetectorTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static final String MOD_DESC =
            "<modDesc descVersion=\"99\"><maps><map id=\"map.i3d\" configFilename=\"config/map.xml\"/></maps></modDesc>";

    private static String mapXml(int size) {
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<map width=\"" + size + "\" height=\"" + size + "\" imageFilename=\"overview.png\"/>";
    }

    private File savegame(String mapId) throws IOException {
        File dir = tmp.newFolder("savegames", "savegame3");
        String xml = "<careerSavegame><settings><mapId>" + mapId + "</mapId></settings></careerSavegame>";
        Files.write(new File(dir, "careerSavegame.xml").toPath(), xml.getBytes(StandardCharsets.UTF_8));
        return dir;
    }

    private File modsFolderWithZip(String modName, int size) throws IOException {
        File mods = tmp.newFolder("mods");
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(new File(mods, modName + ".zip")))) {
            put(z, "modDesc.xml", MOD_DESC);
            put(z, "config/map.xml", mapXml(size));
        }
        return mods;
    }

    private static void put(ZipOutputStream z, String name, String text) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(text.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }

    @Test
    public void readsTheSizeFromTheMapXmlInsideAModZip() throws IOException {
        File save = savegame("FS25_Test_4X.map.i3d");
        File mods = modsFolderWithZip("FS25_Test_4X", 4096);
        assertEquals(4096, MapSizeDetector.detectSizeMetres(save, mods));
    }

    @Test
    public void readsTheSizeFromAnUnzippedModFolder() throws IOException {
        File save = savegame("FS25_Test_16X.map.i3d");
        File mods = tmp.newFolder("mods");
        File mod = new File(mods, "FS25_Test_16X");
        assertTrue(new File(mod, "config").mkdirs());
        Files.write(new File(mod, "modDesc.xml").toPath(), MOD_DESC.getBytes(StandardCharsets.UTF_8));
        Files.write(new File(mod, "config/map.xml").toPath(), mapXml(8192).getBytes(StandardCharsets.UTF_8));
        assertEquals(8192, MapSizeDetector.detectSizeMetres(save, mods));
    }

    @Test
    public void unknownWhenTheModIsNotInstalled() throws IOException {
        File save = savegame("FS25_Missing.map.i3d");
        assertEquals(0, MapSizeDetector.detectSizeMetres(save, tmp.newFolder("mods")));
    }

    @Test
    public void unknownForABaseGameMapWithoutAModFile() throws IOException {
        File save = savegame("MapUS.MapUS");
        assertEquals(0, MapSizeDetector.detectSizeMetres(save, tmp.newFolder("mods")));
    }

    @Test
    public void unknownWhenThereIsNoSavegameOrModsFolder() {
        assertEquals(0, MapSizeDetector.detectSizeMetres(null, null));
        assertEquals(0, MapSizeDetector.detectSizeMetres(new File("/nonexistent/savegame"), new File("/nonexistent/mods")));
    }

    @Test
    public void scaleIsTheSizeOverTheDefault2kmMap() {
        assertEquals(1, MapSizeDetector.scaleFor(2048));
        assertEquals(2, MapSizeDetector.scaleFor(4096));
        assertEquals(4, MapSizeDetector.scaleFor(8192));
        assertEquals(8, MapSizeDetector.scaleFor(16384));
    }

    @Test
    public void scaleIsZeroWhenTheSizeIsUnknownAndNeverBelowOne() {
        assertEquals(0, MapSizeDetector.scaleFor(0));
        assertEquals(0, MapSizeDetector.scaleFor(-5));
        assertEquals(1, MapSizeDetector.scaleFor(1024));
    }

    @Test
    public void parsesTheWidthOfAMapXml() {
        assertEquals(4096, MapSizeDetector.parseWidth(mapXml(4096).getBytes(StandardCharsets.UTF_8)));
        assertEquals(0, MapSizeDetector.parseWidth("<map/>".getBytes(StandardCharsets.UTF_8)));
        assertEquals(0, MapSizeDetector.parseWidth("not xml".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    public void theMissingImageHelpNamesTheFolderTheFileAndTheSize() {
        String text = MapSizeDetector.missingImageHelp("Flat_Acres_4X_map", 4096);
        assertTrue(text, text.contains("mapImages/Flat_Acres_4X_map/Flat_Acres_4X_map.png"));
        assertTrue(text, text.contains("4096"));
        assertTrue(text, text.contains("2048"));
        assertTrue(MapSizeDetector.missingImageHelp("X", 0).contains("mapImages/X/X.png"));
    }
}
