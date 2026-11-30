package AutoDriveEditor.Locale;

import org.junit.Test;

import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.assertEquals;

/** The texts name the target of a gesture (a node, a connection, elsewhere), never "empty ground" or "empty space". */
public class NoEmptyGroundWordingTest {

    @Test
    public void noTextSaysEmptyGroundOrEmptySpace() {
        ResourceBundle en = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
        StringBuilder found = new StringBuilder();
        for (String key : en.keySet()) {
            String text = en.getString(key).toLowerCase();
            if (text.contains("empty ground") || text.contains("empty space")) found.append(key).append(' ');
        }
        assertEquals("", found.toString());
    }
}
