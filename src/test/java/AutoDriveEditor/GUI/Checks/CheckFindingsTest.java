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
}
