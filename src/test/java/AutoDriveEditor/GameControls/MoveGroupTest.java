package AutoDriveEditor.GameControls;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class MoveGroupTest {

    @Test
    public void aNodeOutsideTheSelectionMovesAlone() {
        assertEquals(List.of("A"), MoveGroup.nodesToMove("A", List.of("B", "C")));
        assertEquals(List.of("A"), MoveGroup.nodesToMove("A", List.of()));
    }

    @Test
    public void aSelectedNodeMovesTheWholeSelectionGrabbedNodeFirst() {
        assertEquals(List.of("B", "A", "C"), MoveGroup.nodesToMove("B", List.of("A", "B", "C")));
    }

    // Q16 (a): Ctrl held during the right drag locks the move to the axis of the larger movement
    @Test
    public void anAxisLockKeepsTheAxisOfTheLargerMovement() {
        assertArrayEquals(new double[]{30, 5}, MoveGroup.lockAxis(10, 5, 30, 9), 1e-9);
        assertArrayEquals(new double[]{10, -20}, MoveGroup.lockAxis(10, 5, 12, -20), 1e-9);
    }

    // Q16 (b): with Snap to grid on, the grabbed node lands on the grid
    @Test
    public void theGrabbedNodeSnapsToTheGrid() {
        assertArrayEquals(new double[]{20, -10}, MoveGroup.gridSnap(21.2, -11.7, 4, 5), 1e-9);
    }

    // the bounds clamp of the former move widget: no node of the group leaves the map
    @Test
    public void theMoveStopsAtTheMapEdgeForTheWholeGroup() {
        double[][] starts = {{0, 0}, {900, 0}};
        assertArrayEquals("the far node hits the edge first", new double[]{124, 10}, MoveGroup.clampOffset(starts, 300, 10, 1024, 1024), 1e-9);
        assertArrayEquals(new double[]{-1024, 0}, MoveGroup.clampOffset(new double[][]{{0, 0}}, -5000, 0, 1024, 1024), 1e-9);
        assertArrayEquals(new double[]{50, 60}, MoveGroup.clampOffset(starts, 50, 60, 1024, 1024), 1e-9);
    }
}
