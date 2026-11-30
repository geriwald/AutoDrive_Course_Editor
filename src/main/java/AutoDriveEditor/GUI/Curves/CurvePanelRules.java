package AutoDriveEditor.GUI.Curves;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/** Pure rules of the curve panel: its keys and its control point choices. */
public final class CurvePanelRules {

    public enum KeyAction { APPLY, CANCEL, NONE }

    private CurvePanelRules() {}

    /**
     * Enter applies the curve and Esc cancels it while the curve panel is shown.
     * A game-controls chain waiting for its next node takes Esc first: the first Esc
     * ends the chain, the next one cancels the curve. Keys typed in a text field stay there.
     *
     * @param panelShown        the curve panel is on screen (a curve preview is being edited)
     * @param gameChainPending  game-controls mode has a pending first node
     * @param textFieldFocused  a text component has the keyboard focus
     */
    public static KeyAction keyAction(int keyCode, boolean panelShown, boolean gameChainPending, boolean textFieldFocused) {
        if (!panelShown || textFieldFocused) return KeyAction.NONE;
        if (keyCode == KeyEvent.VK_ENTER) return KeyAction.APPLY;
        if (keyCode == KeyEvent.VK_ESCAPE && !gameChainPending) return KeyAction.CANCEL;
        return KeyAction.NONE;
    }

    /** @return the control point counts offered as radio buttons; none when the count is fixed */
    public static List<Integer> controlPointChoices(int min, int max) {
        List<Integer> choices = new ArrayList<>();
        if (min >= max) return choices;
        for (int n = min; n <= max; n++) choices.add(n);
        return choices;
    }

    /** @return the radio to select for a curve with {@code current} control points */
    public static int selectedChoice(int current, int min, int max) {
        return Math.max(min, Math.min(max, current));
    }
}
