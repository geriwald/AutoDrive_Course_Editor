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
        assertNotNull(find(rows, LEFT_CLICK));
        assertNotNull(find(rows, LEFT_CLICK, "L-Ctrl", "L-Alt"));
        assertNotNull(find(rows, LEFT_CLICK, "R-Shift"));
        assertNotNull(find(rows, LEFT_CLICK, "L-Alt"));
        assertNotNull(find(rows, LEFT_CLICK, "L-Shift", "L-Ctrl", "L-Alt"));
        assertNotNull(find(rows, RIGHT_DRAG, "L-Shift"));
        assertNotNull(find(rows, RIGHT_DRAG));
        assertNotNull(find(rows, LEFT_CLICK, "L-Shift"));
        assertNull("the left drag pans, it no longer moves a node", find(rows, LEFT_DRAG));
        assertNotNull("left Shift + left drag selects", find(rows, LEFT_DRAG, "L-Shift"));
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
        assertNotNull(find(ToolGuides.gameRows("MoveNodeButton"), RIGHT_DRAG));
        assertNull(find(ToolGuides.gameRows("MoveNodeButton"), LEFT_DRAG));
        assertNotNull(find(ToolGuides.gameRows("MultiSelectButton"), LEFT_CLICK, "L-Shift"));
        assertNotNull(find(ToolGuides.gameRows("MultiSelectButton"), LEFT_DRAG, "L-Shift"));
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
}
