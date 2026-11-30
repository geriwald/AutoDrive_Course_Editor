package AutoDriveEditor.Managers;

import org.junit.Test;

import static org.junit.Assert.*;

public class DefaultToolRulesTest {

    @Test
    public void gameControlsNeverLeaveTheEditorWithoutATool() {
        assertTrue(DefaultToolRules.selectWhenNoTool(true, true));
        assertFalse("a tool is already active", DefaultToolRules.selectWhenNoTool(true, false));
        assertFalse("without game controls the no-tool state stays", DefaultToolRules.selectWhenNoTool(false, true));
    }

    @Test
    public void aPlainRightClickWithNothingToCancelReturnsToSelect() {
        assertTrue(DefaultToolRules.rightClickReturnsToSelect(true, false, false, false));
    }

    @Test
    public void aRightClickThatCancelsSomethingStaysInTheTool() {
        assertFalse(DefaultToolRules.rightClickReturnsToSelect(true, false, true, false));
    }

    @Test
    public void inSelectARightClickKeepsClearingTheSelection() {
        assertFalse(DefaultToolRules.rightClickReturnsToSelect(true, true, false, false));
    }

    @Test
    public void modifiedRightClicksAndTheClassicModeKeepTheirMeaning() {
        assertFalse(DefaultToolRules.rightClickReturnsToSelect(true, false, false, true));
        assertFalse(DefaultToolRules.rightClickReturnsToSelect(false, false, false, false));
    }
}
