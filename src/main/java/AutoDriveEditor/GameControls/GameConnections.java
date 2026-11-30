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
}
