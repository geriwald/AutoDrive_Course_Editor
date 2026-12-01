package AutoDriveEditor.GUI.Buttons;

import org.junit.Test;

import static org.junit.Assert.*;

/** Create End Node is gone from Settings: a click off the nodes always ends the line with a new node. */
public class LineEndRuleTest {

    @Test
    public void aPlainClickOffTheNodesEndsTheLineWithANewNode() {
        assertTrue(LinerLineBaseButton.endsWithNewNode(false));
    }

    @Test
    public void onANodeTheLineEndsOnThatNode() {
        assertFalse(LinerLineBaseButton.endsWithNewNode(true));
    }
}
