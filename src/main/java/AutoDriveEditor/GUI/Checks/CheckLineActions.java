package AutoDriveEditor.GUI.Checks;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Which action each line of the Checks panel offers, on that line. Findings whose fix needs a
 * human decision (dead ends, islands, unreachable destinations, turns, reverse links) only select.
 */
public final class CheckLineActions {

    public enum Action { LOAD_HEIGHTMAP, FIX_HEIGHTS, DELETE_ISOLATED, FIX_LINKS, SCAN, MERGE, SUBDIVIDE, DELETE_OUTSIDE }

    private CheckLineActions() {}

    public static List<Action> of(ChecksRunner.Check check) {
        switch (check) {
            case HEIGHTMAP:
            case SCALE: return Collections.singletonList(Action.LOAD_HEIGHTMAP);
            case HEIGHTS: return Collections.singletonList(Action.FIX_HEIGHTS);
            case ISOLATED: return Collections.singletonList(Action.DELETE_ISOLATED);
            case LINKS: return Collections.singletonList(Action.FIX_LINKS);
            case OVERLAPS: return Arrays.asList(Action.SCAN, Action.MERGE);
            case LONG_SEGMENTS: return Collections.singletonList(Action.SUBDIVIDE);
            case BOUNDS: return Collections.singletonList(Action.DELETE_OUTSIDE);
            default: return Collections.emptyList();
        }
    }

    /**
     * @param status the line's verdict
     * @param findings the number of nodes it points at
     * @return true when the action shows on its line
     */
    public static boolean shown(Action action, CheckStatus status, int findings) {
        switch (action) {
            case LOAD_HEIGHTMAP: return status != CheckStatus.OK;
            case SCAN: return true;
            default: return findings > 0;
        }
    }
}
