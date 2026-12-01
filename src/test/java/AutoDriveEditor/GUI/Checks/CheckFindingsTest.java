package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

public class CheckFindingsTest {

    private static final double GROUND = 50;

    private static void oneWay(MapNode a, MapNode b) {
        a.outgoing.add(b);
        b.incoming.add(a);
    }

    private static ChecksRunner.Report report(MapNode... nodes) {
        return ChecksRunner.compute(new ChecksRunner.Inputs(NetworkSnapshot.of(Arrays.asList(nodes)), true, "16-bit grey",
                2049, 2049, 1, 1024, 1024, 0.1, (x, z) -> GROUND));
    }

    private static List<String> keys(NodeFindings f) {
        List<String> keys = new ArrayList<>();
        for (NodeNote n : f.notes) keys.add(n.key);
        return keys;
    }

    @Test
    public void everyFlaggedNodeGetsItsNotesInCheckOrderAndTheWorstSeverity() {
        // a -> b -> c turns back by about 160 degrees at b, and b is buried 3.2 m
        MapNode a = new MapNode(1, 0, GROUND, 0, 0, false), b = new MapNode(2, 10, GROUND, 0, 0, false), c = new MapNode(3, 1, GROUND, 3, 0, false);
        b.y = GROUND - 3.2;
        oneWay(a, b);
        oneWay(b, c);
        Map<MapNode, NodeFindings> map = CheckFindings.build(report(a, b, c));
        NodeFindings f = map.get(b);
        assertEquals(Arrays.asList("finding_buried", "finding_turn"), keys(f));
        assertEquals("3.2", f.notes.get(0).args[0]);
        assertEquals(CheckStatus.WARNING, f.severity);
        assertEquals("3", f.notes.get(1).args[1]);
    }

    @Test
    public void eachNoteCarriesTheSeverityOfItsOwnCheck() {
        // b is buried (a warning) and turns back sharply (information): the hover box colours each icon on its own
        MapNode a = new MapNode(1, 0, GROUND, 0, 0, false), b = new MapNode(2, 10, GROUND, 0, 0, false), c = new MapNode(3, 1, GROUND, 3, 0, false);
        b.y = GROUND - 3.2;
        oneWay(a, b);
        oneWay(b, c);
        ChecksRunner.Report r = report(a, b, c);
        NodeFindings f = CheckFindings.build(r).get(b);
        assertEquals(f.notes.size(), f.severities.size());
        for (int i = 0; i < f.checks.size(); i++) assertEquals(r.get(f.checks.get(i)).status, f.severities.get(i));
    }

    @Test
    public void aNodeOutsideTheMapIsAnError() {
        MapNode a = new MapNode(1, 0, GROUND, 0, 0, false), far = new MapNode(2, -1669, GROUND, 0, 0, false);
        oneWay(a, far);
        oneWay(far, a);
        NodeFindings f = CheckFindings.build(report(a, far)).get(far);
        assertEquals(CheckStatus.ERROR, f.severity);
        assertTrue(keys(f).contains("finding_outside"));
    }

    @Test
    public void nodesWithoutFindingsAreNotInTheMap() {
        MapNode a = new MapNode(1, 0, GROUND, 0, 0, false), b = new MapNode(2, 10, GROUND, 0, 0, false);
        oneWay(a, b);
        oneWay(b, a);
        assertTrue(CheckFindings.build(report(a, b)).isEmpty());
    }

    @Test
    public void deadEndsAndNoWayInAreTold() {
        MapNode start = new MapNode(1, 0, GROUND, 0, 0, false), mid = new MapNode(2, 10, GROUND, 0, 0, false), end = new MapNode(3, 20, GROUND, 0, 0, false);
        oneWay(start, mid);
        oneWay(mid, end);
        Map<MapNode, NodeFindings> map = CheckFindings.build(report(start, mid, end));
        assertEquals(Collections.singletonList("finding_no_way_in"), keys(map.get(start)));
        assertEquals(Collections.singletonList("finding_dead_end"), keys(map.get(end)));
    }

    @Test
    public void everyFindingKeyHasAnEnglishTextThatFormats() {
        ResourceBundle en = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
        MapNode a = new MapNode(1, 0, -1, 0, 0, false), b = new MapNode(2, 10, 0, 0, 0, false), c = new MapNode(3, 1, GROUND - 5, 3, 0, false),
                d = new MapNode(4, 2000, GROUND, 0, 0, false), e = new MapNode(5, 2000.01, GROUND, 0, 0, false), lonely = new MapNode(6, 500, GROUND, 500, 0, false),
                far = new MapNode(7, 100, GROUND, 100, 0, false);
        oneWay(a, b);
        oneWay(b, c);
        b.outgoing.add(b);
        oneWay(d, e);
        oneWay(c, far);
        a.outgoing.add(lonely);   // a reverse link
        far.createMapMarker("Silo", "All");
        for (NodeFindings f : CheckFindings.build(report(a, b, c, d, e, lonely, far)).values())
            for (NodeNote n : f.notes) {
                assertTrue(n.key, en.containsKey(n.key));
                String.format(en.getString(n.key), n.args);
            }
    }

    @Test
    public void reverseLinksAreNotBadged() {
        // every reverse link is driven slowly: a badge on each would tell nothing
        MapNode a = new MapNode(1, 0, GROUND, 0, 0, false), b = new MapNode(2, 10, GROUND, 0, 0, false), c = new MapNode(3, 20, GROUND, 0, 0, false);
        oneWay(a, b);
        oneWay(b, a);
        b.outgoing.add(c);   // reverse
        c.outgoing.add(b);   // reverse
        ChecksRunner.Report r = report(a, b, c);
        assertFalse(r.get(ChecksRunner.Check.REVERSE_LINKS).nodes.isEmpty());
        for (NodeFindings f : CheckFindings.build(r).values()) assertFalse(keys(f).contains("finding_reverse"));
    }

    private static ChecksRunner.Report handMade(Map<ChecksRunner.Check, CheckResult> found) {
        List<CheckResult> results = new ArrayList<>();
        for (ChecksRunner.Check c : ChecksRunner.Check.values())
            results.add(found.getOrDefault(c, new CheckResult(CheckStatus.OK, "checks_ok", null)));
        return new ChecksRunner.Report(results, 1);
    }

    @Test
    public void theMapWideHeightmapChecksNeverReachANode() {
        MapNode a = new MapNode(1, 0, GROUND, 0, 0, false);
        Map<ChecksRunner.Check, CheckResult> found = new EnumMap<>(ChecksRunner.Check.class);
        found.put(ChecksRunner.Check.HEIGHTMAP, new CheckResult(CheckStatus.ERROR, "checks_heightmap_missing", Collections.singletonList(a)));
        found.put(ChecksRunner.Check.SCALE, new CheckResult(CheckStatus.WARNING, "checks_scale_legacy", Collections.singletonList(a)));
        assertTrue(CheckFindings.build(handMade(found)).isEmpty());
    }

    @Test
    public void eachFindingKnowsItsCheckAndTheWorstCheckIsKept() {
        MapNode a = new MapNode(1, 0, GROUND, 0, 0, false);
        Map<ChecksRunner.Check, CheckResult> found = new EnumMap<>(ChecksRunner.Check.class);
        found.put(ChecksRunner.Check.DEAD_ENDS, new CheckResult(CheckStatus.WARNING, "checks_deadends_found", Collections.singletonList(a)));
        found.put(ChecksRunner.Check.UNREACHABLE, new CheckResult(CheckStatus.ERROR, "checks_unreachable_found", Collections.singletonList(a)));
        found.put(ChecksRunner.Check.OVERLAPS, new CheckResult(CheckStatus.ERROR, "checks_overlaps_found", Collections.singletonList(a)));
        found.put(ChecksRunner.Check.SLOW_TURNS, new CheckResult(CheckStatus.INFO, "checks_turns_found", Collections.singletonList(a)));
        NodeFindings f = CheckFindings.build(handMade(found)).get(a);
        assertEquals(Arrays.asList(ChecksRunner.Check.DEAD_ENDS, ChecksRunner.Check.UNREACHABLE, ChecksRunner.Check.OVERLAPS, ChecksRunner.Check.SLOW_TURNS), f.checks);
        assertEquals(CheckStatus.ERROR, f.severity);
        // two errors: the first in check order wins
        assertEquals(ChecksRunner.Check.UNREACHABLE, f.worst);
    }
    private static void dual(MapNode a, MapNode b) {
        oneWay(a, b);
        oneWay(b, a);
    }

    /** A straight two-way road of nodes 10 m apart along X, from x0 at z, first id given. */
    private static List<MapNode> road(int firstId, double x0, double z, int count) {
        List<MapNode> road = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            road.add(new MapNode(firstId + i, x0 + 10 * i, GROUND, z, 0, false));
            if (i > 0) dual(road.get(i - 1), road.get(i));
        }
        return road;
    }

    private static List<MapNode> islandBadged(Map<MapNode, NodeFindings> map, List<MapNode> among) {
        List<MapNode> badged = new ArrayList<>();
        for (MapNode n : among) {
            NodeFindings f = map.get(n);
            if (f == null) continue;
            for (int i = 0; i < f.checks.size(); i++)
                if (f.checks.get(i) == ChecksRunner.Check.ISLANDS && f.badged.get(i)) badged.add(n);
        }
        return badged;
    }

    @Test
    public void anIslandIsBadgedOnceOnTheNodeNearestItsCentroid() {
        List<MapNode> main = road(1, 0, 0, 8);
        // the island's centroid is at x = 520: its fourth node (id 104)
        List<MapNode> island = road(101, 490, 300, 7);
        List<MapNode> all = new ArrayList<>(main);
        all.addAll(island);
        ChecksRunner.Report r = report(all.toArray(new MapNode[0]));
        assertEquals(Collections.singletonList(island.get(3)), islandBadged(r.findings, island));
        assertEquals(Collections.singletonList("finding_island"), keys(r.findings.get(island.get(3))));
        // the panel still counts and selects every node of the island
        assertEquals(island, r.get(ChecksRunner.Check.ISLANDS).nodes);
        assertArrayEquals(new Object[]{1, 7, 7}, r.get(ChecksRunner.Check.ISLANDS).args);
    }

    @Test
    public void eachIslandHasItsOwnBadge() {
        List<MapNode> main = road(1, 0, 0, 10);
        List<MapNode> west = road(101, -500, 300, 3), east = road(201, 500, 300, 5);
        List<MapNode> all = new ArrayList<>(main);
        all.addAll(west);
        all.addAll(east);
        Map<MapNode, NodeFindings> map = report(all.toArray(new MapNode[0])).findings;
        assertEquals(Collections.singletonList(west.get(1)), islandBadged(map, west));
        assertEquals(Collections.singletonList(east.get(2)), islandBadged(map, east));
        assertTrue(islandBadged(map, main).isEmpty());
    }

    @Test
    public void aTieGoesToTheLowestIdWhateverTheOrder() {
        List<MapNode> main = road(1, 0, 0, 5);
        // two nodes equally far from their centroid; the higher id comes first in the list
        MapNode high = new MapNode(209, 500, GROUND, 300, 0, false), low = new MapNode(207, 510, GROUND, 300, 0, false);
        dual(high, low);
        List<MapNode> all = new ArrayList<>(main);
        all.add(high);
        all.add(low);
        Map<MapNode, NodeFindings> map = report(all.toArray(new MapNode[0])).findings;
        assertEquals(Collections.singletonList(low), islandBadged(map, Arrays.asList(high, low)));
        Collections.reverse(all);
        map = report(all.toArray(new MapNode[0])).findings;
        assertEquals(Collections.singletonList(low), islandBadged(map, Arrays.asList(high, low)));
    }

    @Test
    public void otherFindingsOfIslandNodesKeepTheirBadge() {
        List<MapNode> main = road(1, 0, 0, 8);
        List<MapNode> island = road(101, 490, 300, 7);
        // the island's first node is buried: not its representative, so that finding alone remains
        island.get(0).y = GROUND - 3;
        List<MapNode> all = new ArrayList<>(main);
        all.addAll(island);
        Map<MapNode, NodeFindings> map = report(all.toArray(new MapNode[0])).findings;
        assertEquals(Arrays.asList("finding_buried", "finding_island"), keys(map.get(island.get(0))));
        assertEquals(ChecksRunner.Check.HEIGHTS, map.get(island.get(0)).worst);
        CheckBadges.Badge badge = CheckBadges.badgeOf(map.get(island.get(0)), false, false);
        assertEquals(CheckBadges.Glyph.HEIGHTS, badge.glyph);
        assertEquals("the island finding is told in the hover box, not counted on the badge", 1, badge.count);
        assertNull("an island node that is not its representative has no badge", CheckBadges.badgeOf(map.get(island.get(1)), false, false));
    }

    @Test
    public void everyIslandNodeCarriesTheIslandFindingForTheHoverBox() {
        List<MapNode> main = road(1, 0, 0, 8);
        List<MapNode> island = road(101, 490, 300, 7);
        List<MapNode> all = new ArrayList<>(main);
        all.addAll(island);
        Map<MapNode, NodeFindings> map = report(all.toArray(new MapNode[0])).findings;
        for (MapNode n : island) assertEquals(String.valueOf(n.id), Collections.singletonList("finding_island"), keys(map.get(n)));
        for (MapNode n : main) assertNull(map.get(n));
    }
}
