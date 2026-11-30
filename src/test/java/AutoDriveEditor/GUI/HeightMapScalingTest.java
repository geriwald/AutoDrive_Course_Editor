package AutoDriveEditor.GUI;

import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.LinkedList;

import static org.junit.Assert.assertEquals;

public class HeightMapScalingTest {

    // Grey 100 in an RGB heightmap decodes to ((100 << 8) + 100) / 256 = 100.390625
    private static final double TERRAIN_Y = ((100 << 8) + 100) / 256.0;

    @Before
    public void setUp() {
        System.setProperty("java.awt.headless", "true");
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapImage.heightMapImage = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = MapImage.heightMapImage.createGraphics();
        g.setColor(new Color(100, 100, 100));
        g.fillRect(0, 0, 64, 64);
        g.dispose();
        MapImage.heightMapScale = 1;
        MapPanel.mapScale = 1;
        RoadMap.networkNodesList = new LinkedList<>();
    }

    @After
    public void tearDown() {
        MapImage.pdaImage = null;
        MapImage.heightMapImage = null;
        RoadMap.networkNodesList = null;
    }

    private static void addNode(double y) {
        int id = RoadMap.networkNodesList.size() + 1;
        // set y afterwards, the constructor cannot round NaN or Infinity
        MapNode node = new MapNode(id, 10 * id, 0, -10 * id, 0, false);
        node.y = y;
        RoadMap.networkNodesList.add(node);
    }

    @Test
    public void nodesMatchingTheHeightmapGiveScaleOne() {
        for (int i = 0; i < 5; i++) addNode(TERRAIN_Y);
        assertEquals(1f, MapImage.calculateHeightMapScaling(), 0f);
    }

    @Test
    public void nodeAtZeroDoesNotPoisonTheScale() {
        for (int i = 0; i < 5; i++) addNode(TERRAIN_Y);
        addNode(0);
        assertEquals(1f, MapImage.calculateHeightMapScaling(), 0f);
    }

    @Test
    public void negativeAndNonFiniteNodesAreIgnored() {
        for (int i = 0; i < 5; i++) addNode(TERRAIN_Y);
        addNode(-1);
        addNode(Double.NaN);
        addNode(Double.POSITIVE_INFINITY);
        assertEquals(1f, MapImage.calculateHeightMapScaling(), 0f);
    }

    @Test
    public void onlyInvalidNodesGiveScaleOne() {
        addNode(0);
        addNode(-1);
        assertEquals(1f, MapImage.calculateHeightMapScaling(), 0f);
    }

    @Test
    public void validScaleIsStillDetectedWithZeroNodesPresent() {
        // heightmap / node = 3 gives a ratio of 2 per node, as before the fix
        for (int i = 0; i < 5; i++) addNode(TERRAIN_Y / 3);
        addNode(0);
        assertEquals(2f, MapImage.calculateHeightMapScaling(), 0f);
    }
}
