package AutoDriveEditor.GUI.Labels;

import AutoDriveEditor.GUI.Labels.MapLabelRenderer.HoverRow;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.Segment;
import org.junit.Test;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

/** A hover box row can start with an icon at the text height, drawn where the text would start. */
public class HoverBoxIconTest {

    private static final Color MARK = new Color(0x12, 0xe0, 0x34);

    private static BufferedImage square(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(MARK);
        g.fillRect(0, 0, size, size);
        g.dispose();
        return img;
    }

    @Test
    public void aRowIconIsDrawnAtTheStartOfItsRowAtTheTextHeight() {
        BufferedImage canvas = new BufferedImage(400, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        int[] asked = new int[1];
        HoverRow id = new HoverRow(true, null, Segment.strong("Node ID 14014"));
        HoverRow finding = new HoverRow(true, null, size -> { asked[0] = size; return square(size); },
                Segment.muted("Dead end:"), Segment.strong("no way on"));
        MapLabelRenderer.drawHoverBox(g, Arrays.asList(id, finding), 200, 100, 5, 400, 200, Collections.emptyList());
        FontMetrics fm = g.getFontMetrics();
        g.dispose();

        assertEquals(fm.getAscent() + fm.getDescent() - 2, asked[0]);
        int minX = Integer.MAX_VALUE, maxX = -1, minY = Integer.MAX_VALUE, maxY = -1;
        for (int y = 0; y < canvas.getHeight(); y++)
            for (int x = 0; x < canvas.getWidth(); x++)
                if ((canvas.getRGB(x, y) & 0xffffff) == (MARK.getRGB() & 0xffffff)) {
                    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                }
        assertTrue("the icon is drawn", maxX >= 0);
        assertEquals(asked[0], maxX - minX + 1);
        assertEquals(asked[0], maxY - minY + 1);
        // no stripe between the card edge and the icon: the icon starts the row, where the text of the row above starts
        for (int y = minY; y <= maxY; y++)
            for (int x = minX - 3; x < minX; x++) assertEquals(0xff, (canvas.getRGB(x, y) >> 16) & 0xff, 30);
    }

    @Test
    public void aParkDestinationHeaderRowStartsWithTheParkingBadge() {
        assertNotNull(new HoverRow(true, null, true, Segment.strong("Garage 1")).icon);
        assertNull(new HoverRow(true, null, false, Segment.strong("Garage 1")).icon);
    }

    @Test
    public void aWideIconKeepsItsWidthAndPushesTheTextAlong() {
        BufferedImage canvas = new BufferedImage(400, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        HoverRow type = new HoverRow(true, null, size -> {
            BufferedImage img = new BufferedImage(size * 2, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D ig = img.createGraphics();
            ig.setColor(MARK);
            ig.fillRect(0, 0, size * 2, size);
            ig.dispose();
            return img;
        }, Segment.strong("Main node"));
        MapLabelRenderer.drawHoverBox(g, Arrays.asList(type), 200, 100, 5, 400, 200, Collections.emptyList());
        FontMetrics fm = g.getFontMetrics();
        g.dispose();
        int size = fm.getAscent() + fm.getDescent() - 2, minX = Integer.MAX_VALUE, maxX = -1;
        for (int y = 0; y < canvas.getHeight(); y++)
            for (int x = 0; x < canvas.getWidth(); x++)
                if ((canvas.getRGB(x, y) & 0xffffff) == (MARK.getRGB() & 0xffffff)) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                }
        assertEquals(2 * size, maxX - minX + 1);
    }

    /** The figure drawn under these rows: its painted bounds, the size it was given and the card's inner edges. */
    private static int[] drawFigure(String rowText) {
        BufferedImage canvas = new BufferedImage(600, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        HoverRow row = new HoverRow(true, null, Segment.strong(rowText));
        int[] given = new int[2];
        MapLabelRenderer.HoverFigure figure = new MapLabelRenderer.HoverFigure(120, w -> Math.max(80, (int) Math.round(w * 0.6)), (fg, w, h) -> {
            given[0] = w;
            given[1] = h;
            fg.setColor(MARK);
            fg.fillRect(0, 0, w, h);
        });
        MapLabelRenderer.drawHoverBox(g, Arrays.asList(row), figure, 100, 150, 5, 600, 400, Collections.emptyList());
        g.dispose();
        int minX = Integer.MAX_VALUE, maxX = -1, minY = Integer.MAX_VALUE, maxY = -1, textBottom = -1;
        for (int y = 0; y < canvas.getHeight(); y++)
            for (int x = 0; x < canvas.getWidth(); x++) {
                int rgb = canvas.getRGB(x, y);
                if ((rgb & 0xffffff) == (MARK.getRGB() & 0xffffff)) {
                    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                } else if ((rgb >>> 24) > 200 && ((rgb >> 16) & 0xff) < 80) textBottom = Math.max(textBottom, y);
            }
        // the card's own left and right edges on the figure's middle line: its opaque border
        int mid = (minY + maxY) / 2, cardLeft = -1, cardRight = -1;
        for (int x = 0; x < canvas.getWidth(); x++) {
            if ((canvas.getRGB(x, mid) >>> 24) > 150) {
                if (cardLeft < 0) cardLeft = x;
                cardRight = x;
            }
        }
        return new int[]{minX, maxX, minY, maxY, textBottom, given[0], given[1], cardLeft, cardRight};
    }

    @Test
    public void aFigureSpansTheBoxsInnerWidthUnderTheRows() {
        int[] r = drawFigure("Island: disconnected from the main network and a long text");
        int width = r[1] - r[0] + 1, height = r[3] - r[2] + 1;
        assertEquals("painted at the size it was given", r[5], width);
        assertEquals(r[6], height);
        assertTrue("wider than its minimum when the rows are", width > 120);
        // the inner width of the card: its padding on each side, like the text
        assertEquals(r[0] - r[7], r[8] - r[1]);
        assertEquals(MapLabelLayout.CHIP_PAD_X, r[0] - r[7], 1.0);
        assertEquals("height from the width", Math.max(80, Math.round(width * 0.6)), height);
        assertTrue("the figure is under the text", r[2] > r[4]);
    }

    @Test
    public void aNarrowBoxGrowsToTheFiguresMinimumWidth() {
        int[] r = drawFigure("ID: 7");
        assertEquals(120, r[1] - r[0] + 1);
        assertEquals(80, r[3] - r[2] + 1);
    }
}
