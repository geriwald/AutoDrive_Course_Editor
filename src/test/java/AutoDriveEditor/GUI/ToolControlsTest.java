package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.ToolControls;
import org.junit.Test;

import java.util.*;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;
import static org.junit.Assert.*;

/**
 * Each tool provides its Controls: the rows of the Help panel's Controls table, and for each of its
 * states the rows that apply then. The Tool panel's gestures bar and the Help table share them.
 */
public class ToolControlsTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    private static List<String> keys(List<GestureRow> rows) {
        List<String> k = new ArrayList<>();
        for (GestureRow r : rows) k.add(r.meaningKey);
        return k;
    }

    private static GestureRow row(List<GestureRow> rows, GestureRow.Mouse mouse, String... keys) {
        for (GestureRow r : rows) if (r.mouse == mouse && r.keys.equals(Arrays.asList(keys))) return r;
        return null;
    }

    @Test
    public void everyToolHasControlsWithTextAndStatesThatReferToItsRows() {
        for (BaseButton b : SharedToolbar.get().getToolbarButtons()) {
            if (!(b.getButton() instanceof javax.swing.JToggleButton)) continue;
            ToolControls controls = b.controls();
            String id = b.getButtonID();
            assertFalse(id + " has rows", controls.rows().isEmpty());
            Set<String> glyphs = new HashSet<>();
            for (GestureRow r : controls.rows()) {
                assertTrue(id + " text of " + r.meaningKey, EN.containsKey(r.meaningKey));
                assertTrue(id + " shows " + r.mouse + r.keys + " twice", glyphs.add(r.mouse + " " + r.keys));
            }
            assertFalse(id + " has states", controls.states().isEmpty());
            for (String state : controls.states()) {
                assertFalse(id + " " + state + " is empty", controls.availableIn(state).isEmpty());
                assertTrue(id + " " + state, controls.rows().containsAll(controls.availableIn(state)));
            }
            assertTrue(id + " current state " + controls.currentState(), controls.states().contains(controls.currentState()));
        }
    }

    @Test
    public void unknownRowKeysAreRefused() {
        try {
            ToolControls.builder().row(new GestureRow(LEFT_CLICK, "help_mouse_left_click")).state("idle", "nope").build();
            fail("a state naming no row is refused");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }

    @Test
    public void theSelectToolOffersDeleteAndClearOnlyWithASelection() {
        ToolControls c = SharedToolbar.byId("MultiSelectButton").controls();
        List<GestureRow> empty = c.availableIn(MultiSelectButton.STATE_EMPTY), selected = c.availableIn(MultiSelectButton.STATE_SELECTED);
        assertNotNull(row(empty, LEFT_CLICK));
        assertNotNull(row(empty, LEFT_DRAG));
        assertNotNull("move a node", row(empty, RIGHT_DRAG));
        assertNull(row(empty, null, "Delete"));
        assertNull(row(empty, RIGHT_CLICK));
        assertNotNull(row(selected, null, "Delete"));
        assertNotNull(row(selected, RIGHT_CLICK));
        assertNotNull(row(selected, null, "Esc"));
        assertNotNull("the Help table keeps the zoom", row(c.rows(), WHEEL));
        assertNull("the gestures bar leaves the zoom out", row(selected, WHEEL));
    }

    @Test
    public void theLinkToolFollowsItsLadder() {
        ToolControls c = SharedToolbar.byId("LinkButton").controls();
        List<GestureRow> idle = c.availableIn(LinkButton.STATE_IDLE), drawing = c.availableIn(LinkButton.STATE_DRAWING),
                pending = c.availableIn(LinkButton.STATE_PENDING);
        assertNotNull(row(idle, LEFT_CLICK));
        assertNotNull(row(idle, LEFT_DRAG));
        assertNotNull(row(idle, null, "L"));
        assertNotNull(row(idle, null, "B"));
        assertNull("nothing to apply", row(idle, null, "Enter"));
        assertNull(row(idle, WHEEL, "Ctrl"));
        assertNotNull(row(drawing, RIGHT_CLICK));
        assertNotNull(row(drawing, null, "Esc"));
        assertNull("no area while a link is drawn", row(drawing, LEFT_DRAG));
        assertNotNull(row(pending, null, "Enter"));
        assertNotNull(row(pending, null, "Esc"));
        assertNotNull(row(pending, WHEEL, "Ctrl"));
        assertNull("a right click keeps pending links", row(pending, RIGHT_CLICK));
        assertEquals(LinkButton.STATE_IDLE, LinkButton.controlState(false, false));
        assertEquals(LinkButton.STATE_DRAWING, LinkButton.controlState(true, false));
        assertEquals(LinkButton.STATE_DRAWING, LinkButton.controlState(true, true));
        assertEquals(LinkButton.STATE_PENDING, LinkButton.controlState(false, true));
    }

    @Test
    public void theNodeToolSwitchesTypeWithN() {
        ToolControls c = SharedToolbar.byId("NodeButton").controls();
        List<GestureRow> now = c.available();
        assertNotNull(row(now, LEFT_CLICK));
        assertNotNull(row(now, LEFT_CLICK, "Alt"));
        assertNotNull(row(now, null, "N"));
        assertTrue(keys(now).size() >= 5);
    }
}
