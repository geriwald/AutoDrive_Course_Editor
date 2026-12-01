package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.GUI.Checks.ChecksRunner.Check;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.HoverRow;
import org.junit.Test;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.Assert.*;

/** The check findings in the node hover box: one row per finding, each led by its check's K4 icon, no heading. */
public class FindingRowsTest {

    private static final ResourceBundle EN = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
    private static final int SIZE = 15;

    private static NodeFindings deadEndOnIsland() {
        return new NodeFindings(CheckStatus.ERROR, Check.DEAD_ENDS,
                Arrays.asList(new NodeNote("finding_dead_end"), new NodeNote("finding_island")),
                Arrays.asList(Check.DEAD_ENDS, Check.ISLANDS),
                Arrays.asList(CheckStatus.ERROR, CheckStatus.WARNING));
    }

    private static List<HoverRow> rows(NodeFindings f) {
        return FindingRows.rows(f, EN::getString);
    }

    /** The check's badge icon drawn on its own, at SIZE px, the way the Checks panel draws it. */
    private static BufferedImage expectedIcon(Check check, CheckStatus severity) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        com.formdev.flatlaf.extras.FlatSVGIcon icon = CheckBadges.icon(CheckBadges.glyphOf(check), severity, SIZE);
        g.scale((double) SIZE / icon.getIconWidth(), (double) SIZE / icon.getIconHeight());
        icon.paintIcon(null, g, 0, 0);
        g.dispose();
        return img;
    }

    private static BufferedImage toArgb(Image image) {
        BufferedImage out = new BufferedImage(image.getWidth(null), image.getHeight(null), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return out;
    }

    private static boolean samePixels(BufferedImage a, BufferedImage b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        for (int y = 0; y < a.getHeight(); y++)
            for (int x = 0; x < a.getWidth(); x++)
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
        return true;
    }

    @Test
    public void oneRowPerFindingAndNoChecksHeading() {
        List<HoverRow> rows = rows(deadEndOnIsland());
        assertEquals(2, rows.size());
        for (HoverRow row : rows) assertNotEquals("Checks", row.text().trim());
        assertEquals("Dead end: no way on", rows.get(0).text());
        assertEquals("Island: disconnected from the main network", rows.get(1).text());
    }

    @Test
    public void eachRowStartsWithItsChecksIconNotABar() {
        NodeFindings f = deadEndOnIsland();
        List<HoverRow> rows = rows(f);
        for (int i = 0; i < rows.size(); i++) {
            HoverRow row = rows.get(i);
            assertNull("no severity bar", row.accent());
            Image icon = row.icon(SIZE);
            assertNotNull("row " + i + " has an icon", icon);
            assertTrue("row " + i + " shows the icon of " + f.checks.get(i),
                    samePixels(expectedIcon(f.checks.get(i), f.severities.get(i)), toArgb(icon)));
        }
        assertFalse("each row its own check's icon", samePixels(toArgb(rows.get(0).icon(SIZE)), toArgb(rows.get(1).icon(SIZE))));
    }

    @Test
    public void theFirstRowOpensItsOwnSection() {
        // with the heading gone, a rule still parts the findings from the node ID above them
        List<HoverRow> rows = rows(deadEndOnIsland());
        assertTrue(rows.get(0).header());
        assertFalse(rows.get(1).header());
    }

    @Test
    public void everyFindingReadsNameColonReason() {
        Pattern shape = Pattern.compile("[A-Z][^:]*: [^:]+");
        for (String key : Collections.list(EN.getKeys())) {
            if (!key.startsWith("finding_")) continue;
            String text = EN.getString(key);
            assertTrue(key + " = " + text, shape.matcher(text).matches());
        }
    }

    @Test
    public void theIslandFindingCarriesNoNodeCount() {
        assertFalse(EN.getString("finding_island").contains("%"));
    }
}
