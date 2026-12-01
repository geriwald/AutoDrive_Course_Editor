package AutoDriveEditor.Classes.Curves;

import AutoDriveEditor.GUI.Checks.CheckBadges;
import AutoDriveEditor.GUI.Checks.CheckStatus;
import org.junit.Test;

import static org.junit.Assert.*;

/** The check badge a pending curve shows on a preview node, by how sharply it turns there. */
public class PreviewTurnBadgesTest {

    @Test
    public void aSharpTurnGetsTheErrorBadge() {
        CheckBadges.Badge b = PreviewTurnBadges.badgeFor(50);
        assertEquals(CheckBadges.Glyph.SHARP_TURN, b.glyph);
        assertEquals(CheckStatus.ERROR, b.severity);
        assertEquals(1, b.count);
        assertEquals(CheckBadges.Glyph.SHARP_TURN, PreviewTurnBadges.badgeFor(90).glyph);
    }

    @Test
    public void aMediumTurnGetsTheWarningBadge() {
        for (double deg : new double[]{30, 40, 49.9}) {
            CheckBadges.Badge b = PreviewTurnBadges.badgeFor(deg);
            assertEquals("at " + deg, CheckBadges.Glyph.MEDIUM_TURN, b.glyph);
            assertEquals("at " + deg, CheckStatus.WARNING, b.severity);
        }
    }

    @Test
    public void aGentleTurnGetsNoBadge() {
        assertNull(PreviewTurnBadges.badgeFor(0));
        assertNull(PreviewTurnBadges.badgeFor(4));
        assertNull(PreviewTurnBadges.badgeFor(20));
        assertNull(PreviewTurnBadges.badgeFor(29.9));
    }
}
