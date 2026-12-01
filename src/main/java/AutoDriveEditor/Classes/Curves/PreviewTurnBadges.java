package AutoDriveEditor.Classes.Curves;

import AutoDriveEditor.GUI.Checks.CheckBadges;
import AutoDriveEditor.GUI.Checks.CheckStatus;
import AutoDriveEditor.GUI.Checks.CurveTurns;
import AutoDriveEditor.GUI.Checks.NetworkChecks;

/**
 * The check badge a curve preview shows on a node where AutoDrive will brake hard, the same
 * badge the Speed checks put on the map once the curve is built.
 */
public final class PreviewTurnBadges {

    private PreviewTurnBadges() {}

    /**
     * @param turnDegrees the turn at a preview node
     * @return a sharp turn error from 50 degrees, a medium turn warning from 30, otherwise null
     */
    public static CheckBadges.Badge badgeFor(double turnDegrees) {
        switch (CurveTurns.band(NetworkChecks.cornerSpeedKmh(turnDegrees))) {
            case CRAWL: return new CheckBadges.Badge(CheckBadges.Glyph.SHARP_TURN, CheckStatus.ERROR, 1);
            case SLOW: return new CheckBadges.Badge(CheckBadges.Glyph.MEDIUM_TURN, CheckStatus.WARNING, 1);
            default: return null;
        }
    }
}
