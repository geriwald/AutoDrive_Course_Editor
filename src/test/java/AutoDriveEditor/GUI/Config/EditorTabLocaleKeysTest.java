package AutoDriveEditor.GUI.Config;

import org.junit.Test;

import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.assertTrue;

/** The Display block of Settings › Editor has its English strings. */
public class EditorTabLocaleKeysTest {

    @Test
    public void nodeSizeHintKeyExists() {
        ResourceBundle en = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
        assertTrue(en.containsKey("panel_config_tab_editor_node_size_hint"));
    }
}
