package AutoDriveEditor.GUI.Checks;

import org.junit.Test;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Collections;

import static org.junit.Assert.*;

public class CheckBadgesTest {

    private static NodeFindings findings(CheckStatus s) {
        return new NodeFindings(s, Collections.singletonList(new NodeNote("finding_dead_end")));
    }

    @Test
    public void oneBadgePerNodeAndTheWorstSeverityWins() {
        assertNull(CheckBadges.severity(null, false, false));
        assertEquals(CheckStatus.INFO, CheckBadges.severity(findings(CheckStatus.INFO), false, false));
        // a node the overlap scan marked keeps at least its yellow badge
        assertEquals(CheckStatus.WARNING, CheckBadges.severity(findings(CheckStatus.INFO), true, false));
        assertEquals(CheckStatus.WARNING, CheckBadges.severity(null, true, false));
        assertEquals(CheckStatus.ERROR, CheckBadges.severity(findings(CheckStatus.ERROR), true, false));
        // a node at Y = -1 keeps its badge when the checks are off or found nothing
        assertEquals(CheckStatus.WARNING, CheckBadges.severity(null, false, true));
    }

    @Test
    public void theBadgeTakesTheSeverityColourAndKeepsItsShape() {
        BufferedImage icon = new BufferedImage(4, 1, BufferedImage.TYPE_INT_ARGB);
        icon.setRGB(0, 0, new Color(0xff, 0xfc, 0x00).getRGB());   // yellow body
        icon.setRGB(1, 0, new Color(5, 5, 5).getRGB());            // black mark
        icon.setRGB(2, 0, 0);                                       // transparent
        icon.setRGB(3, 0, new Color(0xff, 0xfc, 0x00, 128).getRGB()); // anti-aliased edge
        BufferedImage red = CheckBadges.tint(icon, new Color(0xd2, 0x48, 0x3e));
        assertEquals(new Color(0xd2, 0x48, 0x3e).getRGB(), red.getRGB(0, 0));
        assertEquals(new Color(5, 5, 5).getRGB(), red.getRGB(1, 0));
        assertEquals(0, red.getRGB(2, 0));
        assertEquals(128, new Color(red.getRGB(3, 0), true).getAlpha());
        assertEquals(0xd2, new Color(red.getRGB(3, 0), true).getRed());
    }

    @Test
    public void aStaleBadgeIsGreyAndTranslucent() {
        BufferedImage icon = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
        icon.setRGB(0, 0, CheckBadges.ERROR.getRGB());
        icon.setRGB(1, 0, 0);
        BufferedImage stale = CheckBadges.stale(icon);
        Color c = new Color(stale.getRGB(0, 0), true);
        assertEquals(c.getRed(), c.getGreen());
        assertEquals(c.getGreen(), c.getBlue());
        assertEquals(Math.round(255 * CheckBadges.STALE_ALPHA), c.getAlpha());
        assertEquals(0, stale.getRGB(1, 0));
    }
}
