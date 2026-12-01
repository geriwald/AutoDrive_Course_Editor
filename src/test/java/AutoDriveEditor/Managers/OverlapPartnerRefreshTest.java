package AutoDriveEditor.Managers;

import AutoDriveEditor.GUI.Checks.CheckBadges;
import AutoDriveEditor.GUI.Checks.CheckStatus;
import AutoDriveEditor.GUI.Checks.NetworkChecks;
import AutoDriveEditor.GUI.Checks.NetworkSnapshot;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedList;

import static AutoDriveEditor.RoadNetwork.MapNode.NodeWarning.NODE_WARNING_OVERLAP;
import static org.junit.Assert.*;

/**
 * Editing one node of an overlapping pair refreshes the overlap mark of its partner too: the
 * mark is what raises the overlap badge on the map, so a partner left marked keeps a badge the
 * checks no longer back.
 */
public class OverlapPartnerRefreshTest {

    private static final double DISTANCE = 0.1;
    private double savedDistance;
    private MapNode a, b, far;

    @Before
    public void pair() {
        savedDistance = EditorXML.overlapScanDistance;
        EditorXML.overlapScanDistance = DISTANCE;
        a = new MapNode(1, 0, 50, 0, 0, false);
        b = new MapNode(2, 0.05, 50, 0, 0, false);
        far = new MapNode(3, 100, 50, 0, 0, false);
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(a, b, far));
        ScanManager.markOverlappingNodes(RoadMap.networkNodesList, DISTANCE);
        assertTrue(marked(a) && marked(b));
    }

    @After
    public void clear() {
        RoadMap.networkNodesList = null;
        EditorXML.overlapScanDistance = savedDistance;
    }

    private static boolean marked(MapNode n) {
        return n.hasWarning() && n.getWarningType() == NODE_WARNING_OVERLAP;
    }

    /** The badge the map draws from the scan mark alone, as on a node the checks do not flag. */
    private static boolean overlapBadge(MapNode n) {
        CheckBadges.Badge badge = CheckBadges.badgeOf(null, marked(n), false);
        return badge != null && badge.glyph == CheckBadges.Glyph.OVERLAP;
    }

    private static boolean checksFlag(MapNode n) {
        return NetworkChecks.overlaps(NetworkSnapshot.of(RoadMap.networkNodesList), DISTANCE).nodes != null
                && NetworkChecks.overlaps(NetworkSnapshot.of(RoadMap.networkNodesList), DISTANCE).nodes.contains(n);
    }

    @Test
    public void movingOneNodeAwayClearsBothNodesOfThePair() {
        a.x = 5;
        ScanManager.checkAreaForNodeOverlap(a); // what a finished drag and its undo/redo call
        assertFalse(overlapBadge(a));
        assertFalse("the partner keeps no overlap mark", overlapBadge(b));
        assertTrue(b.getWarningNodes().isEmpty());
        assertFalse(checksFlag(a) || checksFlag(b));
    }

    @Test
    public void movingItBackMarksBothNodesAgain() {
        a.x = 5;
        ScanManager.checkAreaForNodeOverlap(a);
        a.x = 0;
        ScanManager.checkAreaForNodeOverlap(a);
        assertTrue(overlapBadge(a) && overlapBadge(b));
        assertEquals(Arrays.asList(b), a.getWarningNodes());
        assertEquals(Arrays.asList(a), b.getWarningNodes());
        assertTrue(checksFlag(a) && checksFlag(b));
    }

    @Test
    public void theWidgetMovePathClearsThePartnerToo() {
        a.x = 5;
        ScanManager.checkNodeOverlap(a);
        assertFalse(overlapBadge(a) || overlapBadge(b));
    }

    @Test
    public void movingThePartnerWithoutAMarkOfItsOwnClearsTheOther() {
        // the moved node lost its own mark somehow (a scan of a subset, an old file): its partner still lists it
        a.clearWarningNodes();
        a.x = 5;
        ScanManager.checkAreaForNodeOverlap(a);
        assertFalse(overlapBadge(b));
    }

    @Test
    public void aPartnerThatStillOverlapsAnotherNodeKeepsItsMark() {
        MapNode c = new MapNode(4, 0.1, 50, 0, 0, false);
        RoadMap.networkNodesList.add(c);
        ScanManager.markOverlappingNodes(RoadMap.networkNodesList, DISTANCE);
        a.x = 5;
        ScanManager.checkAreaForNodeOverlap(a);
        assertFalse(overlapBadge(a));
        assertTrue(overlapBadge(b) && overlapBadge(c));
        assertEquals(Arrays.asList(c), b.getWarningNodes());
    }

    @Test
    public void nodesJustBeyondTheDistanceAreNotMarked() {
        // the checks and the network scan measure the distance in 3D: the marks agree with them
        a.x = 0.12;
        b.x = 0;
        ScanManager.checkAreaForNodeOverlap(a);
        assertFalse(checksFlag(a));
        assertFalse(overlapBadge(a) || overlapBadge(b));
    }

    @Test
    public void deletingOneNodeOfThePairClearsTheOtherAndUndoRestoresBoth() {
        RoadMap.removeMapNode(a);
        assertFalse(overlapBadge(b));
        // undo: the node goes back in its place and is checked again
        RoadMap.networkNodesList.add(0, a);
        a.id = 1;
        b.id = 2;
        ScanManager.checkAreaForNodeOverlap(a);
        assertTrue(overlapBadge(a) && overlapBadge(b));
        assertTrue(checksFlag(a) && checksFlag(b));
    }

    @Test
    public void theCheckResultIsAWarningOnlyWhileThePairOverlaps() {
        assertEquals(CheckStatus.WARNING, NetworkChecks.overlaps(NetworkSnapshot.of(RoadMap.networkNodesList), DISTANCE).status);
        a.x = 5;
        ScanManager.checkAreaForNodeOverlap(a);
        assertEquals(CheckStatus.OK, NetworkChecks.overlaps(NetworkSnapshot.of(RoadMap.networkNodesList), DISTANCE).status);
    }
}
