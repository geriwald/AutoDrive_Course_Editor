package AutoDriveEditor.GameControls;

import java.util.List;

/**
 * The road network as seen by the game-controls mode.
 * <p>
 * {@link #outgoing} and {@link #incoming} return the live, ordered connection
 * lists of a node, like AutoDrive's {@code out} and {@code incoming} tables.
 * Every other method changes the network and is expected to record its own
 * undo step, so that one game gesture is one undo step.
 *
 * @param <N> the node type
 */
public interface GameGraph<N> {

    List<N> outgoing(N node);

    List<N> incoming(N node);

    /** False once the node has been removed from the network (for example by an undo). */
    boolean exists(N node);

    boolean isSubprio(N node);

    /** Toggles the connection start to end, with AutoDrive's toggleConnectionBetween() rules. */
    void toggleConnection(N start, N end, boolean reverse, boolean dual);

    /**
     * Creates a node at the given world position. When {@code connectFrom} is not null,
     * the new node is connected from it with AutoDrive's toggleConnectionBetween() rules.
     */
    N createNode(double worldX, double worldZ, boolean subprio, N connectFrom, boolean reverse, boolean dual);

    void deleteNodes(List<N> nodes);

    void toggleSubprio(N node);

    void setSubprio(List<N> nodes, boolean subprio);

    /** Sets every connection along the section to the given AutoDrive direction (1 ahead, 2 backward, 3 dual). */
    void setSectionDirection(List<N> section, int direction);

    /** Opens the destination dialog: create one when the node has none, edit it otherwise. */
    void addOrEditMarker(N node);

    void deleteMarker(N node);

    void startMove(N node);

    void moveNode(N node, double worldX, double worldZ, boolean keepHeight);

    void finishMove(N node);
}
