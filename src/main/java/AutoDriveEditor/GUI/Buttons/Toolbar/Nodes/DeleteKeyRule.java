package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

/** What the Delete and Backspace keys do: delete the selection, or else switch the Delete tool. */
public final class DeleteKeyRule {

    public enum Outcome { DELETE_SELECTION, TOOL_ON, TOOL_OFF }

    private DeleteKeyRule() {}

    public static Outcome decide(boolean hasSelection, boolean toolActive) {
        if (hasSelection) return Outcome.DELETE_SELECTION;
        return toolActive ? Outcome.TOOL_OFF : Outcome.TOOL_ON;
    }
}
