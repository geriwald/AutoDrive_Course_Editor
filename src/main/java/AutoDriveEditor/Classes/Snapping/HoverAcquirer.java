package AutoDriveEditor.Classes.Snapping;

import java.util.ArrayList;
import java.util.List;

/**
 * Hover acquisition, like object snap tracking in CAD tools: resting the cursor on a node for
 * {@link #DWELL_MS} acquires it as a snap reference. Up to {@link #CAPACITY} nodes are kept, the
 * oldest dropped first. Dwelling again on an acquired node releases it, and each acquisition
 * expires {@link #EXPIRY_MS} after it was made. The caller feeds the hovered node and the time.
 *
 * @param <N> the node type
 */
public final class HoverAcquirer<N> {

    public static final long DWELL_MS = 350;
    public static final long EXPIRY_MS = 10000;
    public static final int CAPACITY = 3;

    private final List<N> acquired = new ArrayList<>();
    private final List<Long> acquiredAt = new ArrayList<>();
    private N hovered;
    private long hoverStart;
    // a dwell counts once per visit: the cursor must leave the node to toggle it again
    private boolean armed;

    /**
     * @param node the node under the cursor, or null
     * @return true when the acquired list changed
     */
    public boolean update(N node, long nowMs) {
        boolean changed = false;
        for (int i = acquired.size() - 1; i >= 0; i--) {
            if (nowMs - acquiredAt.get(i) > EXPIRY_MS) {
                acquired.remove(i);
                acquiredAt.remove(i);
                changed = true;
            }
        }
        if (node != hovered) {
            hovered = node;
            hoverStart = nowMs;
            armed = node != null;
            return changed;
        }
        if (armed && nowMs - hoverStart >= DWELL_MS) {
            armed = false;
            int i = acquired.indexOf(node);
            if (i >= 0) {
                acquired.remove(i);
                acquiredAt.remove(i);
            } else {
                if (acquired.size() == CAPACITY) {
                    acquired.remove(0);
                    acquiredAt.remove(0);
                }
                acquired.add(node);
                acquiredAt.add(nowMs);
            }
            changed = true;
        }
        return changed;
    }

    /** The acquired nodes, oldest first. */
    public List<N> getAcquired() { return new ArrayList<>(acquired); }

    /** The node whose dwell is running, or null. */
    public N getPending() { return armed ? hovered : null; }

    public void clear() {
        acquired.clear();
        acquiredAt.clear();
        hovered = null;
        armed = false;
    }
}
