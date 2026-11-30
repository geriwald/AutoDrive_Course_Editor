package AutoDriveEditor.GUI;

import AutoDriveEditor.GameControls.AdeGameGraph;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.image.BufferedImage;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Left Alt + right click on a node deletes that node's destination (map marker). */
public class GameMarkerGestureTest {

    private RoadMap savedMap;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        AutoDriveEditor.AutoDriveEditor.changeManager.clear();
        // already unsaved: no window title to update in a headless test
        MapPanel.stale = true;
    }

    @After
    public void tearDown() {
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
    }

    @Test
    public void deletesTheDestinationOfTheClickedNodeEvenWhenAnotherNodeOverlapsIt() {
        // overlapping nodes are common on real maps; the other one comes first in the network
        MapNode other = new MapNode(1, 10, 0, 10, MapNode.NODE_FLAG_REGULAR, false);
        MapNode marked = new MapNode(2, 10, 0, 10, MapNode.NODE_FLAG_REGULAR, false);
        marked.createMapMarker("Farm", "All");
        RoadMap.networkNodesList.add(other);
        RoadMap.networkNodesList.add(marked);
        assertTrue(marked.hasMapMarker());

        new AdeGameGraph().deleteMarker(marked);

        assertFalse(marked.hasMapMarker());
    }

    @Test
    public void deletesTheDestinationOfALoneNode() {
        MapNode marked = new MapNode(3, -200, 0, 300, MapNode.NODE_FLAG_REGULAR, false);
        marked.createMapMarker("Silo", "All");
        RoadMap.networkNodesList.add(marked);

        new AdeGameGraph().deleteMarker(marked);

        assertFalse(marked.hasMapMarker());
    }
}
