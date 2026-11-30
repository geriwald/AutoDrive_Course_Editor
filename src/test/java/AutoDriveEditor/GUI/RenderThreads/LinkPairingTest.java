package AutoDriveEditor.GUI.RenderThreads;

import org.junit.Test;

import java.awt.*;
import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class LinkPairingTest {

    private static ConnectionDrawThread.ConnectionDrawList link(Point2D a, Point2D b, boolean dual) {
        return new ConnectionDrawThread.ConnectionDrawList(a, b, Color.GREEN, dual, false, false);
    }

    private final Point2D a = new Point2D.Double(0, 0), b = new Point2D.Double(100, 0), c = new Point2D.Double(0, 100);

    @Test
    public void aOneWayLinkWithAnotherOneWayBackIsPaired() {
        List<ConnectionDrawThread.ConnectionDrawList> links = Arrays.asList(link(a, b, false), link(b, a, false), link(a, c, false));
        assertArrayEquals(new boolean[]{true, true, false}, ConnectionDrawThread.pairedLinks(links));
    }

    @Test
    public void dualLinksAreNeverPaired() {
        List<ConnectionDrawThread.ConnectionDrawList> links = Arrays.asList(link(a, b, true), link(b, a, true));
        assertArrayEquals(new boolean[]{false, false}, ConnectionDrawThread.pairedLinks(links));
    }

    @Test
    public void aLoneLinkIsNotPaired() {
        assertArrayEquals(new boolean[]{false}, ConnectionDrawThread.pairedLinks(Arrays.asList(link(a, b, false))));
    }
}
