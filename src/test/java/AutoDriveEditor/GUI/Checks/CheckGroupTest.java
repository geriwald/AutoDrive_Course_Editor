package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class CheckGroupTest {

    private static ChecksRunner.Report report(boolean heightmap, double scale, MapNode... nodes) {
        return ChecksRunner.compute(new ChecksRunner.Inputs(NetworkSnapshot.of(Arrays.asList(nodes)), heightmap, "16-bit grey",
                2049, 2049, scale, 1024, 1024, 0.1, (x, z) -> 50.0));
    }

    @Test
    public void thePanelHasFourGroupsByNeed() {
        assertEquals(Arrays.asList(ChecksRunner.Check.HEIGHTMAP, ChecksRunner.Check.SCALE, ChecksRunner.Check.HEIGHTS), CheckGroup.NODE_HEIGHTS.checks);
        assertEquals(Arrays.asList(ChecksRunner.Check.ISOLATED, ChecksRunner.Check.DEAD_ENDS, ChecksRunner.Check.ISLANDS,
                ChecksRunner.Check.UNREACHABLE, ChecksRunner.Check.LINKS), CheckGroup.CONNECTIVITY.checks);
        assertEquals(Arrays.asList(ChecksRunner.Check.OVERLAPS, ChecksRunner.Check.LONG_SEGMENTS), CheckGroup.GEOMETRY.checks);
        assertEquals(Arrays.asList(ChecksRunner.Check.SLOW_TURNS, ChecksRunner.Check.MEDIUM_TURNS, ChecksRunner.Check.REVERSE_LINKS), CheckGroup.SPEED.checks);
        assertEquals(Arrays.asList(CheckGroup.NODE_HEIGHTS, CheckGroup.CONNECTIVITY, CheckGroup.GEOMETRY, CheckGroup.SPEED, CheckGroup.OUTSIDE_MAP), Arrays.asList(CheckGroup.values()));
        assertEquals(Arrays.asList(ChecksRunner.Check.BOUNDS), CheckGroup.OUTSIDE_MAP.checks);
    }

    @Test
    public void theGroupStatusIsTheWorstOfItsChecks() {
        assertEquals(CheckStatus.OK, CheckGroup.NODE_HEIGHTS.status(report(true, 1, new MapNode(1, 0, 50, 0, 0, false))));
        assertEquals(CheckStatus.WARNING, CheckGroup.NODE_HEIGHTS.status(report(true, 1, new MapNode(1, 0, -1, 0, 0, false))));
        // no heightmap: an error, even though the heights themselves are "not applicable"
        assertEquals(CheckStatus.ERROR, CheckGroup.NODE_HEIGHTS.status(report(false, 1, new MapNode(1, 0, -1, 0, 0, false))));
        assertEquals(CheckStatus.ERROR, CheckGroup.NODE_HEIGHTS.status(report(true, Integer.MAX_VALUE, new MapNode(1, 0, 50, 0, 0, false))));
    }

    @Test
    public void worstOrdersErrorWarningOkNotApplicable() {
        assertEquals(CheckStatus.ERROR, CheckStatus.worst(CheckStatus.OK, CheckStatus.ERROR, CheckStatus.WARNING));
        assertEquals(CheckStatus.WARNING, CheckStatus.worst(CheckStatus.NOT_APPLICABLE, CheckStatus.WARNING));
        assertEquals(CheckStatus.OK, CheckStatus.worst(CheckStatus.NOT_APPLICABLE, CheckStatus.OK));
        assertEquals(CheckStatus.NOT_APPLICABLE, CheckStatus.worst(CheckStatus.NOT_APPLICABLE));
    }

    @Test
    public void theGroupNodesAreThoseOfItsChecks() {
        MapNode buried = new MapNode(1, 0, -1, 0, 0, false), outside = new MapNode(2, 3000, 50, 0, 0, false);
        ChecksRunner.Report r = report(true, 1, buried, outside);
        assertEquals(Arrays.asList(buried), CheckGroup.NODE_HEIGHTS.nodes(r));
        assertEquals(Arrays.asList(outside), CheckGroup.OUTSIDE_MAP.nodes(r));
    }
}
