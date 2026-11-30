package AutoDriveEditor.Listeners;

import AutoDriveEditor.Listeners.MouseGestures.MouseButton;
import org.junit.Test;

import java.awt.event.MouseEvent;

import static AutoDriveEditor.Listeners.MouseGestures.*;
import static org.junit.Assert.*;

public class MouseGesturesTest {

    // --- pan button setting ---

    @Test
    public void rightButtonPansByDefault() {
        assertEquals(MouseButton.RIGHT, panButton(false));
    }

    @Test
    public void middleMouseMoveSettingPansWithTheMiddleButton() {
        assertEquals(MouseButton.MIDDLE, panButton(true));
    }

    @Test
    public void gameControlsWithoutAToolPanWithTheLeftButton() {
        assertEquals(MouseButton.LEFT, panButton(false, true));
    }

    @Test
    public void aSelectedToolKeepsTheRightButtonPan() {
        assertEquals(MouseButton.RIGHT, panButton(false, false));
    }

    @Test
    public void middleMouseMoveWinsOverTheGameControlsLeftPan() {
        assertEquals(MouseButton.MIDDLE, panButton(true, true));
        assertEquals(MouseButton.MIDDLE, panButton(true, false));
    }

    @Test
    public void theLeftPanPressWaitsToKnowIfItIsAClick() {
        assertTrue(holdsPressUntilClick(MouseButton.LEFT, MouseButton.LEFT));
        assertFalse(holdsPressUntilClick(MouseButton.RIGHT, MouseButton.LEFT));
    }

    @Test
    public void awtButtonsMapToMouseButtons() {
        assertEquals(MouseButton.LEFT, MouseButton.fromAwt(MouseEvent.BUTTON1));
        assertEquals(MouseButton.MIDDLE, MouseButton.fromAwt(MouseEvent.BUTTON2));
        assertEquals(MouseButton.RIGHT, MouseButton.fromAwt(MouseEvent.BUTTON3));
        assertNull(MouseButton.fromAwt(MouseEvent.NOBUTTON));
    }

    // --- drag threshold ---

    @Test
    public void smallMovesStayClicks() {
        assertFalse(isPastDragThreshold(100, 100, 100, 100));
        assertFalse(isPastDragThreshold(100, 100, 103, 102));
    }

    @Test
    public void largerMovesAreDrags() {
        assertTrue(isPastDragThreshold(100, 100, 100 + DRAG_THRESHOLD, 100));
        assertTrue(isPastDragThreshold(100, 100, 90, 120));
    }

    // --- which button area selects ---

    @Test
    public void defaultLayoutSelectsWithTheLeftButtonOnly() {
        assertTrue(canAreaSelect(MouseButton.LEFT, MouseButton.RIGHT));
        assertFalse(canAreaSelect(MouseButton.RIGHT, MouseButton.RIGHT));
        assertFalse(canAreaSelect(MouseButton.MIDDLE, MouseButton.RIGHT));
    }

    @Test
    public void middlePanKeepsTheRightDragSelectionAsASecondaryPath() {
        assertTrue(canAreaSelect(MouseButton.LEFT, MouseButton.MIDDLE));
        assertTrue(canAreaSelect(MouseButton.RIGHT, MouseButton.MIDDLE));
        assertFalse(canAreaSelect(MouseButton.MIDDLE, MouseButton.MIDDLE));
    }

    @Test
    public void rightSelectionStartsOnPressLeftWaitsForTheDrag() {
        assertTrue(areaSelectStartsOnPress(MouseButton.RIGHT));
        assertFalse(areaSelectStartsOnPress(MouseButton.LEFT));
    }

    // --- left drag ---

    @Test
    public void leftDragOnEmptySpaceStartsTheSelection() {
        assertTrue(leftDragStartsAreaSelection(false, false, true));
    }

    @Test
    public void leftPressWithoutDragIsStillAClick() {
        assertFalse(leftDragStartsAreaSelection(false, false, false));
    }

    @Test
    public void leftDragOnANodeKeepsTheToolMeaning() {
        assertFalse(leftDragStartsAreaSelection(true, false, true));
    }

    @Test
    public void leftDragClaimedByAToolDoesNotSelect() {
        // e.g. the move widget's arrows, or the rotation handle
        assertFalse(leftDragStartsAreaSelection(false, true, true));
    }

    // --- pan button press ---

    @Test
    public void panButtonPressWaitsToKnowIfItIsAClick() {
        assertTrue(holdsPressUntilClick(MouseButton.RIGHT, MouseButton.RIGHT));
        assertTrue(holdsPressUntilClick(MouseButton.MIDDLE, MouseButton.MIDDLE));
    }

    @Test
    public void otherButtonsReachTheToolsAtOnce() {
        assertFalse(holdsPressUntilClick(MouseButton.LEFT, MouseButton.RIGHT));
        assertFalse(holdsPressUntilClick(MouseButton.LEFT, MouseButton.MIDDLE));
        assertFalse(holdsPressUntilClick(MouseButton.RIGHT, MouseButton.MIDDLE));
    }

    // --- game controls: left Shift + left drag selects ---

    @Test
    public void leftShiftLeftPressOnEmptyGroundWithoutToolCanStartASelection() {
        assertTrue(shiftDragSelects(MouseButton.LEFT, true, true, false));
    }

    @Test
    public void shiftDragSelectionNeedsGameControlsWithoutToolLeftShiftAndEmptyGround() {
        assertFalse("a tool keeps its own rules", shiftDragSelects(MouseButton.LEFT, false, true, false));
        assertFalse("a plain left drag pans", shiftDragSelects(MouseButton.LEFT, true, false, false));
        assertFalse("on a node the left drag pans", shiftDragSelects(MouseButton.LEFT, true, true, true));
        assertFalse(shiftDragSelects(MouseButton.RIGHT, true, true, false));
        assertFalse(shiftDragSelects(MouseButton.MIDDLE, true, true, false));
    }
}
