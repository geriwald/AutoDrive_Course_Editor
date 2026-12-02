package AutoDriveEditor.Classes.Util_Classes;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Finds the real size of a map mod from the mod's own plain-text map.xml, so the editor can pick the
 * right map scale. Only the XML files are read, never a model or other game asset.
 */
public final class MapSizeDetector {

    /** The side, in metres, of the map the editor shows at scale 1. */
    public static final int BASE_SIZE_METRES = 2048;

    private MapSizeDetector() {}

    /** The map side in metres, or 0 when it cannot be told (base game map, mod not found...). */
    public static int detectSizeMetres(File savegameDir, File modsDir) {
        if (savegameDir == null || modsDir == null) return 0;
        String modName = MapImageAliases.readModNameFromSavegame(savegameDir);
        if (modName == null) return 0;
        try {
            File zip = new File(modsDir, modName + ".zip");
            if (zip.isFile()) return sizeFromZip(zip);
            File folder = new File(modsDir, modName);
            if (folder.isDirectory()) return sizeFromFolder(folder);
        } catch (Exception e) {
            // an unreadable mod only means the size stays unknown
        }
        return 0;
    }

    /** Map scale for a size: 1 for 2 km, 2 for 4 km, 4 for 8 km. 0 when the size is unknown. */
    public static int scaleFor(int sizeMetres) {
        if (sizeMetres <= 0) return 0;
        return Math.max(1, Math.round(sizeMetres / (float) BASE_SIZE_METRES));
    }

    static int parseWidth(byte[] mapXml) {
        try {
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(stripBom(mapXml)));
            Element root = doc.getDocumentElement();
            if (!"map".equals(root.getTagName())) return 0;
            return Integer.parseInt(root.getAttribute("width").trim());
        } catch (Exception e) {
            return 0;
        }
    }

    /** What to tell the user when the map has no image: where to put one and what it must cover. */
    public static String missingImageHelp(String mapName, int sizeMetres) {
        StringBuilder sb = new StringBuilder();
        sb.append("No map image was found for '").append(mapName).append("'. The nodes are drawn on a plain background");
        if (sizeMetres > 0) sb.append(" of the map's real size (").append(sizeMetres).append(" m)");
        sb.append(".\nTo show a picture, save it as a square PNG named mapImages/").append(mapName).append('/').append(mapName)
          .append(".png next to the editor and reload the config. It must cover the whole map");
        if (sizeMetres > 0) sb.append(" (").append(sizeMetres).append(" m)");
        sb.append("; it is scaled to ").append(BASE_SIZE_METRES).append(" px.");
        return sb.toString();
    }

    private static int sizeFromZip(File zip) throws Exception {
        try (ZipFile zf = new ZipFile(zip)) {
            byte[] desc = read(zf, "modDesc.xml");
            String config = configFilename(desc);
            if (config == null) return 0;
            byte[] map = read(zf, config);
            return map == null ? 0 : parseWidth(map);
        }
    }

    private static int sizeFromFolder(File folder) throws Exception {
        File desc = new File(folder, "modDesc.xml");
        if (!desc.isFile()) return 0;
        String config = configFilename(Files.readAllBytes(desc.toPath()));
        if (config == null) return 0;
        File map = new File(folder, config);
        return map.isFile() ? parseWidth(Files.readAllBytes(map.toPath())) : 0;
    }

    private static byte[] read(ZipFile zf, String name) throws Exception {
        ZipEntry entry = zf.getEntry(name);
        if (entry == null) return null;
        try (InputStream in = zf.getInputStream(entry)) {
            return in.readAllBytes();
        }
    }

    private static String configFilename(byte[] modDesc) throws Exception {
        if (modDesc == null) return null;
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(stripBom(modDesc)));
        org.w3c.dom.NodeList maps = doc.getElementsByTagName("map");
        if (maps.getLength() == 0) return null;
        String config = ((Element) maps.item(0)).getAttribute("configFilename").trim();
        if (config.isEmpty() || config.startsWith("/") || config.contains("..")) return null;
        return config;
    }

    private static byte[] stripBom(byte[] data) {
        if (data.length >= 3 && (data[0] & 0xFF) == 0xEF && (data[1] & 0xFF) == 0xBB && (data[2] & 0xFF) == 0xBF) {
            byte[] out = new byte[data.length - 3];
            System.arraycopy(data, 3, out, 0, out.length);
            return out;
        }
        return data;
    }
}
