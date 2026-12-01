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
            Set<String> meanings = new HashSet<>();
            for (GestureRow r : controls.rows()) {
                assertTrue(id + " text of " + r.meaningKey, EN.containsKey(r.meaningKey));
                assertTrue(id + " has " + r.meaningKey + " twice", meanings.add(r.meaningKey));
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
        for (GestureRow shared : ToolControls.selectionRows()) assertTrue(shared.meaningKey, keys(c.rows()).contains(shared.meaningKey));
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
        assertNull("no spacing gesture any more", row(pending, WHEEL, "Ctrl"));
        assertNull("a right click keeps pending links", row(pending, RIGHT_CLICK));
        assertEquals(LinkButton.STATE_IDLE, LinkButton.controlState(false, false));
        assertEquals(LinkButton.STATE_DRAWING, LinkButton.controlState(true, false));
        assertEquals(LinkButton.STATE_DRAWING_PENDING, LinkButton.controlState(true, true));
        assertEquals(LinkButton.STATE_PENDING, LinkButton.controlState(false, true));
    }

    /** The tools that build a selection with Select's gestures before they act on it. */
    static final String[] SELECTION_TOOLS = {"RotateButton", "HorizontalAlignButton", "VerticalAlignButton", "DepthAlignButton",
            "LineAlignButton", "DistributeEvenlyButton"};

    @Test
    public void selectionToolsShareSelectsSelectionRows() {
        List<GestureRow> shared = ToolControls.selectionRows();
        assertEquals(3, shared.size());
        for (String id : SELECTION_TOOLS) {
            ToolControls c = SharedToolbar.byId(id).controls();
            for (GestureRow r : shared) {
                GestureRow mine = c.row(r.meaningKey);
                assertNotNull(id + " lacks " + r.meaningKey, mine);
                assertEquals(id, r.mouse, mine.mouse);
                assertEquals(id, r.keys, mine.keys);
            }
            assertEquals(id, new HashSet<>(Arrays.asList(MultiSelectButton.STATE_EMPTY, MultiSelectButton.STATE_SELECTED)), c.states());
            assertTrue(id + " selects an area with nothing selected", keys(c.availableIn(MultiSelectButton.STATE_EMPTY)).contains("help_mouse_left_drag_select"));
        }
        ToolControls rotate = SharedToolbar.byId("RotateButton").controls();
        assertTrue(keys(rotate.availableIn(MultiSelectButton.STATE_SELECTED)).contains("controls_rotate_handle"));
        assertFalse(keys(rotate.availableIn(MultiSelectButton.STATE_EMPTY)).contains("controls_rotate_handle"));
    }

    @Test
    public void theNodeToolSwitchesTypeWithN() {
        ToolControls c = SharedToolbar.byId("NodeButton").controls();
        List<GestureRow> now = c.available();
        assertNotNull(row(now, LEFT_CLICK));
        assertNotNull(row(now, LEFT_CLICK, "Alt"));
        assertNotNull(row(now, null, "N"));
        GestureRow remove = row(now, LEFT_CLICK, "Ctrl");
        assertNotNull("Ctrl + click removes a node from its path", remove);
        assertEquals("On a node: remove it from its path, linking its two neighbours", EN.getString(remove.meaningKey));
        assertTrue(keys(now).size() >= 5);
    }
}
