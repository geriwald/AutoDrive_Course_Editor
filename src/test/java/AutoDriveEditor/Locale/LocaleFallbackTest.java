package AutoDriveEditor.Locale;

import org.junit.Test;

import java.util.ListResourceBundle;
import java.util.ResourceBundle;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class LocaleFallbackTest {

    private static ResourceBundle bundle(Object[][] contents) {
        return new ListResourceBundle() {
            @Override protected Object[][] getContents() { return contents; }
        };
    }

    private final ResourceBundle german = bundle(new Object[][]{{"toolbar_label_MoveNodeButton", "Bewegen"}});
    private final ResourceBundle english = bundle(new Object[][]{
            {"toolbar_label_MoveNodeButton", "Move"}, {"toolbar_label_RotateButton", "Rotate"}});

    @Test
    public void currentLanguageWins() {
        assertEquals("Bewegen", LocaleManager.lookup(german, english, "toolbar_label_MoveNodeButton"));
    }

    @Test
    public void missingKeyFallsBackToEnglish() {
        assertEquals("Rotate", LocaleManager.lookup(german, english, "toolbar_label_RotateButton"));
    }

    @Test
    public void keyMissingEverywhereGivesNull() {
        assertNull(LocaleManager.lookup(german, english, "toolbar_label_Nothing"));
    }
}
