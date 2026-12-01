package AutoDriveEditor.Locale;

import org.junit.Test;

import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.assertFalse;

/** Tool buttons have no right-click modes any more (spec 2.2): no state line tells to right click a button. */
public class SelectInfoTextTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    @Test
    public void noTextTellsToRightClickAToolButton() {
        for (String key : EN.keySet()) {
            String v = EN.getString(key).toLowerCase();
            assertFalse(key + ": " + v, v.contains("right click this button") || v.contains("right click the tool button"));
        }
    }
}
