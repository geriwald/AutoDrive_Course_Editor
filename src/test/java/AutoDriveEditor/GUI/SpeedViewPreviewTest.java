package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.Speed.SpeedView;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

/** With the speed view on, the preview nodes of pending paths take their speed colour, not the node type colour. */
public class SpeedViewPreviewTest {

    private boolean saved;
    private float size;

    @Before
    public void save() {
        saved = EditorXML.bSpeedView;
        size = MapPanel.nodeSizeScaled;
        MapPanel.nodeSizeScaled = 11;
        MapPanel.nodeSizeScaledHalf = 5.5f;
    }

    @After
    public void restore() {
        EditorXML.bSpeedView = saved;
        MapPanel.nodeSizeScaled = size;
        MapPanel.nodeSizeScaledHalf = size / 2;
    }

    // a chain with a 90 degree corner at its middle node, in screen positions
    private static final List<Point2D> CHAIN = Arrays.asList(new Point2D.Double(20, 60), new Point2D.Double(60, 60), new Point2D.Double(60, 20));
    private static final double[] TURNS = {0, 90, 0};

    private static Color centreOfMiddleNode(boolean speedView) {
        EditorXML.bSpeedView = speedView;
        BufferedImage img = new BufferedImage(80, 80, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        LinkButton.drawPreviewChain(g, CHAIN, LinkType.ONE_WAY, MapNode.NODE_FLAG_REGULAR, TURNS);
        g.dispose();
        return new Color(img.getRGB(60, 60));
    }

    @Test
    public void theCornerNodeIsDrawnInItsSpeedColour() {
        assertEquals(SpeedView.colourOf(new NodeSpeed(90)), centreOfMiddleNode(true));
    }

    @Test
    public void withTheViewOffItKeepsTheNodeTypeColour() {
        assertEquals(EditorXML.colourNodeRegular, centreOfMiddleNode(false));
    }

    @Test
    public void theEndsShowTheirSpeedToo() {
        EditorXML.bSpeedView = true;
        BufferedImage img = new BufferedImage(80, 80, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        LinkButton.drawPreviewChain(g, CHAIN, LinkType.ONE_WAY, MapNode.NODE_FLAG_REGULAR, new double[]{90, 0, 0});
        g.dispose();
        assertEquals(SpeedView.colourOf(new NodeSpeed(90)), new Color(img.getRGB(20, 60)));
        assertEquals(SpeedView.colourOf(new NodeSpeed(0)), new Color(img.getRGB(60, 20)));
    }
}
