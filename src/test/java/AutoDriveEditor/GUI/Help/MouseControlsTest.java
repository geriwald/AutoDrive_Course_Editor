package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Listeners.MouseGestures;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;
import static org.junit.Assert.*;

/** The mouse summary of the single control model (spec 6.2): one variant per "Pan with the middle button" value. */
public class MouseControlsTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    private static String meaningOf(List<GestureRow> rows, GestureRow.Mouse mouse, String... keys) {
        for (GestureRow r : rows) if (r.mouse == mouse && r.keys.equals(Arrays.asList(keys))) return r.meaningKey;
        return null;
    }

    @Test
    public void theRightDragMovesANodeAndPansElsewhereByDefault() {
        List<GestureRow> rows = MouseControls.rows(false);
        assertEquals("help_mouse_left_click", meaningOf(rows, LEFT_CLICK));
        assertEquals("help_mouse_left_drag_select", meaningOf(rows, LEFT_DRAG));
        assertEquals("help_mouse_right_drag_node", meaningOf(rows, RIGHT_DRAG));
        assertNull("the middle button does nothing", meaningOf(rows, MIDDLE_DRAG));
    }

    @Test
    public void withTheMiddleButtonPanningTheRightDragSelectsOffTheNodes() {
        List<GestureRow> rows = MouseControls.rows(true);
        assertEquals("help_mouse_pan", meaningOf(rows, MIDDLE_DRAG));
        assertEquals("help_mouse_right_drag_node_middle", meaningOf(rows, RIGHT_DRAG));
    }

    @Test
    public void rightClickCancelsThenReturnsToSelectAndTheWheelZooms() {
        for (boolean middle : new boolean[]{false, true}) {
            List<GestureRow> rows = MouseControls.rows(middle);
            assertEquals("help_mouse_right_click", meaningOf(rows, RIGHT_CLICK));
            assertTrue(EN.getString("help_mouse_right_click").contains("Select tool"));
            assertEquals("help_mouse_wheel_zoom", meaningOf(rows, WHEEL));
            assertNull("Ctrl + wheel no longer sets the node spacing", meaningOf(rows, WHEEL, "Ctrl"));
        }
    }

    @Test
    public void thePanRowUsesTheButtonOfTheGestureRules() {
        assertEquals(MouseGestures.MouseButton.MIDDLE, MouseGestures.panButton(true));
        assertEquals(MouseGestures.MouseButton.RIGHT, MouseGestures.panButton(false));
    }

    @Test
    public void currentRowsFollowTheSettings() {
        boolean middle = EditorXML.bMiddleMouseMove;
        try {
            for (boolean m : new boolean[]{false, true}) {
                EditorXML.bMiddleMouseMove = m;
                assertEquals(MouseControls.rows(m).toString(), MouseControls.currentRows().toString());
            }
        } finally {
            EditorXML.bMiddleMouseMove = middle;
        }
    }
}
