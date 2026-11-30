package AutoDriveEditor.GUI.Menus.ScanMenu;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static AutoDriveEditor.GUI.Menus.ScanMenu.FixNodesHeightMenu.BELOW_TERRAIN_THRESHOLD;
import static AutoDriveEditor.GUI.Menus.ScanMenu.FixNodesHeightMenu.isNodeHeightInvalid;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FixNodesHeightMenuTest {

    private static final double TERRAIN = 31.642;

    @Test
    public void thresholdIsTwoMetres() {
        assertEquals(2.0, BELOW_TERRAIN_THRESHOLD, 0.0);
    }

    @Test
    public void legacyMinusOneIsStillFixed() {
        assertTrue(isNodeHeightInvalid(-1, TERRAIN));
    }

    @Test
    public void zeroAndNegativeHeightsAreFixed() {
        assertTrue(isNodeHeightInvalid(0, TERRAIN));
        assertTrue(isNodeHeightInvalid(-5.5, TERRAIN));
    }

    @Test
    public void nonFiniteHeightsAreFixed() {
        assertTrue(isNodeHeightInvalid(Double.NaN, TERRAIN));
        assertTrue(isNodeHeightInvalid(Double.POSITIVE_INFINITY, TERRAIN));
        assertTrue(isNodeHeightInvalid(Double.NEGATIVE_INFINITY, TERRAIN));
    }

    @Test
    public void nodesWellBelowTheTerrainAreFixed() {
        assertTrue(isNodeHeightInvalid(TERRAIN - 2.5, TERRAIN));
        assertTrue(isNodeHeightInvalid(5, TERRAIN));
    }

    @Test
    public void nodesWithinTheThresholdAreLeftAlone() {
        assertFalse(isNodeHeightInvalid(TERRAIN, TERRAIN));
        assertFalse(isNodeHeightInvalid(TERRAIN - 1.9, TERRAIN));
        assertFalse(isNodeHeightInvalid(TERRAIN - 2.0, TERRAIN));
    }

    @Test
    public void nodesAboveTheTerrainAreLeftAlone() {
        // bridges and anything else built above the ground
        assertFalse(isNodeHeightInvalid(TERRAIN + 12, TERRAIN));
    }

    @Test
    public void nothingIsFixedWithoutAUsableHeightmapValue() {
        // getYValueFromHeightMap() returns -1 when no heightmap is loaded
        assertFalse(isNodeHeightInvalid(0, -1));
        assertFalse(isNodeHeightInvalid(-1, -1));
        assertFalse(isNodeHeightInvalid(0, Double.NaN));
    }

    @Test
    public void fixNodesReturnsOneChangePerFixedNodeAndUndoRestores() {
        MapNode bad = new MapNode(1, 0, -1, 0, 0, false);
        MapNode good = new MapNode(2, 0, TERRAIN, 0, 0, false);
        List<FixNodesHeightMenu.NodeHeightChange> changes =
                FixNodesHeightMenu.fixNodes(Arrays.asList(bad, good), (x, z) -> TERRAIN);
        assertEquals(1, changes.size());
        assertEquals(TERRAIN, bad.y, 0.0);
        FixNodesHeightMenu.HeightFixChanger changer = new FixNodesHeightMenu.HeightFixChanger(changes, false);
        changer.applyOldHeights();
        assertEquals(-1, bad.y, 0.0);
        changer.applyNewHeights();
        assertEquals(TERRAIN, bad.y, 0.0);
    }
}
