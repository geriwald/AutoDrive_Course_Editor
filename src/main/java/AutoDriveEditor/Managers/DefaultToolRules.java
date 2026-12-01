package AutoDriveEditor.Managers;

/**
 * The single control model: the Select tool is the default tool, and a right click or Esc first
 * cancels what the tool has in progress before it returns to Select. Pure rules, kept free of
 * Swing state so they can be unit tested.
 */
public final class DefaultToolRules {

    private DefaultToolRules() {}

    /**
     * @param noTool no toolbar tool is active (a tool was turned off, or nothing was picked yet)
     * @return true when the Select tool must become the active tool
     */
    public static boolean selectWhenNoTool(boolean noTool) {
        return noTool;
    }

    /**
     * A right click without movement first cancels what the tool has under way; only when
     * there is nothing to cancel does it return to the Select tool. In the Select tool a
     * right click keeps clearing the selection.
     *
     * @param inSelectTool the Select tool is the active tool
     * @param somethingToCancel the tool has a link, curve or selection under way
     */
    public static boolean rightClickReturnsToSelect(boolean inSelectTool, boolean somethingToCancel) {
        return !inSelectTool && !somethingToCancel;
    }

    /**
     * What a plain right click cancels before it may return to the Select tool.
     *
     * @param linkInProgress the Link tool draws a link or has links pending (pending links stay: Apply or Cancel resolve them)
     * @param curvePreview a curve is being edited (experimental arc)
     * @param areaDragging an area selection is being drawn
     * @param rightClickClearsSelection the tool clears its selection on a right click (its selection is its input)
     * @param selectionNotEmpty nodes are selected
     */
    public static boolean somethingToCancel(boolean linkInProgress, boolean curvePreview,
                                            boolean areaDragging, boolean rightClickClearsSelection, boolean selectionNotEmpty) {
        return linkInProgress || curvePreview || areaDragging || (rightClickClearsSelection && selectionNotEmpty);
    }
}
