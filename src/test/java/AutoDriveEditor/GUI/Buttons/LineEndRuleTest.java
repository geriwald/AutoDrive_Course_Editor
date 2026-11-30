package AutoDriveEditor.GUI.Buttons;

import org.junit.Test;

import static org.junit.Assert.*;

public class LineEndRuleTest {

    @Test
    public void ctrlClickOffTheNodesEndsTheLineWithANewNodeWhateverTheSetting() {
        assertTrue(LinerLineBaseButton.endsWithNewNode(false, true, false));
        assertTrue(LinerLineBaseButton.endsWithNewNode(false, true, true));
    }

    @Test
    public void aPlainClickOffTheNodesFollowsTheSetting() {
        assertTrue(LinerLineBaseButton.endsWithNewNode(false, false, true));
        assertFalse(LinerLineBaseButton.endsWithNewNode(false, false, false));
    }

    @Test
    public void onANodeTheLineEndsOnThatNode() {
        assertFalse(LinerLineBaseButton.endsWithNewNode(true, true, true));
        assertFalse(LinerLineBaseButton.endsWithNewNode(true, false, true));
    }
}
