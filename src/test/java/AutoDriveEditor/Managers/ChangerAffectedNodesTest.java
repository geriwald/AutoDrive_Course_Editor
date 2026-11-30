package AutoDriveEditor.Managers;

import AutoDriveEditor.Classes.LinearLine.LinearLineChanger;
import AutoDriveEditor.Classes.SnapShot;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton.AddNodeChanger;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton.InsertNodeChanger;
import AutoDriveEditor.GUI.Buttons.AlignBaseButton.AlignmentChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Markers.AddMarkerButton.MarkerAddChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Markers.DeleteMarkerButton.MarkerRemoveChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Markers.EditMarkerButton.MarkerEditChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeleteNodeButton.DeleteNodeChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ConnectionCutter;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ConnectionTypeCycler;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.CutLinkButton.CutLinkChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.CycleConnectionTypeButton.CycleConnectionChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.FlipDirectionButton.FlipConnectionChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.RotationButton.RotateNodeChanger;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SwapNodePriorityButton.NodePriorityChanger;
import AutoDriveEditor.Managers.CopyPasteManager.CutNodesChanger;
import AutoDriveEditor.Managers.CopyPasteManager.PasteSelectionChanger;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.Before;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.*;

import static AutoDriveEditor.Classes.SnapShot.SnapShotType.CONNECTION_ONLY;
import static org.junit.Assert.*;

/** Each change reports the nodes it touched, so undo and redo can select them. */
public class ChangerAffectedNodesTest {

    private MapNode a, b, c, d;

    @Before
    public void setUp() {
        a = node(1); b = node(2); c = node(3); d = node(4);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(a, b, c, d));
        // a -> b -> c, d unconnected
        MapNode.addConnection(new Connection(a, b, Connection.ConnectionType.REGULAR));
        MapNode.addConnection(new Connection(b, c, Connection.ConnectionType.REGULAR));
    }

    private static MapNode node(int id) {
        return new MapNode(id, id * 10, 0, id * 10, MapNode.NODE_FLAG_REGULAR, false);
    }

    private static Set<MapNode> set(Collection<MapNode> nodes) { return new HashSet<>(nodes); }

    private static Set<MapNode> set(MapNode... nodes) { return new HashSet<>(Arrays.asList(nodes)); }

    @Test
    public void snapShotKnowsTheNodesConnectedToItsNodes() {
        SnapShot snapShot = new SnapShot(b);
        assertEquals(set(a, c), set(snapShot.getConnectedNodes()));
    }

    @Test
    public void addedNodeIsChangedAndItsLinkIsNeighbour() {
        AddNodeChanger changer = new AddNodeChanger(c);
        assertEquals(set(c), set(changer.getChangedNodes()));
        assertEquals(set(b), set(changer.getNeighbourNodes()));
    }

    @Test
    public void nodeInsertedOnAConnectionIsChangedAndTheConnectionEndsAreNeighbours() {
        MapNode n = node(5);
        RoadMap.networkNodesList.add(n);
        AddNodeChanger addNode = new AddNodeChanger(n);
        InsertNodeChanger changer = new InsertNodeChanger(addNode, ConnectionSplitter.split(a, b, n));
        assertEquals(set(n), set(changer.getChangedNodes()));
        assertEquals(set(a, b), set(changer.getNeighbourNodes()));
    }

    @Test
    public void deletedNodesAreChangedAndTheirLinksAreNeighbours() {
        DeleteNodeChanger changer = new DeleteNodeChanger(new SnapShot(b));
        assertEquals(set(b), set(changer.getChangedNodes()));
        assertEquals(set(a, c), set(changer.getNeighbourNodes()));
    }

    @Test
    public void cutNodesAreChangedAndTheirLinksAreNeighbours() {
        CutNodesChanger changer = new CutNodesChanger(new SnapShot(b));
        assertEquals(set(b), set(changer.getChangedNodes()));
        assertEquals(set(a, c), set(changer.getNeighbourNodes()));
    }

    @Test
    public void pastedNodesAreChanged() {
        PasteSelectionChanger changer = new PasteSelectionChanger(new SnapShot(d));
        assertEquals(set(d), set(changer.getChangedNodes()));
    }

    @Test
    public void lineNodesAreChangedAndTheirEndsAreNeighbours() {
        ArrayList<Connection> links = new ArrayList<>(Arrays.asList(
                new Connection(a, b, Connection.ConnectionType.REGULAR), new Connection(b, c, Connection.ConnectionType.REGULAR)));
        LinearLineChanger changer = new LinearLineChanger(new LinkedList<>(Collections.singletonList(b)), links, SnapShot.SnapShotType.MANUAL);
        assertEquals(set(b), set(changer.getChangedNodes()));
        assertEquals(set(a, c), set(changer.getNeighbourNodes()));
    }

    @Test
    public void aConnectionOnlyLineReportsItsTwoEnds() {
        LinearLineChanger changer = new LinearLineChanger(a, b, CONNECTION_ONLY);
        assertTrue(changer.getChangedNodes().isEmpty());
        assertEquals(set(a, b), set(changer.getNeighbourNodes()));
    }

    @Test
    public void alignedNodesAreChanged() {
        AlignmentChanger changer = new AlignmentChanger(new ArrayList<>(Arrays.asList(a, d)), 5, 0, 0);
        assertEquals(set(a, d), set(changer.getChangedNodes()));
    }

    @Test
    public void rotatedNodesAreChanged() {
        RotateNodeChanger changer = new RotateNodeChanger(new ArrayList<>(Arrays.asList(a, b)), new Point2D.Double(), 90, false);
        assertEquals(set(a, b), set(changer.getChangedNodes()));
    }

    @Test
    public void priorityChangedNodesAreChanged() {
        assertEquals(set(a, c), set(new NodePriorityChanger(new ArrayList<>(Arrays.asList(a, c))).getChangedNodes()));
        assertEquals(set(d), set(new NodePriorityChanger(d).getChangedNodes()));
    }

    @Test
    public void flippedConnectionsChangeTheirEnds() {
        ArrayList<Connection> flipped = new ArrayList<>(Collections.singletonList(new Connection(b, c, Connection.ConnectionType.REGULAR)));
        assertEquals(set(b, c), set(new FlipConnectionChanger(flipped).getChangedNodes()));
    }

    @Test
    public void cycledConnectionsChangeTheirEnds() {
        ConnectionTypeCycler.LinkSnapshot links = new ConnectionTypeCycler.LinkSnapshot(Arrays.asList(b, c));
        assertEquals(set(b, c), set(new CycleConnectionChanger(links, links).getChangedNodes()));
    }

    @Test
    public void cutLinksChangeTheirEnds() {
        ConnectionCutter.LinkSnapshot links = new ConnectionCutter.LinkSnapshot(Arrays.asList(a, b));
        assertEquals(set(a, b), set(new CutLinkChanger(links, links).getChangedNodes()));
    }

    @Test
    public void markerChangesChangeTheirNode() {
        assertEquals(set(a), set(new MarkerAddChanger(a, "x", "All").getChangedNodes()));
        assertEquals(set(b), set(new MarkerRemoveChanger(b).getChangedNodes()));
        assertEquals(set(c), set(new MarkerEditChanger(c, "y", "All").getChangedNodes()));
    }
}
