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
}
