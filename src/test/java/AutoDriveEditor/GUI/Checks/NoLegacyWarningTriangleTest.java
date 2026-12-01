package AutoDriveEditor.GUI.Checks;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.Assert.*;

/**
 * The K4 check badges replaced the old yellow warning triangles drawn centred on a node (scan
 * overlap mark, Y = -1): no code may load those icons any more, so a node can never show both.
 */
public class NoLegacyWarningTriangleTest {

    private static final Pattern LEGACY = Pattern.compile(
            "\\bWARNING_Y?_ICON\\b|warning_y?_icon\\.svg|getOverlapWarningImage|getNegativeHeightWarningImage");

    @Test
    public void noCodeLoadsTheLegacyWarningTriangle() throws IOException {
        Path root = Paths.get("src", "main", "java");
        assertTrue("run from the project directory", Files.isDirectory(root));
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                if (LEGACY.matcher(text).find()) offenders.add(root.relativize(file).toString().replace('\\', '/'));
            }
        }
        assertEquals("these files still use the legacy warning triangle", Collections.emptyList(), offenders);
    }

    @Test
    public void theLegacyTriangleImagesAreGone() {
        assertNull(NoLegacyWarningTriangleTest.class.getClassLoader().getResource("editor/nodes/warning_icon.svg"));
        assertNull(NoLegacyWarningTriangleTest.class.getClassLoader().getResource("editor/nodes/warning_y_icon.svg"));
    }
}
