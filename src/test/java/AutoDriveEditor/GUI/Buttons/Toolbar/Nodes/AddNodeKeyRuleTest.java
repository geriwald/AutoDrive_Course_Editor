package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

import org.junit.Test;

import static AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.AddNodeKeyRule.Outcome.*;
import static org.junit.Assert.assertEquals;

public class AddNodeKeyRuleTest {

    @Test
    public void firstPressTurnsTheToolOn() {
        assertEquals(TOOL_ON, AddNodeKeyRule.decide(false));
    }

    @Test
    public void furtherPressesSwitchTheMode() {
        assertEquals(SWITCH_MODE, AddNodeKeyRule.decide(true));
    }
}
