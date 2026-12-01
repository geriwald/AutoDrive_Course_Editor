package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import static org.junit.Assert.*;

/** K4 in the Checks panel: every line and group shows its check's glyph on the severity disc, at 16 px. */
public class ChecksPanelIconsTest {

    private static ChecksRunner.Report report() {
        // a -> b one way: b is a dead end, a has no way in; no heightmap
        MapNode a = new MapNode(1, 0, 50, 0, 0, false), b = new MapNode(2, 10, 50, 0, 0, false);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        return ChecksRunner.compute(new ChecksRunner.Inputs(NetworkSnapshot.of(Arrays.asList(a, b)), false,
                "none", 0, 0, 1, 1024, 1024, 0.1, (x, z) -> 50.0));
    }

    private static BufferedImage paint(Icon icon) {
        BufferedImage img = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        icon.paintIcon(null, g, 0, 0);
        g.dispose();
        return img;
    }

    private static boolean near(Color expected, int argb) {
        Color c = new Color(argb, true);
        return c.getAlpha() > 200 && Math.abs(c.getRed() - expected.getRed()) <= 14
                && Math.abs(c.getGreen() - expected.getGreen()) <= 14 && Math.abs(c.getBlue() - expected.getBlue()) <= 14;
    }

    @Test
    public void thePanelUsesTheMapsSeverityColours() {
        assertEquals(CheckBadges.WARNING, ChecksPanel.StatusIcon.WARNING);
        assertEquals(CheckBadges.ERROR, ChecksPanel.StatusIcon.ERROR);
        assertEquals(CheckBadges.INFO, ChecksPanel.StatusIcon.INFO);
    }

    @Test
    public void lineAndGroupIconsAre16PxWithTheirGlyph() {
        AutoDriveEditor.Locale.LocaleManager.setLocale();
        ChecksPanel panel = new ChecksPanel();
        panel.show(report());
        for (ChecksRunner.Check c : ChecksRunner.Check.values()) {
            ChecksPanel.StatusIcon icon = panel.lineIcon(c);
            assertEquals(16, icon.getIconWidth());
            assertEquals(16, icon.getIconHeight());
            assertEquals(CheckBadges.glyphOf(c), icon.glyph);
        }
        for (CheckGroup g : CheckGroup.values()) {
            ChecksPanel.StatusIcon icon = panel.groupIcon(g);
            assertEquals(16, icon.getIconWidth());
            assertEquals(CheckBadges.glyphOf(g), icon.glyph);
        }
    }

    @Test
    public void aFindingShowsTheSeverityDiscAndALineWithoutFindingKeepsTheGreenTick() {
        AutoDriveEditor.Locale.LocaleManager.setLocale();
        ChecksPanel panel = new ChecksPanel();
        ChecksRunner.Report r = report();
        panel.show(r);
        assertEquals(CheckStatus.WARNING, r.get(ChecksRunner.Check.DEAD_ENDS).status);
        BufferedImage dead = paint(panel.lineIcon(ChecksRunner.Check.DEAD_ENDS));
        // inside the disc, left of the dead-end bar, below the stem
        assertTrue(near(CheckBadges.WARNING, dead.getRGB(3, 10)));
        assertEquals(CheckStatus.OK, r.get(ChecksRunner.Check.BOUNDS).status);
        BufferedImage ok = paint(panel.lineIcon(ChecksRunner.Check.BOUNDS));
        assertTrue(near(ChecksPanel.StatusIcon.OK, ok.getRGB(2, 7)));
    }
}
