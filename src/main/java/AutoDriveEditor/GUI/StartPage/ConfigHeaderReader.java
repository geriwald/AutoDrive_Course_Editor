package AutoDriveEditor.GUI.StartPage;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the map name of a config from the first bytes of the file, without parsing the
 * whole XML (savegame configs are several MB).
 */
public final class ConfigHeaderReader {

    private static final int HEADER_BYTES = 16 * 1024;
    // savegame config: <MapName>Les_Alpes</MapName>
    private static final Pattern MAP_NAME_ELEMENT = Pattern.compile("<MapName>\\s*([^<]+?)\\s*</MapName>");
    // route manager file: <route ... map="Les_Alpes" ...>
    private static final Pattern MAP_ATTRIBUTE = Pattern.compile("<route\\b[^>]*\\bmap=\"([^\"]+)\"");

    private ConfigHeaderReader() {}

    public static String readMapName(File file) {
        if (file == null || !file.isFile()) return null;
        String header;
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = in.readNBytes(HEADER_BYTES);
            header = new String(buffer, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
        Matcher m = MAP_NAME_ELEMENT.matcher(header);
        if (m.find()) return m.group(1);
        m = MAP_ATTRIBUTE.matcher(header);
        if (m.find()) return m.group(1);
        return null;
    }
}
