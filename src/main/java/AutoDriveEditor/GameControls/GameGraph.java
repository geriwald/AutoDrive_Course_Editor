package AutoDriveEditor.GameControls;

/**
 * The network as the node drag sees it: a node moves, alone or with the selection it belongs to.
 *
 * @param <N> the node type
 */
public interface GameGraph<N> {

    /** False once the node has been removed from the network (for example by an undo). */
    boolean exists(N node);

    void startMove(N node);

    void moveNode(N node, double worldX, double worldZ, boolean keepHeight);

    void finishMove(N node);
}
