package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Test;

import java.util.*;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;
import static org.junit.Assert.*;

public class GameControlRowsTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));

    private static GestureRow find(List<GestureRow> rows, GestureRow.Mouse mouse, String... keys) {
        for (GestureRow r : rows) if (r.mouse == mouse && r.keys.equals(Arrays.asList(keys))) return r;
        return null;
    }

    @Test
    public void followsTheGameControlsSetting() {
        boolean saved = EditorXML.bGameControls;
        try {
            assertTrue(GameControlRows.isSupported());
            EditorXML.bGameControls = false;
            assertFalse(GameControlRows.isOn());
            EditorXML.bGameControls = true;
            assertTrue(GameControlRows.isOn());
        } finally {
            EditorXML.bGameControls = saved;
        }
    }

    @Test
    public void emptyWhenGameControlsAreOff() {
        assertTrue(GameControlRows.rows(false).isEmpty());
    }

    @Test
    public void listsTheGestureTableWhenOn() {
        List<GestureRow> rows = GameControlRows.rows(true);
        assertEquals("a plain click is the selection click", "help_game_select_click", find(rows, LEFT_CLICK).meaningKey);
        assertNotNull(find(rows, LEFT_CLICK, "L-Ctrl"));
        assertNotNull(find(rows, LEFT_CLICK, "L-Ctrl", "L-Alt"));
        assertNotNull(find(rows, LEFT_CLICK, "R-Shift"));
        assertNotNull(find(rows, LEFT_CLICK, "L-Alt"));
        assertNull("the junction section gestures are dropped", find(rows, LEFT_CLICK, "L-Shift", "L-Ctrl", "L-Alt"));
        assertNotNull(find(rows, RIGHT_DRAG, "L-Shift"));
        assertNotNull(find(rows, RIGHT_DRAG));
        assertNotNull(find(rows, LEFT_CLICK, "L-Shift"));
        assertEquals("help_game_select_drag", find(rows, LEFT_DRAG).meaningKey);
        for (GestureRow r : rows) assertFalse(r.meaningKey, EN.getString(r.meaningKey).toLowerCase().contains("no tool"));
        assertNotNull(find(rows, RIGHT_CLICK, "L-Ctrl"));
        assertNotNull(find(rows, RIGHT_CLICK, "L-Alt"));
        for (GestureRow r : rows) assertTrue(r.meaningKey, EN.containsKey(r.meaningKey));
    }

    @Test
    public void everyGestureIsListedOnce() {
        List<GestureRow> rows = GameControlRows.rows(true);
        for (int i = 0; i < rows.size(); i++) {
            for (int j = i + 1; j < rows.size(); j++) {
                GestureRow a = rows.get(i), b = rows.get(j);
                assertFalse("duplicate " + a, a.mouse == b.mouse && a.keys.equals(b.keys));
            }
        }
    }

    @Test
    public void connectionAndNodeToolsHaveTheirGameGestures() {
        assertNotNull(find(ToolGuides.gameRows("DualConnectionButton"), LEFT_CLICK, "L-Ctrl", "L-Alt"));
        assertNotNull(find(ToolGuides.gameRows("ReverseConnectionButton"), LEFT_CLICK, "R-Shift"));
        assertNotNull(find(ToolGuides.gameRows("AddPrimaryNodeButton"), LEFT_CLICK, "L-Ctrl"));
        assertNotNull(find(ToolGuides.gameRows("DeleteNodeButton"), LEFT_CLICK, "L-Alt"));
        assertNull(find(ToolGuides.gameRows("DeleteNodeButton"), LEFT_CLICK, "L-Shift", "L-Ctrl", "L-Alt"));
        assertTrue(ToolGuides.gameRows("FlipDirectionButton").isEmpty());
        assertNotNull(find(ToolGuides.gameRows("MoveNodeButton"), RIGHT_DRAG));
        assertNull(find(ToolGuides.gameRows("MoveNodeButton"), LEFT_DRAG));
        assertEquals("the Select guide keeps to selecting, moving and starting a chain", GameControlRows.selectRows().toString(), ToolGuides.gameRows("MultiSelectButton").toString());
        assertTrue("no plain click connects any more", ToolGuides.gameRows("NormalConnectionButton").isEmpty());
        assertTrue("left Shift no longer swaps the priority", ToolGuides.gameRows("SwapNodePriorityButton").isEmpty());
        assertNotNull(find(ToolGuides.gameRows("DeleteMarkerButton"), RIGHT_CLICK, "L-Alt"));
        assertTrue(ToolGuides.gameRows("BezierCurveButton").isEmpty());
        for (ToolGuides.Guide g : ToolGuides.all()) {
            for (GestureRow r : ToolGuides.gameRows(g.buttonId)) assertTrue(r.meaningKey, EN.containsKey(r.meaningKey));
        }
    }

    @Test
    public void theIntegrationToolsHaveAGuide() {
        for (String id : new String[]{"MultiSelectButton", "LineAlignButton", "DistributeEvenlyButton"}) {
            assertNotNull(id, ToolGuides.forButton(id));
        }
    }

    @Test
    public void theSelectGuideOnlySelectsMovesAndStartsAChain() {
        List<GestureRow> rows = GameControlRows.selectRows();
        assertNotNull(find(rows, LEFT_CLICK));
        assertNotNull(find(rows, LEFT_DRAG));
        assertNotNull(find(rows, RIGHT_DRAG));
        assertNotNull(find(rows, RIGHT_DRAG, "L-Shift"));
        assertNotNull("one line: how to start a chain", find(rows, LEFT_CLICK, "L-Ctrl"));
        for (GestureRow r : rows) {
            // destinations (a right click with a modifier) live elsewhere; a plain right click clears the selection
            assertFalse("destinations live elsewhere: " + r, r.mouse == RIGHT_CLICK && !r.keys.isEmpty());
            assertTrue("no chain modifier in the Select guide: " + r, r.keys.size() <= 1);
        }
    }

    @Test
    public void theChainGuideListsCreationConnectionsModifiersAndHowToEnd() {
        List<GestureRow> rows = GameControlRows.chainRows();
        assertNotNull(find(rows, LEFT_CLICK, "L-Ctrl"));
        assertNotNull(find(rows, LEFT_CLICK, "L-Ctrl", "L-Shift"));
        assertNotNull(find(rows, LEFT_CLICK, "L-Ctrl", "L-Alt"));
        assertNull("left Ctrl + right Shift cannot be pressed", find(rows, LEFT_CLICK, "L-Ctrl", "R-Shift"));
        assertNotNull(find(rows, LEFT_CLICK, "R-Shift"));
        assertNull("the left Shift click is a plain selection click", find(rows, LEFT_CLICK, "L-Shift"));
        GestureRow end = find(rows, LEFT_CLICK);
        assertNotNull("how to end it", end);
        assertEquals("one row with both glyphs", RIGHT_CLICK, end.alsoMouse);
        assertNull("no separate right-click row", find(rows, RIGHT_CLICK));
        for (GestureRow r : rows) assertTrue(r.meaningKey, EN.containsKey(r.meaningKey));
    }

    @Test
    public void destinationsSayTheNodesDestinationMapMarker() {
        for (String k : new String[]{"help_game_destination_edit", "help_game_destination_delete"}) {
            assertTrue(k, EN.getString(k).contains("the node's destination (map marker)"));
        }
        assertEquals("help_game_destination_delete", find(ToolGuides.gameRows("DeleteMarkerButton"), RIGHT_CLICK, "L-Alt").meaningKey);
    }

    @Test
    public void everyModifierVariantHasItsOwnRow() {
        AutoDriveEditor.Locale.LocaleManager.setLocale();
        List<GestureRow> rows = new ArrayList<>(GameControlRows.selectRows());
        rows.addAll(GameControlRows.chainRows());
        for (GestureRow r : rows) {
            String text = AutoDriveEditor.Locale.LocaleManager.getLocaleString(r.meaningKey);
            assertFalse(r.meaningKey + ": " + text, text.matches("(?is).*\\b(left |right )?(shift|ctrl|alt)\\b.*|.*right click.*"));
        }
        assertEquals("help_game_alt_drag_node", find(GameControlRows.selectRows(), RIGHT_DRAG, GameControlRows.L_ALT).meaningKey);
        assertNotNull(find(GameControlRows.selectRows(), LEFT_CLICK, GameControlRows.L_SHIFT));
        assertEquals("help_chain_end", find(GameControlRows.chainRows(), LEFT_CLICK).meaningKey);
    }
}
