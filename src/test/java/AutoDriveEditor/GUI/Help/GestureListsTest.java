package AutoDriveEditor.GUI.Help;

import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

/** A glyph means one thing in a list: no list shows the same gesture twice. */
public class GestureListsTest {

    private static void assertNoTwin(String list, List<GestureRow> rows) {
        Set<String> seen = new HashSet<>();
        for (GestureRow r : rows) {
            String glyph = r.mouse + " " + r.keys;
            assertTrue(list + " shows " + glyph + " twice (" + r.meaningKey + ")", seen.add(glyph));
        }
    }

    @Test
    public void noListShowsTheSameGlyphTwice() {
        for (boolean middle : new boolean[]{false, true}) {
            assertNoTwin("mouse rows middle=" + middle, MouseControls.rows(middle));
        }
    }
}
