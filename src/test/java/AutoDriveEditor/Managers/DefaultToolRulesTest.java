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

    // what a right click can cancel, per tool family

    @Test
    public void lineAndCurveToolsCancelTheirPreviewFirst() {
        assertTrue(DefaultToolRules.somethingToCancel(true, false, false, false, false, false));
        assertTrue(DefaultToolRules.somethingToCancel(false, true, false, false, false, false));
    }

    @Test
    public void aChainUnderWayIsCancelledFirst() {
        assertTrue(DefaultToolRules.somethingToCancel(false, false, true, false, false, false));
    }

    @Test
    public void anAreaSelectionBeingDrawnIsCancelledFirst() {
        assertTrue(DefaultToolRules.somethingToCancel(false, false, false, true, false, false));
    }

    @Test
    public void aToolWhoseRightClickClearsItsSelectionClearsItFirst() {
        // align, distribute, delete, rotate...: the selection is the tool's input
        assertTrue(DefaultToolRules.somethingToCancel(false, false, false, false, true, true));
        assertFalse("nothing selected", DefaultToolRules.somethingToCancel(false, false, false, false, true, false));
    }

    @Test
    public void aSelectionTheToolKeepsOnRightClickIsNothingToCancel() {
        // Cut, Flip, Cycle type and the display filters ignore the right click for their selection
        assertFalse(DefaultToolRules.somethingToCancel(false, false, false, false, false, true));
    }
}
