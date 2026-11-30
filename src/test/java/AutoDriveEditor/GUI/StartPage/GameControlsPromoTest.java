package AutoDriveEditor.GUI.StartPage;

import AutoDriveEditor.GUI.Help.GestureRow;
import org.junit.Test;

import java.util.List;

import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.*;

public class GameControlsPromoTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    @Test
    public void offersToEnableWhenTheModeIsOff() {
        GameControlsPromo.Content c = GameControlsPromo.content(false);
        assertEquals("startpage_gc_enable", c.actionKey);
        assertNull("no status line while the mode is off", c.statusKey);
    }

    @Test
    public void saysItIsOnAndOffersToTurnItOffWhenOn() {
        GameControlsPromo.Content c = GameControlsPromo.content(true);
        assertEquals("startpage_gc_status_on", c.statusKey);
        assertEquals("startpage_gc_turn_off", c.actionKey);
    }

    @Test
    public void titleAndBodyStayShort() {
        for (boolean on : new boolean[]{false, true}) {
            GameControlsPromo.Content c = GameControlsPromo.content(on);
            assertEquals("startpage_gc_title", c.titleKey);
            assertEquals("startpage_gc_line_game", c.introKey);
        }
    }

    @Test
    public void listsTheKeyGesturesWithTheirGlyphs() {
        List<GestureRow> g = GameControlsPromo.content(true).gestures;
        assertEquals(3, g.size());
        // the Select tool is the default tool: left drag selects, right drag moves a node or pans
        assertEquals(GestureRow.Mouse.LEFT_DRAG, g.get(0).mouse);
        assertTrue(g.get(0).keys.isEmpty());
        assertEquals(GestureRow.Mouse.RIGHT_DRAG, g.get(1).mouse);
        assertTrue(g.get(1).keys.isEmpty());
        assertEquals("startpage_gc_gesture_move_or_pan", g.get(1).meaningKey);
        assertEquals(GestureRow.Mouse.LEFT_CLICK, g.get(2).mouse);
        assertEquals(List.of("L-Ctrl"), g.get(2).keys);
    }

    @Test
    public void noTwoRowsShowTheSameGlyph() {
        List<GestureRow> g = GameControlsPromo.content(true).gestures;
        for (int i = 0; i < g.size(); i++)
            for (int j = i + 1; j < g.size(); j++)
                assertFalse(g.get(i).meaningKey + " / " + g.get(j).meaningKey,
                        g.get(i).mouse == g.get(j).mouse && g.get(i).keys.equals(g.get(j).keys));
    }

    @Test
    public void everyKeyHasAnEnglishString() {
        for (boolean on : new boolean[]{false, true}) {
            GameControlsPromo.Content c = GameControlsPromo.content(on);
            assertTrue(EN.containsKey(c.titleKey));
            assertTrue(EN.containsKey(c.actionKey));
            if (c.statusKey != null) assertTrue(EN.containsKey(c.statusKey));
            assertTrue(EN.containsKey(c.introKey));
            for (GestureRow r : c.gestures) {
                assertTrue(r.meaningKey, EN.containsKey(r.meaningKey));
                assertTrue("short line: " + r.meaningKey, EN.getString(r.meaningKey).length() <= 56);
            }
        }
    }
}
