package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.GUI.Checks.ChecksRunner.Check;
import org.junit.Test;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

import static org.junit.Assert.*;

/** K4 check badges: one glyph per check on a severity disc, beside the node, with a count. */
public class CheckBadgesTest {

    private static NodeFindings findings(Check... checks) {
        List<NodeNote> notes = new ArrayList<>();
        for (Check c : checks) notes.add(new NodeNote("finding_" + c.name().toLowerCase(Locale.ROOT)));
        return new NodeFindings(CheckStatus.WARNING, checks[0], notes, Arrays.asList(checks), Collections.nCopies(checks.length, CheckStatus.WARNING));
    }

    private static NodeFindings findings(CheckStatus severity, Check worst, Check... checks) {
        List<NodeNote> notes = new ArrayList<>();
        for (Check ignored : checks) notes.add(new NodeNote("finding_x"));
        return new NodeFindings(severity, worst, notes, Arrays.asList(checks), Collections.nCopies(checks.length, severity));
    }

    private static boolean near(Color expected, int argb, int tolerance) {
        Color c = new Color(argb, true);
        return c.getAlpha() > 200 && Math.abs(c.getRed() - expected.getRed()) <= tolerance
                && Math.abs(c.getGreen() - expected.getGreen()) <= tolerance && Math.abs(c.getBlue() - expected.getBlue()) <= tolerance;
    }

    @Test
    public void everyCheckHasItsOwnGlyph() {
        Set<CheckBadges.Glyph> seen = EnumSet.noneOf(CheckBadges.Glyph.class);
        for (Check c : Check.values()) {
            CheckBadges.Glyph g = CheckBadges.glyphOf(c);
            assertNotNull(c.name(), g);
            assertTrue("one glyph per check: " + c, seen.add(g));
        }
        assertEquals(CheckBadges.Glyph.DEAD_END, CheckBadges.glyphOf(Check.DEAD_ENDS));
        assertEquals(CheckBadges.Glyph.ISLAND, CheckBadges.glyphOf(Check.ISLANDS));
        assertEquals(CheckBadges.Glyph.OUT_OF_MAP, CheckBadges.glyphOf(Check.BOUNDS));
    }

    @Test
    public void everyGlyphIsAnSvgResource() {
        for (CheckBadges.Glyph g : CheckBadges.Glyph.values())
            assertNotNull(g.resource, CheckBadges.class.getClassLoader().getResource(g.resource));
    }

    @Test
    public void everyGroupHasAGlyph() {
        for (CheckGroup g : CheckGroup.values()) assertNotNull(g.name(), CheckBadges.glyphOf(g));
    }

    @Test
    public void theMapWideChecksNeverDrawAMapBadge() {
        assertFalse(CheckBadges.onMap(Check.HEIGHTMAP));
        assertFalse(CheckBadges.onMap(Check.SCALE));
        assertTrue(CheckBadges.onMap(Check.HEIGHTS));
        assertTrue(CheckBadges.onMap(Check.DEAD_ENDS));
        assertTrue(CheckBadges.onMap(Check.BOUNDS));
    }

    @Test
    public void severityColours() {
        assertEquals(new Color(0xf2c12e), CheckBadges.WARNING);
        assertEquals(new Color(0xd2483e), CheckBadges.ERROR);
        assertEquals(new Color(0x3d7fc4), CheckBadges.INFO);
        assertEquals(CheckBadges.ERROR, CheckBadges.colourOf(CheckStatus.ERROR));
        assertEquals(CheckBadges.WARNING, CheckBadges.colourOf(CheckStatus.WARNING));
        assertEquals(CheckBadges.INFO, CheckBadges.colourOf(CheckStatus.INFO));
    }

    @Test
    public void theBadgeShowsTheWorstFindingAndHowManyThereAre() {
        assertNull(CheckBadges.badgeOf(null, false, false));
        CheckBadges.Badge one = CheckBadges.badgeOf(findings(CheckStatus.WARNING, Check.DEAD_ENDS, Check.DEAD_ENDS), false, false);
        assertEquals(CheckBadges.Glyph.DEAD_END, one.glyph);
        assertEquals(CheckStatus.WARNING, one.severity);
        assertEquals(1, one.count);
        CheckBadges.Badge two = CheckBadges.badgeOf(findings(CheckStatus.ERROR, Check.UNREACHABLE, Check.UNREACHABLE, Check.SLOW_TURNS), false, false);
        assertEquals(CheckBadges.Glyph.UNREACHABLE, two.glyph);
        assertEquals(CheckStatus.ERROR, two.severity);
        assertEquals(2, two.count);
    }

    @Test
    public void anOverlapMarkOrYMinusOneRaisesAnInfoBadgeToAWarning() {
        CheckBadges.Badge marked = CheckBadges.badgeOf(findings(CheckStatus.INFO, Check.LONG_SEGMENTS, Check.LONG_SEGMENTS), true, false);
        assertEquals(CheckStatus.WARNING, marked.severity);
        assertEquals(CheckBadges.Glyph.OVERLAP, marked.glyph);
        CheckBadges.Badge minusOne = CheckBadges.badgeOf(findings(CheckStatus.INFO, Check.LONG_SEGMENTS, Check.LONG_SEGMENTS), false, true);
        assertEquals(CheckStatus.WARNING, minusOne.severity);
        assertEquals(CheckBadges.Glyph.HEIGHTS, minusOne.glyph);
        CheckBadges.Badge error = CheckBadges.badgeOf(findings(CheckStatus.ERROR, Check.BOUNDS, Check.BOUNDS), true, true);
        assertEquals(CheckBadges.Glyph.OUT_OF_MAP, error.glyph);
        assertEquals(CheckStatus.ERROR, error.severity);
    }

    @Test
    public void aScanOverlapMarkWithoutFindingsStillGetsTheOverlapBadge() {
        // nodes made since the last checks (applied curves) have no findings yet: the mark keeps its K4 badge
        CheckBadges.Badge marked = CheckBadges.badgeOf(null, true, false);
        assertNotNull(marked);
        assertEquals(CheckBadges.Glyph.OVERLAP, marked.glyph);
        assertEquals(CheckStatus.WARNING, marked.severity);
        assertEquals(1, marked.count);
    }

    @Test
    public void aYMinusOneNodeWithoutFindingsStillGetsTheHeightBadge() {
        CheckBadges.Badge minusOne = CheckBadges.badgeOf(null, false, true);
        assertNotNull(minusOne);
        assertEquals(CheckBadges.Glyph.HEIGHTS, minusOne.glyph);
        assertEquals(CheckStatus.WARNING, minusOne.severity);
        assertEquals(1, minusOne.count);
    }

    @Test
    public void theDiscSitsAtTheUpperRightOfTheNodeWithoutCoveringIt() {
        for (double r : new double[]{1, 3, 5.5, 12, 30}) {
            Point2D c = CheckBadges.centre(100, 200, r);
            assertTrue("right of the node", c.getX() > 100);
            assertTrue("above the node", c.getY() < 200);
            assertEquals("diagonal", c.getX() - 100, 200 - c.getY(), 1e-9);
            double d = c.distance(100, 200);
            assertTrue("does not cover the node at radius " + r, d >= r + CheckBadges.DISC / 2.0);
            assertTrue("stays attached to the node at radius " + r, d <= r + CheckBadges.DISC / 2.0 + 2);
        }
    }

    @Test
    public void theBadgeImageIsTheDiscInTheSeverityColour() {
        BufferedImage img = CheckBadges.image(new CheckBadges.Badge(CheckBadges.Glyph.DEAD_END, CheckStatus.ERROR, 1), false);
        assertEquals(CheckBadges.IMAGE, img.getWidth());
        assertEquals(CheckBadges.IMAGE, img.getHeight());
        int m = CheckBadges.IMAGE / 2;
        // inside the disc, left of the glyph's stem, below its bar
        assertTrue(near(CheckBadges.ERROR, img.getRGB(m - 6, m + 4), 12));
        // the disc's own size: transparent just outside its 18 px
        assertEquals(0, new Color(img.getRGB(m - CheckBadges.DISC / 2 - 2, m), true).getAlpha());
        // one finding: no count pip
        assertEquals(0, new Color(img.getRGB(CheckBadges.IMAGE - 2, 2), true).getAlpha());
    }

    @Test
    public void severalFindingsAddAWhiteCountPip() {
        BufferedImage img = CheckBadges.image(new CheckBadges.Badge(CheckBadges.Glyph.UNREACHABLE, CheckStatus.ERROR, 2), false);
        Point pip = CheckBadges.pipCentre();
        // the pip's rim is white (its middle holds the digit)
        assertTrue(near(Color.WHITE, img.getRGB(pip.x - 4, pip.y), 30));
    }

    @Test
    public void theWarningGlyphIsDarkSoItReadsOnTheYellowDisc() {
        assertEquals(Color.WHITE, CheckBadges.inkOn(CheckStatus.ERROR));
        assertEquals(Color.WHITE, CheckBadges.inkOn(CheckStatus.INFO));
        Color ink = CheckBadges.inkOn(CheckStatus.WARNING);
        double l = (0.299 * ink.getRed() + 0.587 * ink.getGreen() + 0.114 * ink.getBlue()) / 255;
        assertTrue(l < 0.2);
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

    @Test
    public void aStaleBadgeImageIsGrey() {
        BufferedImage img = CheckBadges.image(new CheckBadges.Badge(CheckBadges.Glyph.DEAD_END, CheckStatus.ERROR, 1), true);
        int m = CheckBadges.IMAGE / 2;
        Color c = new Color(img.getRGB(m - 6, m + 4), true);
        assertEquals(c.getRed(), c.getGreen());
        assertEquals(c.getGreen(), c.getBlue());
        assertTrue(c.getAlpha() < 255);
    }

    @Test
    public void drawPutsTheDiscAtTheUpperRightOfAnyNode() {
        // for callers that draw straight away, like the Link tool's preview
        BufferedImage img = new BufferedImage(80, 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        CheckBadges.draw(g, 30, 50, 5.5, CheckBadges.Glyph.SHARP_TURN, CheckStatus.INFO, 1, false);
        g.dispose();
        Point2D c = CheckBadges.centre(30, 50, 5.5);
        // left part of the disc, clear of the V
        assertTrue(near(CheckBadges.INFO, img.getRGB((int) Math.round(c.getX()) - 6, (int) Math.round(c.getY())), 12));
        assertEquals("the node itself is not covered", 0, new Color(img.getRGB(30, 50), true).getAlpha());
    }

    @Test
    public void theBadgeOfTheNodeInTheHoverBoxStepsAside() {
        // its findings are in the box, with their icons: the badge would only cover the map
        NodeFindings f = findings(Check.DEAD_ENDS);
        assertNotNull(CheckBadges.mapBadge(f, false, false, false));
        assertNull(CheckBadges.mapBadge(f, false, false, true));
        assertNull("the overlap mark too", CheckBadges.mapBadge(null, true, false, true));
    }
}
