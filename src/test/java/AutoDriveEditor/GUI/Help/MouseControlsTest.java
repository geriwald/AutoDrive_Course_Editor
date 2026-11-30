package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Listeners.MouseGestures;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Test;

import java.util.Locale;
import java.util.ResourceBundle;
import java.util.List;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;
import static org.junit.Assert.*;

public class MouseControlsTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    private static String meaningOf(List<GestureRow> rows, GestureRow.Mouse mouse) {
        for (GestureRow r : rows) if (r.mouse == mouse && r.keys.isEmpty()) return r.meaningKey;
        return null;
    }

    @Test
    public void rightDragPansAndLeftDragSelectsByDefault() {
        List<GestureRow> rows = MouseControls.rows(false, false);
        assertEquals("help_mouse_pan", meaningOf(rows, RIGHT_DRAG));
        assertEquals("help_mouse_left_drag_select", meaningOf(rows, LEFT_DRAG));
        assertNull(meaningOf(rows, MIDDLE_DRAG));
    }

    @Test
    public void middleDragPansWithMiddleMouseMoveAndRightDragSelectsAgain() {
        List<GestureRow> rows = MouseControls.rows(true, false);
        assertEquals("help_mouse_pan", meaningOf(rows, MIDDLE_DRAG));
        assertEquals("help_mouse_right_drag_select", meaningOf(rows, RIGHT_DRAG));
        assertEquals("help_mouse_left_drag_select", meaningOf(rows, LEFT_DRAG));
    }

    @Test
    public void rightClickCancelsAndWheelZooms() {
        List<GestureRow> rows = MouseControls.rows(false, false);
        assertEquals("help_mouse_right_click", meaningOf(rows, RIGHT_CLICK));
        assertEquals("help_mouse_wheel_zoom", meaningOf(rows, WHEEL));
    }

    @Test
    public void leftClickOnADestinationPinOrLabelEditsIt() {
        for (boolean middle : new boolean[]{false, true}) {
            boolean found = false;
            for (GestureRow r : MouseControls.rows(middle, false)) {
                if (r.mouse == LEFT_CLICK && r.meaningKey.equals("help_mouse_left_click_marker")) found = true;
            }
            assertTrue(found);
        }
    }

    @Test
    public void gameControlsSelectWithTheLeftDragAndMoveOrPanWithTheRightOne() {
        List<GestureRow> rows = MouseControls.rows(false, true);
        assertEquals("help_mouse_left_drag_select", meaningOf(rows, LEFT_DRAG));
        assertEquals("help_mouse_right_drag_move_game", meaningOf(rows, RIGHT_DRAG));
        assertEquals("help_mouse_right_click_game", meaningOf(rows, RIGHT_CLICK));
        assertNull(meaningOf(rows, MIDDLE_DRAG));
    }

    @Test
    public void gameControlsWithMiddleMouseMovePanWithTheMiddleButton() {
        List<GestureRow> rows = MouseControls.rows(true, true);
        assertEquals("help_mouse_pan", meaningOf(rows, MIDDLE_DRAG));
        assertEquals("help_mouse_left_drag_select", meaningOf(rows, LEFT_DRAG));
        assertEquals("help_mouse_right_drag_move_game_middle", meaningOf(rows, RIGHT_DRAG));
    }

    private static GestureRow.Mouse dragOf(MouseGestures.MouseButton b) {
        return b == MouseGestures.MouseButton.MIDDLE ? MIDDLE_DRAG : RIGHT_DRAG;
    }

    @Test
    public void thePanRowUsesTheButtonOfTheGestureRules() {
        for (boolean middle : new boolean[]{false, true}) {
            for (boolean game : new boolean[]{false, true}) {
                String meaning = meaningOf(MouseControls.rows(middle, game), dragOf(MouseGestures.panButton(middle)));
                assertTrue(middle + "/" + game + ": " + meaning, meaning != null && EN.getString(meaning).toLowerCase().contains("pan"));
            }
        }
    }

    @Test
    public void noRowTalksAboutTheNoToolState() {
        for (boolean middle : new boolean[]{false, true}) {
            for (GestureRow r : MouseControls.rows(middle, true)) {
                assertFalse(r.meaningKey, EN.getString(r.meaningKey).toLowerCase().contains("no tool"));
            }
        }
    }

    @Test
    public void currentRowsFollowTheSettings() {
        boolean middle = EditorXML.bMiddleMouseMove, game = EditorXML.bGameControls;
        try {
            for (boolean m : new boolean[]{false, true}) {
                for (boolean g : new boolean[]{false, true}) {
                    EditorXML.bMiddleMouseMove = m;
                    EditorXML.bGameControls = g;
                    assertEquals(MouseControls.rows(m, g).toString(), MouseControls.currentRows().toString());
                }
            }
        } finally {
            EditorXML.bMiddleMouseMove = middle;
            EditorXML.bGameControls = game;
        }
    }
}
