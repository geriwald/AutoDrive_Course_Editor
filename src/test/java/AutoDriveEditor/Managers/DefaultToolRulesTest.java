package AutoDriveEditor.Managers;

import org.junit.Test;

import static org.junit.Assert.*;

/** One control model (spec 6.1): no "no tool" state, right click and Esc cancel first, then return to Select. */
public class DefaultToolRulesTest {

    @Test
    public void theEditorIsNeverLeftWithoutATool() {
        assertTrue(DefaultToolRules.selectWhenNoTool(true));
        assertFalse("a tool is already active", DefaultToolRules.selectWhenNoTool(false));
    }

    @Test
    public void aRightClickWithNothingToCancelReturnsToSelect() {
        assertTrue(DefaultToolRules.rightClickReturnsToSelect(false, false));
    }

    @Test
    public void aRightClickThatCancelsSomethingStaysInTheTool() {
        assertFalse(DefaultToolRules.rightClickReturnsToSelect(false, true));
    }

    @Test
    public void inSelectARightClickKeepsClearingTheSelection() {
        assertFalse(DefaultToolRules.rightClickReturnsToSelect(true, false));
    }

    // what a right click can cancel, per tool family

    @Test
    public void aLinkUnderWayOrPendingAndACurveAreCancelledFirst() {
        assertTrue(DefaultToolRules.somethingToCancel(true, false, false, false, false));
        assertTrue(DefaultToolRules.somethingToCancel(false, true, false, false, false));
    }

    @Test
    public void anAreaSelectionBeingDrawnIsCancelledFirst() {
        assertTrue(DefaultToolRules.somethingToCancel(false, false, true, false, false));
    }

    @Test
    public void aToolWhoseRightClickClearsItsSelectionClearsItFirst() {
        // align, distribute, delete, rotate...: the selection is the tool's input
        assertTrue(DefaultToolRules.somethingToCancel(false, false, false, true, true));
        assertFalse("nothing selected", DefaultToolRules.somethingToCancel(false, false, false, true, false));
    }

    @Test
    public void aSelectionTheToolKeepsOnRightClickIsNothingToCancel() {
        // Cut, Flip and the display filters ignore the right click for their selection
        assertFalse(DefaultToolRules.somethingToCancel(false, false, false, false, true));
    }
}
