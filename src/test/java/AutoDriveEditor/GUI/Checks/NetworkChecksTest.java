package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

public class NetworkChecksTest {

    private static final double TERRAIN = 50;

    private static MapNode node(int id, double x, double y, double z) {
        MapNode n = new MapNode(id, x, 0, z, 0, false);
        // set y afterwards, the constructor cannot round NaN or Infinity
        n.y = y;
        return n;
    }

    private static NetworkSnapshot snapshot(MapNode... nodes) {
        return NetworkSnapshot.of(Arrays.asList(nodes));
    }

    // --- heightmap -------------------------------------------------------------------

    @Test
    public void missingHeightmapIsAnError() {
        CheckResult r = NetworkChecks.heightmap(false, null, 0, 0);
        assertEquals(CheckStatus.ERROR, r.status);
    }

    @Test
    public void loadedHeightmapIsOkAndCarriesTypeAndSize() {
        CheckResult r = NetworkChecks.heightmap(true, "16-bit", 2049, 2049);
        assertEquals(CheckStatus.OK, r.status);
        assertArrayEquals(new Object[]{"16-bit", 2049, 2049}, r.args);
    }

    // --- heightmap scale -------------------------------------------------------------

    @Test
    public void scaleOneIsOk() {
        assertEquals(CheckStatus.OK, NetworkChecks.heightmapScale(true, 1).status);
    }

    @Test
    public void smallLegacyScaleIsAWarning() {
        assertEquals(CheckStatus.WARNING, NetworkChecks.heightmapScale(true, 2).status);
        assertEquals(CheckStatus.WARNING, NetworkChecks.heightmapScale(true, NetworkChecks.MAX_PLAUSIBLE_SCALE).status);
    }

    @Test
    public void hugeOrNonFiniteScaleIsAnError() {
        // issue #112: an average over a node at y = 0 rounded to Integer.MAX_VALUE
        assertEquals(CheckStatus.ERROR, NetworkChecks.heightmapScale(true, Integer.MAX_VALUE).status);
        assertEquals(CheckStatus.ERROR, NetworkChecks.heightmapScale(true, NetworkChecks.MAX_PLAUSIBLE_SCALE + 1).status);
        assertEquals(CheckStatus.ERROR, NetworkChecks.heightmapScale(true, Double.NaN).status);
        assertEquals(CheckStatus.ERROR, NetworkChecks.heightmapScale(true, 0).status);
    }

    @Test
    public void scaleWithoutHeightmapDoesNotApply() {
        assertEquals(CheckStatus.NOT_APPLICABLE, NetworkChecks.heightmapScale(false, 1).status);
    }

    // --- node heights ----------------------------------------------------------------

    @Test
    public void nodeHeightsWithoutHeightmapDoNotApply() {
        CheckResult r = NetworkChecks.nodeHeights(snapshot(node(1, 0, -1, 0)), (x, z) -> -1.0, false);
        assertEquals(CheckStatus.NOT_APPLICABLE, r.status);
        assertTrue(r.nodes.isEmpty());
    }

    @Test
    public void nodeHeightsCountEachKindOfInvalidHeight() {
        MapNode legacy = node(1, 0, -1, 0);
        MapNode zero = node(2, 10, 0, 0);
        MapNode nan = node(3, 20, Double.NaN, 0);
        MapNode buried = node(4, 30, TERRAIN - 3, 0);
        MapNode fine = node(5, 40, TERRAIN, 0);
        MapNode bridge = node(6, 50, TERRAIN + 8, 0);
        MapNode shallow = node(7, 60, TERRAIN - 1.5, 0);
        CheckResult r = NetworkChecks.nodeHeights(snapshot(legacy, zero, nan, buried, fine, bridge, shallow), (x, z) -> TERRAIN, true);
        assertEquals(CheckStatus.WARNING, r.status);
        assertEquals(Arrays.asList(legacy, zero, nan, buried), r.nodes);
        // total, Y = -1, other Y <= 0 or not a number, under the terrain
        assertArrayEquals(new Object[]{4, 1, 2, 1}, r.args);
    }

    @Test
    public void nodeHeightsFollowTheFixMenuRule() {
        double[] heights = {-1, -0.5, 0, 0.1, TERRAIN - 2.01, TERRAIN - 2, TERRAIN, 1000, Double.NEGATIVE_INFINITY};
        List<MapNode> nodes = new ArrayList<>();
        List<MapNode> expected = new ArrayList<>();
        for (int i = 0; i < heights.length; i++) {
            MapNode n = node(i + 1, i, heights[i], 0);
            nodes.add(n);
            if (NodeHeightFix.isNodeHeightInvalid(heights[i], TERRAIN)) expected.add(n);
        }
        CheckResult r = NetworkChecks.nodeHeights(NetworkSnapshot.of(nodes), (x, z) -> TERRAIN, true);
        assertEquals(expected, r.nodes);
    }

    @Test
    public void allHeightsValidIsOk() {
        CheckResult r = NetworkChecks.nodeHeights(snapshot(node(1, 0, TERRAIN, 0)), (x, z) -> TERRAIN, true);
        assertEquals(CheckStatus.OK, r.status);
    }

    // --- overlaps --------------------------------------------------------------------

    @Test
    public void twoNodesCloserThanTheDistanceOverlap() {
        MapNode a = node(1, 100, TERRAIN, 100), b = node(2, 100.05, TERRAIN, 100), c = node(3, 120, TERRAIN, 100);
        CheckResult r = NetworkChecks.overlaps(snapshot(a, b, c), 0.1);
        assertEquals(CheckStatus.WARNING, r.status);
        assertEquals(new HashSet<>(Arrays.asList(a, b)), new HashSet<>(r.nodes));
        // nodes, places
        assertArrayEquals(new Object[]{2, 1}, r.args);
    }

    @Test
    public void overlapsAcrossAGridCellBorderAreFound() {
        MapNode a = node(1, 0.199, TERRAIN, 0), b = node(2, 0.201, TERRAIN, 0);
        assertEquals(2, NetworkChecks.overlaps(snapshot(a, b), 0.1).nodes.size());
        MapNode c = node(3, -0.001, TERRAIN, 0), d = node(4, 0.001, TERRAIN, 0);
        assertEquals(2, NetworkChecks.overlaps(snapshot(c, d), 0.1).nodes.size());
    }

    @Test
    public void nodesOnTopOfEachOtherAtDifferentHeightsDoNotOverlap() {
        // a bridge over a road
        MapNode a = node(1, 0, TERRAIN, 0), b = node(2, 0, TERRAIN + 6, 0);
        assertEquals(CheckStatus.OK, NetworkChecks.overlaps(snapshot(a, b), 0.1).status);
    }

    @Test
    public void separatePlacesAreCountedApart() {
        CheckResult r = NetworkChecks.overlaps(snapshot(
                node(1, 0, TERRAIN, 0), node(2, 0.02, TERRAIN, 0), node(3, 0.04, TERRAIN, 0),
                node(4, 500, TERRAIN, 500), node(5, 500, TERRAIN, 500.01)), 0.1);
        assertArrayEquals(new Object[]{5, 2}, r.args);
    }

    @Test
    public void theDistanceIsHonoured() {
        MapNode a = node(1, 0, TERRAIN, 0), b = node(2, 0.4, TERRAIN, 0);
        assertEquals(CheckStatus.OK, NetworkChecks.overlaps(snapshot(a, b), 0.1).status);
        assertEquals(CheckStatus.WARNING, NetworkChecks.overlaps(snapshot(a, b), 0.5).status);
    }

    @Test
    public void overlapsMatchABruteForceSearch() {
        Random rnd = new Random(42);
        List<MapNode> nodes = new ArrayList<>();
        for (int i = 0; i < 2000; i++) {
            // a dense square so that many pairs fall within the distance
            nodes.add(node(i + 1, rnd.nextDouble() * 20, TERRAIN + rnd.nextDouble() * 0.2, rnd.nextDouble() * 20));
        }
        double d = 0.15;
        Set<MapNode> expected = new HashSet<>();
        for (MapNode a : nodes) for (MapNode b : nodes) {
            if (a == b) continue;
            double dx = a.x - b.x, dy = a.y - b.y, dz = a.z - b.z;
            if (dx * dx + dy * dy + dz * dz <= d * d) expected.add(a);
        }
        assertFalse(expected.isEmpty());
        assertEquals(expected, new HashSet<>(NetworkChecks.overlaps(NetworkSnapshot.of(nodes), d).nodes));
    }

    @Test
    public void nonFiniteCoordinatesAreSkipped() {
        MapNode a = node(1, 0, Double.NaN, 0), b = node(2, 0, Double.NaN, 0);
        assertEquals(CheckStatus.OK, NetworkChecks.overlaps(snapshot(a, b), 0.1).status);
    }

    @Test
    public void overlapScanOfFifteenThousandNodesIsFast() {
        Random rnd = new Random(7);
        List<MapNode> nodes = new ArrayList<>();
        for (int i = 0; i < 15000; i++) nodes.add(node(i + 1, rnd.nextDouble() * 4096 - 2048, 60 + rnd.nextDouble() * 40, rnd.nextDouble() * 4096 - 2048));
        NetworkSnapshot s = NetworkSnapshot.of(nodes);
        NetworkChecks.overlaps(s, 0.1); // warm up
        long start = System.nanoTime();
        NetworkChecks.overlaps(s, 0.1);
        long ms = (System.nanoTime() - start) / 1_000_000;
        System.out.println("Overlap check of 15000 nodes: " + ms + " ms");
        assertTrue("took " + ms + " ms", ms < 500);
    }

    // --- out of bounds ---------------------------------------------------------------

    @Test
    public void nodesBeyondTheMapEdgeAreOutOfBounds() {
        MapNode inside = node(1, 1024, TERRAIN, -1024);
        MapNode east = node(2, 1024.5, TERRAIN, 0);
        MapNode north = node(3, 0, TERRAIN, -3000);
        CheckResult r = NetworkChecks.outOfBounds(snapshot(inside, east, north), 1024, 1024);
        assertEquals(CheckStatus.ERROR, r.status);
        assertEquals(Arrays.asList(east, north), r.nodes);
        assertArrayEquals(new Object[]{2, 1024, 1024}, r.args);
    }

    @Test
    public void noNodeOutsideIsOk() {
        assertEquals(CheckStatus.OK, NetworkChecks.outOfBounds(snapshot(node(1, 0, TERRAIN, 0)), 1024, 1024).status);
    }

    // --- snapshot --------------------------------------------------------------------

    @Test
    public void theSnapshotKeepsTheCoordinatesOfTheMoment() {
        MapNode a = node(1, 5, TERRAIN, 7);
        NetworkSnapshot s = snapshot(a);
        a.x = 900;
        assertEquals(1, s.size());
        assertEquals(5, s.x[0], 0);
        assertSame(a, s.nodes[0]);
    }

    // --- singular wording ------------------------------------------------------------

    @Test
    public void oneNodeUsesTheSingularVerdicts() {
        assertEquals("checks_heights_invalid_one", NetworkChecks.nodeHeights(snapshot(node(1, 0, -1, 0)), (x, z) -> TERRAIN, true).verdictKey);
        assertEquals("checks_bounds_found_one", NetworkChecks.outOfBounds(snapshot(node(1, 2000, TERRAIN, 0)), 1024, 1024).verdictKey);
        assertEquals("checks_overlap_found_one", NetworkChecks.overlaps(snapshot(node(1, 0, TERRAIN, 0), node(2, 0.01, TERRAIN, 0)), 0.1).verdictKey);
        assertEquals("checks_overlap_found", NetworkChecks.overlaps(snapshot(node(1, 0, TERRAIN, 0), node(2, 0.01, TERRAIN, 0),
                node(3, 50, TERRAIN, 0), node(4, 50.01, TERRAIN, 0)), 0.1).verdictKey);
    }

    @Test
    public void everyVerdictKeyHasAnEnglishText() {
        java.util.ResourceBundle en = java.util.ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
        for (String k : new String[]{"checks_heights_invalid", "checks_heights_invalid_one", "checks_bounds_found", "checks_bounds_found_one",
                "checks_overlap_found", "checks_overlap_found_one", "checks_select", "checks_select_one"}) assertTrue(k, en.containsKey(k));
    }
}
