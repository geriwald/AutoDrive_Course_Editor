package AutoDriveEditor.GUI.RenderThreads;

import AutoDriveEditor.GUI.ArrowHead;
import org.junit.Test;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class SelectedLinkDrawOrderTest {

    private static final double NODE = 11, ARROW = 9.5;
    private static final Color LINK = Color.BLUE, SELECTION = Color.WHITE;

    private static BufferedImage draw(List<ConnectionDrawThread.ConnectionDrawList> links) {
        BufferedImage img = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(120, 110, 90));
        g.fillRect(0, 0, 200, 100);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        ConnectionDrawThread.drawLinks(g, links, NODE, ARROW, SELECTION, false, 1f);
        g.dispose();
        return img;
    }

    /** A point inside the arrowhead, on the dark edge of the casing, near the base of its upper wing. */
    private static Point arrowProbe(double sx, double ex, double y) {
        double[] a = ArrowHead.compute(sx, y, ex, y, SelectionHighlight.arrowTipRadius(NODE, true), ARROW, true,
                SelectionHighlight.highlightedArrowHalfWidth(NODE));
        double baseX = (a[2] + a[4]) / 2;
        double probeX = a[0] + (baseX - a[0]) * 0.9;
        double lateral = SelectionHighlight.linkEdgeStroke(NODE) / 2 - 0.3;
        return new Point((int) Math.round(probeX), (int) Math.round(y - lateral));
    }

    private static boolean isLinkColour(int rgb) {
        Color c = new Color(rgb);
        return c.getBlue() > 200 && c.getRed() < 60 && c.getGreen() < 60;
    }

    @Test
    public void bothArrowsOfASelectedDualLinkStayVisibleOverTheCasing() {
        Point2D a = new Point2D.Double(30, 50), b = new Point2D.Double(170, 50);
        BufferedImage img = draw(Arrays.asList(
                new ConnectionDrawThread.ConnectionDrawList(a, b, LINK, true, false, true, true),
                new ConnectionDrawThread.ConnectionDrawList(b, a, LINK, true, false, true, true)));
        Point atB = arrowProbe(30, 170, 50);
        Point atA = arrowProbe(170, 30, 50);
        assertTrue("arrow at the end of the first link", isLinkColour(img.getRGB(atB.x, atB.y)));
        assertTrue("arrow at the end of the second link", isLinkColour(img.getRGB(atA.x, atA.y)));
    }
}
