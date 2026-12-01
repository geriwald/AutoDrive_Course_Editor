package AutoDriveEditor.Locale;

import org.junit.Test;

import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.*;

/**
 * What the Link tool draws from a start node to an end node is a path; a link is one connection
 * between two neighbouring nodes, with its type.
 */
public class PathWordingTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    @Test
    public void pendingWorkIsCountedInPaths() {
        assertEquals("1 pending path", EN.getString("toolpanel_pending_one"));
        assertEquals("{n} pending paths", EN.getString("toolpanel_pending_many"));
        assertEquals("{n} paths pending: Apply (Enter) or Cancel (Esc)", EN.getString("toolbar_link_pending_hint"));
        assertEquals("Apply paths", EN.getString("panel_config_tab_keybinds_shortcut_apply_curve"));
        assertEquals("Apply the pending paths", EN.getString("controls_link_enter"));
    }

    @Test
    public void droppingThePathInProgressSaysWhatRemains() {
        assertEquals("Path in progress cancelled", EN.getString("toolbar_link_dropped_infotext"));
        assertEquals("Path in progress cancelled; pending paths kept", EN.getString("toolbar_link_dropped_kept_infotext"));
    }

    @Test
    public void noTextCallsWhatIsDrawnALink() {
        for (String key : EN.keySet()) {
            String v = EN.getString(key).toLowerCase();
            assertFalse(key + ": " + v, v.contains("pending link") || v.contains("links pending") || v.contains("link being drawn")
                    || v.contains("start another link") || v.contains("start a link"));
        }
    }
}
