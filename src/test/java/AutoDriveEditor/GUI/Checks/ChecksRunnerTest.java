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
    public void theReportHasOneResultPerCheckInPanelOrder() {
        ChecksRunner.Report report = ChecksRunner.compute(inputs(true, new MapNode(1, 0, 50, 0, 0, false), new MapNode(2, 3000, -1, 0, 0, false)));
        assertEquals(ChecksRunner.Check.values().length, report.results.size());
        assertEquals(14, report.results.size());
        // the second node is isolated, beyond the map and under the ground
        assertEquals(2, report.get(ChecksRunner.Check.ISOLATED).nodes.size());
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

    @Test
    public void everyVerdictHasAnEnglishTextThatFormats() {
        java.util.ResourceBundle en = java.util.ResourceBundle.getBundle("locale.AutoDriveEditor", new java.util.Locale("en", "US"));
        MapNode a = new MapNode(1, 0, 50, 0, 0, false), b = new MapNode(2, 60, 50, 0, 0, false), c = new MapNode(3, 60.01, 50, 0, 0, false);
        a.outgoing.add(b);
        b.incoming.add(a);
        a.outgoing.add(a);
        b.outgoing.add(new MapNode(9, 0, 0, 0, 0, false));
        c.createMapMarker("Farm", "All");
        for (boolean heightmap : new boolean[]{true, false}) {
            for (ChecksRunner.Report r : Arrays.asList(ChecksRunner.compute(inputs(heightmap, a, b, c)), ChecksRunner.compute(inputs(heightmap)))) {
                for (CheckResult result : r.results) {
                    assertTrue(result.verdictKey, en.containsKey(result.verdictKey));
                    String.format(en.getString(result.verdictKey), result.args);
                }
            }
        }
    }

    @Test
    public void theReportCarriesTheFindingsOfEachNode() {
        MapNode far = new MapNode(2, 3000, -1, 0, 0, false);
        ChecksRunner.Report report = ChecksRunner.compute(inputs(true, new MapNode(1, 0, 50, 0, 0, false), far));
        assertEquals(CheckStatus.ERROR, report.findings.get(far).severity);
    }
}
