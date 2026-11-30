package AutoDriveEditor.GUI.Help;

import org.junit.Test;

import java.util.List;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;
import static org.junit.Assert.*;

public class MouseControlsTest {

    private static String meaningOf(List<GestureRow> rows, GestureRow.Mouse mouse) {
        for (GestureRow r : rows) if (r.mouse == mouse && r.keys.isEmpty()) return r.meaningKey;
        return null;
    }

    @Test
    public void rightDragPansAndLeftDragSelectsByDefault() {
        List<GestureRow> rows = MouseControls.rows(false);
        assertEquals("help_mouse_pan", meaningOf(rows, RIGHT_DRAG));
        assertEquals("help_mouse_left_drag_select", meaningOf(rows, LEFT_DRAG));
        assertNull(meaningOf(rows, MIDDLE_DRAG));
    }

    @Test
    public void middleDragPansWithMiddleMouseMoveAndRightDragSelectsAgain() {
        List<GestureRow> rows = MouseControls.rows(true);
        assertEquals("help_mouse_pan", meaningOf(rows, MIDDLE_DRAG));
        assertEquals("help_mouse_right_drag_select", meaningOf(rows, RIGHT_DRAG));
        assertEquals("help_mouse_left_drag_select", meaningOf(rows, LEFT_DRAG));
    }

    @Test
    public void rightClickCancelsAndWheelZooms() {
        List<GestureRow> rows = MouseControls.rows(false);
        assertEquals("help_mouse_right_click", meaningOf(rows, RIGHT_CLICK));
        assertEquals("help_mouse_wheel_zoom", meaningOf(rows, WHEEL));
    }

    @Test
    public void leftClickOnADestinationPinOrLabelEditsIt() {
        for (boolean middle : new boolean[]{false, true}) {
            boolean found = false;
            for (GestureRow r : MouseControls.rows(middle)) {
                if (r.mouse == LEFT_CLICK && r.meaningKey.equals("help_mouse_left_click_marker")) found = true;
            }
            assertTrue(found);
        }
    }

    @Test
    public void gameControlsPanWithTheLeftButtonAndMoveWithTheRightOne() {
        List<GestureRow> rows = MouseControls.rows(false, true);
        assertEquals("help_mouse_left_drag_pan_game", meaningOf(rows, LEFT_DRAG));
        assertEquals("help_mouse_right_drag_move_game", meaningOf(rows, RIGHT_DRAG));
        assertNull(meaningOf(rows, MIDDLE_DRAG));
    }

    @Test
    public void gameControlsWithMiddleMouseMoveKeepTheLeftDragSelection() {
        List<GestureRow> rows = MouseControls.rows(true, true);
        assertEquals("help_mouse_pan", meaningOf(rows, MIDDLE_DRAG));
        assertEquals("help_mouse_left_drag_select", meaningOf(rows, LEFT_DRAG));
        assertEquals("help_mouse_right_drag_move_game_middle", meaningOf(rows, RIGHT_DRAG));
    }

    @Test
    public void withoutGameControlsTheRowsDoNotChange() {
        assertEquals(MouseControls.rows(false).size(), MouseControls.rows(false, false).size());
        assertEquals("help_mouse_pan", meaningOf(MouseControls.rows(false, false), RIGHT_DRAG));
    }
}
