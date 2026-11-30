package AutoDriveEditor.GameControls;

import java.util.ArrayList;
import java.util.List;

/**
 * Ports of the connection and section rules of AutoDrive's ADGraphManager
 * (FS25_AutoDrive 3.0.1.4, scripts/Manager/GraphManager.lua), working on the
 * incoming/outgoing lists of a {@link GameGraph}.
 */
public final class GameConnections {

    /** Section directions, as returned by ADGraphManager:getIsWayPointJunction(). */
    public static final int NO_JUNCTION = 0;
    public static final int AHEAD = 1;
    public static final int BACKWARD = 2;
    public static final int DUAL = 3;
    public static final int REVERSE = 4;

    /** Same cap as ADGraphManager.MAX_POINTS_IN_SECTION. */
    static final int MAX_POINTS_IN_SECTION = 100000;

    private GameConnections() {}

    /** ADGraphManager:toggleConnectionBetween() */
    public static <N> void toggle(GameGraph<N> g, N start, N end, boolean reverse, boolean dual) {
        if (g.outgoing(start).contains(end) || g.incoming(end).contains(start)) {
            g.outgoing(start).remove(end);
            g.incoming(end).remove(start);
        } else {
            g.outgoing(start).add(end);
            if (!reverse) {
                g.incoming(end).add(start);
                if (dual) {
                    g.outgoing(end).add(start);
                    g.incoming(start).add(end);
                }
            }
        }
    }

    /** ADGraphManager:setConnectionBetween(): replaces every link between the two nodes. */
    public static <N> void setDirection(GameGraph<N> g, N start, N end, int direction) {
        if (direction < AHEAD || direction > REVERSE) return;
        g.outgoing(start).remove(end);
        g.incoming(start).remove(end);
        g.outgoing(end).remove(start);
        g.incoming(end).remove(start);
        switch (direction) {
            case AHEAD:
                g.outgoing(start).add(end);
                g.incoming(end).add(start);
                break;
            case BACKWARD:
                g.incoming(start).add(end);
                g.outgoing(end).add(start);
                break;
            case DUAL:
                g.outgoing(start).add(end);
                g.incoming(end).add(start);
                g.outgoing(end).add(start);
                g.incoming(start).add(end);
                break;
            default:
                g.outgoing(start).add(end);
                break;
        }
    }

    private static <N> List<N> neighbours(GameGraph<N> g, N node) {
        List<N> result = new ArrayList<>();
        for (N n : g.incoming(node)) if (!result.contains(n)) result.add(n);
        for (N n : g.outgoing(node)) if (!result.contains(n)) result.add(n);
        return result;
    }

    /** ADGraphManager:isReverseRoad() */
    static <N> boolean isReverseRoad(GameGraph<N> g, N start, N target) {
        return !g.incoming(target).contains(start) && g.outgoing(start).contains(target);
    }

    /** ADGraphManager:getIsWayPointJunction(): the direction of the section starting at start towards target. */
    public static <N> int junctionDirection(GameGraph<N> g, N start, N target) {
        if (start == null || target == null) return NO_JUNCTION;
        int startCount = neighbours(g, start).size();
        int targetCount = neighbours(g, target).size();
        boolean startInTarget = g.incoming(start).contains(target);
        boolean targetOutStart = g.outgoing(target).contains(start);
        boolean startOutTarget = g.outgoing(start).contains(target);
        boolean targetInStart = g.incoming(target).contains(start);

        if (!(startInTarget && targetOutStart) && startOutTarget && targetInStart && startCount >= 3 && targetCount == 2) {
            return AHEAD;
        } else if (startInTarget && targetOutStart && !(startOutTarget && targetInStart) && startCount >= 3 && targetCount == 2) {
            return BACKWARD;
        } else if (startInTarget && targetOutStart && startOutTarget && targetInStart && startCount >= 3 && targetCount == 2) {
            return DUAL;
        } else if (startOutTarget && !targetInStart && startCount >= 3) {
            return REVERSE;
        }
        return NO_JUNCTION;
    }

    /** ADGraphManager:getIsWayPointInSection() */
    static <N> boolean isInSection(GameGraph<N> g, N node, int direction) {
        List<N> connected = neighbours(g, node);
        if (connected.size() == 2 && direction != REVERSE) {
            boolean foundReverse = false;
            for (N other : connected) {
                foundReverse = foundReverse || isReverseRoad(g, node, other);
            }
            return !foundReverse;
        }
        return connected.size() == 1 && direction == REVERSE;
    }

    /**
     * ADGraphManager:getWayPointsInSection(): the nodes from start, through target,
     * up to the next junction or dead end. Empty for directions other than 1 to 3.
     */
    public static <N> List<N> sectionNodes(GameGraph<N> g, N start, N target, int direction) {
        List<N> section = new ArrayList<>();
        if (direction < AHEAD || direction > DUAL) return section;
        N previous = start;
        N next = target;
        section.add(previous);
        int count = 1;
        while (count < MAX_POINTS_IN_SECTION && isInSection(g, next, direction)) {
            count++;
            section.add(next);
            N candidate = firstOtherThan(g.incoming(next), previous, 2);
            if (candidate == null) candidate = firstOtherThan(g.outgoing(next), previous, 2);
            if (candidate == null) break;
            previous = next;
            next = candidate;
        }
        if (!section.contains(next)) section.add(next);
        return section;
    }

    // AutoDrive only looks at the first two entries of each list.
    private static <N> N firstOtherThan(List<N> list, N excluded, int maxEntries) {
        for (int i = 0; i < Math.min(maxEntries, list.size()); i++) {
            if (list.get(i) != excluded) return list.get(i);
        }
        return null;
    }

    /** ADGraphManager:deleteWayPointsInSection(): the inner nodes, plus the last one when it is a dead end. */
    public static <N> List<N> sectionNodesToDelete(GameGraph<N> g, List<N> section) {
        List<N> toDelete = new ArrayList<>();
        if (section.size() <= 2) return toDelete;
        for (int i = 1; i < section.size() - 1; i++) toDelete.add(section.get(i));
        N last = section.get(section.size() - 1);
        if (neighbours(g, last).size() == 1) toDelete.add(last);
        return toDelete;
    }

    /** The inner nodes of a section, the ones ADGraphManager:setWayPointsFlagsInSection() changes. */
    public static <N> List<N> innerNodes(List<N> section) {
        List<N> inner = new ArrayList<>();
        for (int i = 1; i < section.size() - 1; i++) inner.add(section.get(i));
        return inner;
    }
}
