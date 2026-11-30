package AutoDriveEditor.GameControls;

import org.junit.Test;

import java.util.List;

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
}
