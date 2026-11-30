package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.GUI.StartPage.GameControlsPromo;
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
        for (boolean middle : new boolean[]{false, true}) for (boolean game : new boolean[]{false, true}) {
            assertNoTwin("mouse rows middle=" + middle + " game=" + game, MouseControls.rows(middle, game));
        }
        assertNoTwin("select rows", GameControlRows.selectRows());
        assertNoTwin("chain rows", GameControlRows.chainRows());
        assertNoTwin("destination rows", GameControlRows.destinationRows());
        assertNoTwin("game rows", GameControlRows.rows(true));
        for (ToolGuides.Guide g : ToolGuides.all()) assertNoTwin(g.buttonId, ToolGuides.gameRows(g.buttonId));
        for (boolean on : new boolean[]{false, true}) assertNoTwin("start card", GameControlsPromo.content(on).gestures);
    }
}
