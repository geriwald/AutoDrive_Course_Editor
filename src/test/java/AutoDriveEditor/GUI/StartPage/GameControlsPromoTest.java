package AutoDriveEditor.GUI.StartPage;

import org.junit.Test;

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
            assertTrue("two or three short lines", c.lineKeys.size() >= 2 && c.lineKeys.size() <= 3);
        }
    }

    @Test
    public void everyKeyHasAnEnglishString() {
        for (boolean on : new boolean[]{false, true}) {
            GameControlsPromo.Content c = GameControlsPromo.content(on);
            assertTrue(EN.containsKey(c.titleKey));
            assertTrue(EN.containsKey(c.actionKey));
            if (c.statusKey != null) assertTrue(EN.containsKey(c.statusKey));
            for (String k : c.lineKeys) {
                assertTrue(k, EN.containsKey(k));
                assertTrue("short line: " + k, EN.getString(k).length() <= 64);
            }
        }
        assertTrue(EN.containsKey("startpage_gc_learn_more"));
    }
}
