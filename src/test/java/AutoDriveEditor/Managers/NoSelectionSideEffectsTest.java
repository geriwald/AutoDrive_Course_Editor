package AutoDriveEditor.Managers;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.Assert.*;

/**
 * Selection rule 2: an action never selects the nodes it changed. Only the selection gestures
 * (Select tool, Move widget anchor), the Checks panel's Show button and undo may add nodes to the
 * selection, so a new tool that does it fails here instead of reaching the user.
 */
public class NoSelectionSideEffectsTest {

    private static final Pattern SELECTS = Pattern.compile("\\b(selectOnly|addToMultiSelectList)\\s*\\(");

    private static final Set<String> ALLOWED = new HashSet<>(Arrays.asList(
            // defines them
            "AutoDriveEditor/Managers/MultiSelectManager.java",
            // the Select tool's click
            "AutoDriveEditor/GUI/Buttons/Toolbar/Nodes/MultiSelectButton.java",
            // the Move widget's click picks its anchor
            "AutoDriveEditor/Classes/Widgets/MoveWidget.java",
            // the Show button of a check line selects the nodes it shows, it changes nothing
            "AutoDriveEditor/GUI/Checks/ChecksPanel.java"));

    @Test
    public void onlySelectionGesturesAddNodesToTheSelection() throws IOException {
        Path root = Paths.get("src", "main", "java");
        assertTrue("run from the project directory", Files.isDirectory(root));
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                String relative = root.relativize(file).toString().replace('\\', '/');
                if (ALLOWED.contains(relative)) continue;
                String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                if (SELECTS.matcher(text).find()) offenders.add(relative);
            }
        }
        assertEquals("these files select nodes as a side effect", Collections.emptyList(), offenders);
    }
}
