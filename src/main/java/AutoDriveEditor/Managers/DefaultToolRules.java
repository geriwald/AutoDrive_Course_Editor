package AutoDriveEditor.Managers;

/**
 * Game-controls mode has no "no tool" state: the Select tool is the default tool.
 * Pure rules, kept free of Swing state so they can be unit tested.
 */
public final class DefaultToolRules {

    private DefaultToolRules() {}

    /**
     * @param gameControls the Game Controls setting
     * @param noTool no toolbar tool is active (a tool was turned off, or nothing was picked yet)
     * @return true when the Select tool must become the active tool
     */
    public static boolean selectWhenNoTool(boolean gameControls, boolean noTool) {
        return gameControls && noTool;
    }

    /**
     * A right click without movement first cancels what the tool has under way; only when
     * there is nothing to cancel does it return to the Select tool. In the Select tool a
     * right click keeps clearing the selection, and modified right clicks keep their meaning.
     *
     * @param gameControls the Game Controls setting
     * @param inSelectTool the Select tool is the active tool
     * @param somethingToCancel the tool has a line, curve, pending node or selection under way
     * @param modifierHeld Ctrl, Alt or Shift is held
     */
    public static boolean rightClickReturnsToSelect(boolean gameControls, boolean inSelectTool, boolean somethingToCancel, boolean modifierHeld) {
        return gameControls && !inSelectTool && !somethingToCancel && !modifierHeld;
    }

    /**
     * What a plain right click cancels before it may return to the Select tool.
     *
     * @param lineInProgress a line or curve tool has its start node picked
     * @param curvePreview a curve is being edited
     * @param chainPending a game-controls chain is under way
     * @param areaDragging an area selection is being drawn
     * @param rightClickClearsSelection the tool clears its selection on a right click (its selection is its input)
     * @param selectionNotEmpty nodes are selected
     */
    public static boolean somethingToCancel(boolean lineInProgress, boolean curvePreview, boolean chainPending,
                                            boolean areaDragging, boolean rightClickClearsSelection, boolean selectionNotEmpty) {
        return lineInProgress || curvePreview || chainPending || areaDragging || (rightClickClearsSelection && selectionNotEmpty);
    }
}
