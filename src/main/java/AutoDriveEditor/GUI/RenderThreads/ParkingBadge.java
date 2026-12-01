package AutoDriveEditor.GUI.RenderThreads;

/** Where a park destination shows its P badge on the map. */
final class ParkingBadge {

    private ParkingBadge() {}

    /**
     * @param parking    the node is a park destination and parking icons are shown
     * @param labelShown the node's name label is drawn (it then carries the badge)
     * @param inHoverBox the node is hovered and its name shows in the hover box
     * @return true to draw the badge on the node itself
     */
    static boolean onNode(boolean parking, boolean labelShown, boolean inHoverBox) {
        return parking && !labelShown && !inHoverBox;
    }
}
