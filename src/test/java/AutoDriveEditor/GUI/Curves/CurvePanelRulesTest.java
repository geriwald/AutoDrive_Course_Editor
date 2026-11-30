package AutoDriveEditor.GUI.Curves;

import AutoDriveEditor.GUI.Curves.CurvePanelRules.KeyAction;
import org.junit.Test;

import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

public class CurvePanelRulesTest {

    // keys

    @Test
    public void enterAppliesAndEscapeCancelsWhileTheCurvePanelIsShown() {
        assertEquals(KeyAction.APPLY, CurvePanelRules.keyAction(KeyEvent.VK_ENTER, true, false, false));
        assertEquals(KeyAction.CANCEL, CurvePanelRules.keyAction(KeyEvent.VK_ESCAPE, true, false, false));
    }

    @Test
    public void keysDoNothingWithoutACurvePanel() {
        assertEquals(KeyAction.NONE, CurvePanelRules.keyAction(KeyEvent.VK_ENTER, false, false, false));
        assertEquals(KeyAction.NONE, CurvePanelRules.keyAction(KeyEvent.VK_ESCAPE, false, false, false));
    }

    @Test
    public void aPendingGameControlsChainTakesEscapeFirst() {
        // the first Esc ends the chain (game controls), the next one cancels the curve
        assertEquals(KeyAction.NONE, CurvePanelRules.keyAction(KeyEvent.VK_ESCAPE, true, true, false));
        // Enter has no meaning for the chain, it still applies the curve
        assertEquals(KeyAction.APPLY, CurvePanelRules.keyAction(KeyEvent.VK_ENTER, true, true, false));
    }

    @Test
    public void keysTypedInATextFieldAreLeftAlone() {
        assertEquals(KeyAction.NONE, CurvePanelRules.keyAction(KeyEvent.VK_ENTER, true, false, true));
        assertEquals(KeyAction.NONE, CurvePanelRules.keyAction(KeyEvent.VK_ESCAPE, true, false, true));
    }

    @Test
    public void otherKeysDoNothing() {
        assertEquals(KeyAction.NONE, CurvePanelRules.keyAction(KeyEvent.VK_A, true, false, false));
    }

    // control point radios

    @Test
    public void aBezierOffersOneToFourControlPoints() {
        assertEquals(Arrays.asList(1, 2, 3, 4), CurvePanelRules.controlPointChoices(1, 4));
    }

    @Test
    public void aFixedCountOffersNoChoice() {
        // the arc spline always has its four handles
        assertEquals(Collections.emptyList(), CurvePanelRules.controlPointChoices(4, 4));
    }

    @Test
    public void theRadioShowsTheCurveCountClampedToTheChoices() {
        assertEquals(2, CurvePanelRules.selectedChoice(2, 1, 4));
        assertEquals(1, CurvePanelRules.selectedChoice(0, 1, 4));
        assertEquals(4, CurvePanelRules.selectedChoice(9, 1, 4));
    }
}
