package AutoDriveEditor.GameControls;

import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.assertEquals;

public class AdeGameGraphChangerNodesTest {

    private final MapNode a = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
    private final MapNode b = new MapNode(2, 5, 0, 5, MapNode.NODE_FLAG_REGULAR, false);

    @Test
    public void aConnectionChangeReportsItsNodes() {
        assertEquals(Arrays.asList(a, b), new ArrayList<>(new AdeGameGraph.ConnectionStateChanger(List.of(a, b)).getChangedNodes()));
    }

    @Test
    public void aMoveReportsItsNode() {
        assertEquals(List.of(a), new ArrayList<>(new AdeGameGraph.MoveChanger(a, 1, 1, 1).getChangedNodes()));
    }

    @Test
    public void aCompositeReportsTheNodesOfEveryStep() {
        ChangeManager.Changeable added = new ChangeManager.Changeable() {
            public void undo() {}
            public void redo() {}
            public Collection<MapNode> getChangedNodes() { return List.of(b); }
            public Collection<MapNode> getNeighbourNodes() { return List.of(a); }
        };
        AdeGameGraph.CompositeChanger composite = new AdeGameGraph.CompositeChanger(added, new AdeGameGraph.ConnectionStateChanger(List.of(a, b)));
        assertEquals(new HashSet<>(List.of(a, b)), new HashSet<>(composite.getChangedNodes()));
        assertEquals(new HashSet<>(List.of(a)), new HashSet<>(composite.getNeighbourNodes()));
    }
}
