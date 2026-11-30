package AutoDriveEditor.Locale;

import org.junit.Test;

import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.assertEquals;

public class AxisLabelTest {

    private final ResourceBundle english = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    @Test
    public void nodePositionLabelsNameTheGameAxes() {
        assertEquals("X \u00B7 East-West", english.getString("dialog_node_position_x"));
        assertEquals("Y \u00B7 Height", english.getString("dialog_node_position_y"));
        assertEquals("Z \u00B7 North-South", english.getString("dialog_node_position_z"));
    }
}
