package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

public class ConnectivityChecksTest {

    private final List<MapNode> nodes = new ArrayList<>();

    private MapNode node(double x, double z) {
        MapNode n = new MapNode(nodes.size() + 1, x, 50, z, 0, false);
        nodes.add(n);
        return n;
    }

    private MapNode marker(double x, double z) {
        MapNode n = node(x, z);
        n.createMapMarker("M" + n.id, "All");
        return n;
    }

    /** One-way link, as the editor stores it: in outgoing of the start, incoming of the end. */
    private static void oneWay(MapNode a, MapNode b) {
        a.outgoing.add(b);
        b.incoming.add(a);
    }

    private static void dual(MapNode a, MapNode b) {
        oneWay(a, b);
        oneWay(b, a);
    }

    /** Reverse link: the vehicle reverses from a to b; b does not list a as incoming. */
    private static void reverse(MapNode a, MapNode b) {
        a.outgoing.add(b);
    }

    private NetworkSnapshot snap() { return NetworkSnapshot.of(nodes); }

    @Test
    public void theSnapshotCopiesTheLinksAsIndices() {
        MapNode a = node(0, 0), b = node(10, 0);
        oneWay(a, b);
        NetworkSnapshot s = snap();
        a.outgoing.clear();
        assertArrayEquals(new int[]{1}, s.out[0]);
        assertArrayEquals(new int[]{0}, s.in[1]);
        assertFalse(s.marker[0]);
    }

    @Test
    public void isolatedNodesHaveNoLinkAtAll() {
        MapNode a = node(0, 0), b = node(10, 0), lonely = node(50, 50);
        dual(a, b);
        CheckResult r = NetworkChecks.isolated(snap());
        assertEquals(Collections.singletonList(lonely), r.nodes);
        assertEquals(CheckStatus.WARNING, r.status);
    }

    @Test
    public void deadEndsAndNoWayInExcludeDestinations() {
        MapNode a = node(0, 0), b = node(10, 0), end = node(20, 0), dest = marker(30, 0), start = node(-10, 0);
        dual(a, b);
        oneWay(b, end);      // dead end: nowhere to go from "end"
        oneWay(b, dest);     // a destination may be a dead end
        oneWay(start, a);    // no way into "start"
        CheckResult r = NetworkChecks.deadEnds(snap());
        assertEquals(Arrays.asList(end, start), r.nodes);
        // dead ends, no way in
        assertArrayEquals(new Object[]{2, 1, 1}, r.args);
    }

    @Test
    public void reverseLinksCountAsAWayOnwards() {
        MapNode a = node(0, 0), b = node(10, 0), c = node(20, 0);
        dual(a, b);
        reverse(b, c);
        reverse(c, b);
        assertEquals(CheckStatus.OK, NetworkChecks.deadEnds(snap()).status);
    }

    @Test
    public void islandsAreTheConnectedPartsBesidesTheLargest() {
        MapNode a = node(0, 0), b = node(10, 0), c = node(20, 0), d = node(500, 0), e = node(510, 0), lonely = node(900, 0);
        dual(a, b);
        dual(b, c);
        oneWay(d, e);
        CheckResult r = NetworkChecks.islands(snap());
        assertEquals(Arrays.asList(d, e), r.nodes);
        // islands, nodes in them, size of the largest island
        assertArrayEquals(new Object[]{1, 2, 2}, r.args);
    }

    @Test
    public void unreachableDestinationsCannotBeReachedOrLeft() {
        MapNode a = node(0, 0), b = node(10, 0), c = node(20, 0);
        dual(a, b);
        dual(b, c);
        dual(c, a);
        MapNode fine = marker(0, 10), trap = marker(10, 10), noEntry = marker(20, 10), island = marker(500, 500);
        dual(a, fine);
        oneWay(b, trap);      // can drive there, never leave
        oneWay(noEntry, c);   // can leave, never get there
        CheckResult r = NetworkChecks.unreachableDestinations(snap());
        assertEquals(Arrays.asList(trap, noEntry, island), r.nodes);
        assertEquals(CheckStatus.ERROR, r.status);
    }

    @Test
    public void brokenLinksAreSelfLinksDuplicatesAndOrphanIncomingEntries() {
        MapNode a = node(0, 0), b = node(10, 0), c = node(20, 0), d = node(30, 0);
        dual(a, b);
        a.outgoing.add(a);             // self link
        b.outgoing.add(c);
        b.outgoing.add(c);             // duplicate
        c.incoming.add(b);
        d.incoming.add(c);             // c does not drive to d: orphan incoming entry
        reverse(c, a);                 // a legitimate reverse link, not broken
        CheckResult r = NetworkChecks.brokenLinks(snap());
        assertEquals(Arrays.asList(a, b, d), r.nodes);
        // self links, duplicates, orphan incoming entries
        assertArrayEquals(new Object[]{3, 1, 1, 1}, r.args);
    }

    @Test
    public void longSegmentsAreLinksLongerThanTheLimit() {
        MapNode a = node(0, 0), b = node(10, 0), c = node(60, 0);
        dual(a, b);
        oneWay(b, c);
        CheckResult r = NetworkChecks.longSegments(snap(), 30);
        assertEquals(Collections.singletonList(b), r.nodes);
        assertEquals(CheckStatus.INFO, r.status);
        // links, longest in metres
        assertEquals(1, r.args[0]);
        assertEquals("50", r.args[1]);
    }

    @Test
    public void cornerSpeedFollowsAutoDrive() {
        // DrivePathModule.lua getMaxSpeedForAngle(): no limit under 5 degrees, 60 down to 12 km/h
        // from 5 to 30 degrees, 12 km/h up to 50 degrees, 3 km/h from 50 degrees
        assertEquals(Double.POSITIVE_INFINITY, NetworkChecks.cornerSpeedKmh(4.9), 0);
        assertEquals(60, NetworkChecks.cornerSpeedKmh(5), 1e-9);
        assertEquals(36, NetworkChecks.cornerSpeedKmh(17.5), 1e-9);
        assertEquals(12, NetworkChecks.cornerSpeedKmh(30), 1e-9);
        assertEquals(12, NetworkChecks.cornerSpeedKmh(49.9), 1e-9);
        assertEquals(3, NetworkChecks.cornerSpeedKmh(50), 1e-9);
        assertEquals(3, NetworkChecks.cornerSpeedKmh(170), 1e-9);
    }

    @Test
    public void turnsOfFiftyDegreesOrMoreSlowToThreeKmh() {
        MapNode a = node(0, 0), b = node(10, 0), c = node(20, 0), d = node(15, 2), e = node(10, 10), f = node(15, 7);
        oneWay(a, b);
        oneWay(b, c);        // straight on
        oneWay(c, d);        // back sharply: about 158 degrees at c
        dual(b, e);          // a two-way side road at 90 degrees; going b -> e -> b is not a turn
        oneWay(d, f);        // about 68 degrees at d
        CheckResult r = NetworkChecks.slowTurns(snap());
        assertEquals(Arrays.asList(b, c, d), r.nodes);
        assertEquals(CheckStatus.INFO, r.status);
        // nodes, of which over 100 degrees
        assertArrayEquals(new Object[]{3, 1}, r.args);
    }

    @Test
    public void aWyeIsNotATurnWhenEveryArrivalHasAGentleWayOn() {
        // a patte d'oie: the road from A forks into C and D, both two-way; going from the C
        // branch into the D branch would be a hairpin, but a vehicle from C can drive on to A
        MapNode a = node(0, 0), b = node(10, 0), c = node(20, 3.6), d = node(20, -3.6);
        dual(a, b);
        dual(b, c);
        dual(b, d);
        assertEquals(CheckStatus.OK, NetworkChecks.slowTurns(snap()).status);
        assertEquals(CheckStatus.OK, NetworkChecks.mediumTurns(snap()).status);
    }

    @Test
    public void aHairpinWithASingleWayOnIsATurn() {
        MapNode a = node(0, 0), b = node(10, 0), c = node(1, 3);
        oneWay(a, b);
        oneWay(b, c);
        CheckResult r = NetworkChecks.slowTurns(snap());
        assertEquals(Collections.singletonList(b), r.nodes);
        assertArrayEquals(new Object[]{1, 1}, r.args);
    }

    @Test
    public void aTwoWayRoadEndingWhereAGentleOneWayBendArrivesIsNotATurn() {
        // the road Q <-> E ends at E; a gentle one-way bend from S arrives at E and goes on to Q.
        // Arriving from Q, the only way on is straight back to Q, which is not a turn.
        MapNode s = node(0, 0), b1 = node(10, 3), b2 = node(20, 4), b3 = node(30, 3), e = node(40, 0), q = node(50, 0);
        oneWay(s, b1);
        oneWay(b1, b2);
        oneWay(b2, b3);
        oneWay(b3, e);
        dual(e, q);
        assertEquals(CheckStatus.OK, NetworkChecks.slowTurns(snap()).status);
    }

    @Test
    public void turnsFromThirtyToFiftyDegreesSlowToTwelveKmh() {
        MapNode a = node(0, 0), b = node(10, 0), c = node(20, 7.3), d = node(30, 7.3);
        oneWay(a, b);
        oneWay(b, c);        // about 36 degrees at b
        oneWay(c, d);        // about 36 degrees at c
        CheckResult r = NetworkChecks.mediumTurns(snap());
        assertEquals(Arrays.asList(b, c), r.nodes);
        assertEquals(CheckStatus.OK, NetworkChecks.slowTurns(snap()).status);
    }

    @Test
    public void reverseLinksAreNotTurnsButAreDrivenSlowly() {
        MapNode a = node(0, 0), b = node(10, 0), c = node(2, 1);
        oneWay(a, b);
        reverse(b, c);       // reversing back is a manoeuvre, not a sharp turn
        assertEquals(CheckStatus.OK, NetworkChecks.slowTurns(snap()).status);
        CheckResult r = NetworkChecks.reverseLinks(snap());
        assertEquals(Collections.singletonList(b), r.nodes);
        assertEquals(1, r.args[0]);
    }

    @Test
    public void infoSitsBetweenWarningAndOk() {
        assertEquals(CheckStatus.WARNING, CheckStatus.worst(CheckStatus.INFO, CheckStatus.WARNING));
        assertEquals(CheckStatus.INFO, CheckStatus.worst(CheckStatus.INFO, CheckStatus.OK));
    }

    @Test
    public void theNewChecksAreFastOnFifteenThousandNodes() {
        Random rnd = new Random(3);
        MapNode prev = null;
        for (int i = 0; i < 15000; i++) {
            MapNode n = node(rnd.nextDouble() * 2000 - 1000, rnd.nextDouble() * 2000 - 1000);
            if (prev != null && i % 50 != 0) dual(prev, n);
            prev = n;
        }
        NetworkSnapshot s = snap();
        long start = System.nanoTime();
        for (int k = 0; k < 2; k++) {
            NetworkChecks.isolated(s);
            NetworkChecks.deadEnds(s);
            NetworkChecks.islands(s);
            NetworkChecks.unreachableDestinations(s);
            NetworkChecks.brokenLinks(s);
            NetworkChecks.longSegments(s, 30);
            NetworkChecks.slowTurns(s);
            NetworkChecks.mediumTurns(s);
            NetworkChecks.reverseLinks(s);
        }
        long ms = (System.nanoTime() - start) / 2_000_000;
        System.out.println("Connectivity and geometry checks of 15000 nodes: " + ms + " ms");
        assertTrue("took " + ms + " ms", ms < 500);
    }
}
