package AutoDriveEditor.GameControls;

/**
 * The one node gesture of the single control model: a right drag on a node moves it, or the
 * selection it belongs to, in every tool. A right click without a drag is not a move: it goes
 * back to the tools as a click.
 *
 * @param <N> the node type
 */
public class NodeDragController<N> {

    private final GameGraph<N> graph;
    // node under the pressed right button, that a drag will move
    private N moveCandidate;
    private GameMouseButton moveButton;
    private boolean moving;

    public NodeDragController(GameGraph<N> graph) {
        this.graph = graph;
    }

    public boolean isMoving() { return moving; }

    /**
     * A mouse button went down.
     * @return true when the press may move the node, so neither the pan nor the tools take it
     */
    public boolean mousePressed(GameMouseButton button, N hovered) {
        if (hovered == null || moveCandidate != null || button != GameMouseButton.RIGHT) return false;
        moveCandidate = hovered;
        moveButton = button;
        moving = false;
        return true;
    }

    /** Forgets a press that would have moved a node; the press is handled as a click instead. */
    public void cancelMove() {
        moveCandidate = null;
        moveButton = null;
        moving = false;
    }

    /**
     * The mouse moved far enough with the button held to count as a drag.
     * @param keepHeight Shift is held: the nodes keep their height
     * @return true when a node is being moved
     */
    public boolean mouseDragged(boolean keepHeight, double worldX, double worldZ) {
        if (moveCandidate == null) return false;
        if (!moving) {
            moving = true;
            graph.startMove(moveCandidate);
        }
        graph.moveNode(moveCandidate, worldX, worldZ, keepHeight);
        return true;
    }

    /** @return true when the release ended a move */
    public boolean mouseReleased(GameMouseButton button) {
        if (moveCandidate == null || button != moveButton) return false;
        N moved = moveCandidate;
        boolean wasMoving = moving;
        cancelMove();
        if (wasMoving && graph.exists(moved)) graph.finishMove(moved);
        return wasMoving;
    }
}
