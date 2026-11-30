package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class ChecksRunnerTest {

    private static ChecksRunner.Inputs inputs(boolean heightmap, MapNode... nodes) {
        return new ChecksRunner.Inputs(NetworkSnapshot.of(Arrays.asList(nodes)), heightmap, "16-bit grey", 2049, 2049,
                1, 1024, 1024, 0.1, (x, z) -> 50.0);
    }

    @Test
    public void theReportListsTheFiveChecksInPanelOrder() {
        ChecksRunner.Report report = ChecksRunner.compute(inputs(true, new MapNode(1, 0, 50, 0, 0, false), new MapNode(2, 3000, -1, 0, 0, false)));
        assertEquals(5, report.results.size());
        assertEquals("checks_heightmap_ok", report.get(ChecksRunner.Check.HEIGHTMAP).verdictKey);
        assertEquals(CheckStatus.OK, report.get(ChecksRunner.Check.SCALE).status);
        assertEquals(1, report.get(ChecksRunner.Check.HEIGHTS).nodes.size());
        assertEquals(CheckStatus.OK, report.get(ChecksRunner.Check.OVERLAPS).status);
        assertEquals(1, report.get(ChecksRunner.Check.BOUNDS).nodes.size());
        assertEquals(2, report.nodeCount);
        for (CheckResult r : report.results) assertTrue(r.millis >= 0);
    }

    @Test
    public void withoutHeightmapTheHeightChecksDoNotApply() {
        ChecksRunner.Report report = ChecksRunner.compute(inputs(false, new MapNode(1, 0, -1, 0, 0, false)));
        assertEquals(CheckStatus.ERROR, report.get(ChecksRunner.Check.HEIGHTMAP).status);
        assertEquals(CheckStatus.NOT_APPLICABLE, report.get(ChecksRunner.Check.SCALE).status);
        assertEquals(CheckStatus.NOT_APPLICABLE, report.get(ChecksRunner.Check.HEIGHTS).status);
    }

    @Test
    public void withABrokenScaleTheNodeHeightsAreNotJudged() {
        ChecksRunner.Inputs in = new ChecksRunner.Inputs(NetworkSnapshot.of(Arrays.asList(new MapNode(1, 0, -1, 0, 0, false))), true, "8-bit RGB",
                2048, 2048, Integer.MAX_VALUE, 1024, 1024, 0.1, (x, z) -> 50.0);
        ChecksRunner.Report report = ChecksRunner.compute(in);
        assertEquals(CheckStatus.ERROR, report.get(ChecksRunner.Check.SCALE).status);
        assertEquals(CheckStatus.NOT_APPLICABLE, report.get(ChecksRunner.Check.HEIGHTS).status);
        assertEquals("checks_heights_bad_scale", report.get(ChecksRunner.Check.HEIGHTS).verdictKey);
    }
}
