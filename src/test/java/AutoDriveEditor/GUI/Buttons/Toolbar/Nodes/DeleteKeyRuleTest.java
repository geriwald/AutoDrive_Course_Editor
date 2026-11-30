package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import org.junit.Test;

import static AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeleteKeyRule.Outcome.*;
import static org.junit.Assert.assertEquals;

public class DeleteKeyRuleTest {

    @Test
    public void aSelectionIsDeleted() {
        assertEquals(DELETE_SELECTION, DeleteKeyRule.decide(true, false));
    }

    @Test
    public void aSelectionIsDeletedEvenWithTheToolOn() {
        assertEquals(DELETE_SELECTION, DeleteKeyRule.decide(true, true));
    }

    @Test
    public void noSelectionTurnsTheToolOn() {
        assertEquals(TOOL_ON, DeleteKeyRule.decide(false, false));
    }

    @Test
    public void noSelectionTurnsTheActiveToolOff() {
        assertEquals(TOOL_OFF, DeleteKeyRule.decide(false, true));
    }
}
