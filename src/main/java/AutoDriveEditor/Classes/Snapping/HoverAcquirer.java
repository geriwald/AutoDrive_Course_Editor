package AutoDriveEditor.Classes.Snapping;

import java.util.ArrayList;
import java.util.List;

/**
 * Hover acquisition, like object snap tracking in CAD tools: resting the cursor on a node for
 * {@link #DWELL_MS} acquires it as a snap reference. Up to {@link #CAPACITY} nodes are kept, the
 * oldest dropped first. An acquired node stays until a new dwell on it releases it or the caller
 * clears the list at the end of the gesture. The caller feeds the hovered node and the time.
 *
 * @param <N> the node type
 */
public final class HoverAcquirer<N> {

    public static final long DWELL_MS = 350;
    public static final int CAPACITY = 3;

    private final List<N> acquired = new ArrayList<>();
    private N hovered;
    private long hoverStart;
    // a dwell counts once per visit: the cursor must leave the node to toggle it again
    private boolean armed;

    /**
     * @param node the node under the cursor, or null
     * @return true when the acquired list changed
     */
    public boolean update(N node, long nowMs) {
        if (node != hovered) {
            hovered = node;
            hoverStart = nowMs;
            armed = node != null;
            return false;
        }
        if (!armed || nowMs - hoverStart < DWELL_MS) return false;
        armed = false;
        if (!acquired.remove(node)) {
            if (acquired.size() == CAPACITY) acquired.remove(0);
            acquired.add(node);
        }
        return true;
    }

    /** The acquired nodes, oldest first. */
    public List<N> getAcquired() { return new ArrayList<>(acquired); }

    /** The node whose dwell is running, or null. */
    public N getPending() { return armed ? hovered : null; }

    public void clear() {
        acquired.clear();
        hovered = null;
        armed = false;
    }
}
