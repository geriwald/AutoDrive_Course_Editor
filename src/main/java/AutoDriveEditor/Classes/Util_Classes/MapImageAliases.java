package AutoDriveEditor.Classes.Util_Classes;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Links a map images folder to every name a config may use for that map.
 * <p>
 * AutoDrive writes the map title in the game language into the config's MapName,
 * while the zip import names the folder after one title only. The import therefore
 * records all localized titles and the map mod name in an alias file inside the
 * folder, so a config in any language finds the imported images.
 */
public class MapImageAliases {

    public static final String ALIAS_FILE = "aliases.txt";

    /** Folder name used by the zip import for a map title. */
    public static String toFolderName(String name) {
        return name.trim().replace(" ", "_").replace(".", "_");
    }

    private static String key(String name) {
        return toFolderName(name).toLowerCase(Locale.ROOT);
    }

    public static void writeAliases(File mapFolder, Collection<String> names) throws IOException {
        Set<String> aliases = new LinkedHashSet<>();
        for (String name : names) {
            if (name != null && !name.trim().isEmpty()) aliases.add(toFolderName(name));
        }
        Files.write(new File(mapFolder, ALIAS_FILE).toPath(), aliases, StandardCharsets.UTF_8);
    }

    /**
     * Returns the name of the folder under mapImagesDir whose alias file lists one of the
     * candidate names and which holds the image {@code <folder>/<folder><nameExtension>.png},
     * or null when there is none.
     */
    public static String findFolder(File mapImagesDir, Collection<String> candidates, String nameExtension) {
        Set<String> wanted = new LinkedHashSet<>();
        for (String candidate : candidates) {
            if (candidate != null && !candidate.trim().isEmpty()) wanted.add(key(candidate));
        }
        File[] folders = mapImagesDir.listFiles(File::isDirectory);
        if (folders == null || wanted.isEmpty()) return null;
        for (File folder : folders) {
            File aliasFile = new File(folder, ALIAS_FILE);
            File image = new File(folder, folder.getName() + nameExtension + ".png");
            if (!aliasFile.isFile() || !image.isFile()) continue;
            try {
                for (String alias : Files.readAllLines(aliasFile.toPath(), StandardCharsets.UTF_8)) {
                    if (!alias.trim().isEmpty() && wanted.contains(key(alias))) return folder.getName();
                }
            } catch (IOException ignored) {
                // an unreadable alias file only means this folder cannot be matched
            }
        }
        return null;
    }

    /**
     * Reads the map mod name from careerSavegame.xml in a savegame folder.
     * FS writes {@code <mapId>modName.mapId</mapId>}, which does not depend on the game language.
     */
    public static String readModNameFromSavegame(File savegameDir) {
        if (savegameDir == null) return null;
        File career = new File(savegameDir, "careerSavegame.xml");
        if (!career.isFile()) return null;
        try {
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(career);
            NodeList mapIds = doc.getElementsByTagName("mapId");
            if (mapIds.getLength() == 0) return null;
            String mapId = mapIds.item(0).getTextContent().trim();
            if (mapId.isEmpty()) return null;
            int dot = mapId.indexOf('.');
            return dot > 0 ? mapId.substring(0, dot) : mapId;
        } catch (Exception e) {
            return null;
        }
    }
}
