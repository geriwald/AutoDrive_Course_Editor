package AutoDriveEditor.GUI.Buttons.Toolbar.Alignment;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class GroundHeightTest {

    private static MapNode node(int id, double y) { return new MapNode(id, id * 10, y, 0, MapNode.NODE_FLAG_REGULAR, false); }

    @Test
    public void everySelectedNodeTakesTheTerrainHeight() {
        MapNode a = node(1, 120), b = node(2, -1), c = node(3, 80);
        List<GroundHeight.Change> changes = GroundHeight.apply(Arrays.asList(a, b, c), (x, z) -> 100 + x);
        assertEquals(110, a.y, 1e-9);
        assertEquals(120, b.y, 1e-9);
        assertEquals(130, c.y, 1e-9);
        assertEquals(3, changes.size());
    }

    @Test
    public void nodesAlreadyOnTheGroundAreNotChanges() {
        MapNode a = node(1, 110);
        assertTrue(GroundHeight.apply(Arrays.asList(a), (x, z) -> 110).isEmpty());
    }

    @Test
    public void withoutAHeightmapNothingMoves() {
        MapNode a = node(1, 50);
        assertTrue(GroundHeight.apply(Arrays.asList(a), (x, z) -> -1).isEmpty());
        assertEquals(50, a.y, 1e-9);
    }

    @Test
    public void undoAndRedoPutTheHeightsBack() {
        MapNode a = node(1, 50), b = node(2, 60);
        GroundHeight.Changer changer = new GroundHeight.Changer(GroundHeight.apply(Arrays.asList(a, b), (x, z) -> 100), false);
        changer.applyOldHeights();
        assertEquals(50, a.y, 1e-9);
        assertEquals(60, b.y, 1e-9);
        changer.applyNewHeights();
        assertEquals(100, a.y, 1e-9);
        assertEquals(Arrays.asList(a, b), changer.getChangedNodes());
    }
}
