package AutoDriveEditor.Locale;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

/** Every line of the English locale file is a comment, blank, or key=value: no text spilled onto a line of its own. */
public class LocaleFileShapeTest {

    @Test
    public void everyLineIsAKeyValuePair() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/locale/AutoDriveEditor_en_US.properties");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.ISO_8859_1))) {
            String line, previous = "";
            int n = 0;
            while ((line = r.readLine()) != null) {
                n++;
                boolean continued = previous.endsWith("\\");
                previous = line;
                if (continued || line.trim().isEmpty() || line.startsWith("#") || line.startsWith("!")) continue;
                assertTrue("line " + n + " is not key=value: " + line, line.matches("^[A-Za-z0-9_.\\-]+\\s*=.*"));
            }
        }
    }
}
