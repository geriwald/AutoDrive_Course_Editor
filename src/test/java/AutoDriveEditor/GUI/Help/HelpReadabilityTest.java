package AutoDriveEditor.GUI.Help;

import org.junit.BeforeClass;
import org.junit.Test;

import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.*;

/** The Help says one thing per line, and its key caps never come apart from their brackets. */
public class HelpReadabilityTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    @BeforeClass
    public static void locale() { AutoDriveEditor.Locale.LocaleManager.setLocale(); }

    @Test
    public void noStepsTextJoinsTwoIdeasWithASemicolon() {
        for (String key : EN.keySet()) {
            if (key.startsWith("help_tool_") && key.endsWith("_steps")) assertFalse(key + ": " + EN.getString(key), EN.getString(key).contains(";"));
        }
    }

    @Test
    public void noLineEndsWithAnOpeningBracketOrStartsWithAClosingOne() {
        String select = EN.getString("help_select_phrase");
        for (String key : EN.keySet()) {
            if (!key.startsWith("help_tool_") || !key.endsWith("_steps")) continue;
            for (String step : ToolGuides.lines(EN.getString(key), select)) {
                WrappedText text = new WrappedText(step);
                for (int width = 120; width <= 400; width += 7) {
                    text.setSize(width, 400);
                    List<String> lines = text.renderedLines();
                    for (String line : lines) {
                        assertFalse(key + " @" + width + " ends with '(': " + lines, line.trim().endsWith("("));
                        assertFalse(key + " @" + width + " starts with ')': " + lines, line.trim().startsWith(")"));
                    }
                }
            }
        }
    }

    @Test
    public void aKeyCapSitsRightAgainstItsBrackets() {
        WrappedText text = new WrappedText("Apply (Enter) now");
        text.setSize(400, 100);
        List<int[]> places = text.placedPieces();
        // "(" , "Enter", ")" placed one against the other: no gap between them
        assertEquals(text.pieceEnd(places.get(1)), places.get(2)[0]);
        assertEquals(text.pieceEnd(places.get(2)), places.get(3)[0]);
    }
}
