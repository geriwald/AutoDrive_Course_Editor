package AutoDriveEditor.Managers;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class OverlapScanDistanceTest {

    private static List<MapNode> twoNodes(double gap) {
        return Arrays.asList(new MapNode(1, 0, 50, 0, 0, false), new MapNode(2, gap, 50, 0, 0, false));
    }

    @Test
    public void theScanUsesTheGivenDistance() {
        List<MapNode> nodes = twoNodes(0.4);
        assertEquals(0, ScanManager.markOverlappingNodes(nodes, 0.1));
        assertEquals(2, ScanManager.markOverlappingNodes(nodes, 0.5));
        assertTrue(nodes.get(0).hasWarning());
        assertEquals(nodes.get(1), nodes.get(0).getWarningNodes().get(0));
    }

    @Test
    public void aSmallerDistanceClearsEarlierWarnings() {
        List<MapNode> nodes = twoNodes(0.08);
        assertEquals(2, ScanManager.markOverlappingNodes(nodes, 0.1));
        assertEquals(0, ScanManager.markOverlappingNodes(nodes, 0.05));
        assertFalse(nodes.get(0).hasWarning());
    }
}
