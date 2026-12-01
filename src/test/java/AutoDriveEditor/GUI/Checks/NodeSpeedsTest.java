package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.util.Arrays;
import java.util.Map;

import static org.junit.Assert.*;

/** The speed view: AutoDrive's corner speed at each node, from the sharpest turn it can drive through it. */
public class NodeSpeedsTest {

    private static int ids;

    private static MapNode node(double x, double z) {
        return new MapNode(++ids, x, 50, z, MapNode.NODE_FLAG_REGULAR, false);
    }

    private static Map<MapNode, NodeSpeed> speeds(MapNode... nodes) {
        return NodeSpeeds.of(NetworkSnapshot.of(Arrays.asList(nodes)));
    }

    /** a one-way road west to east through b, then on at the given angle (degrees, to the left) */
    private static MapNode[] bend(double degrees) {
        MapNode a = node(-10, 0), b = node(0, 0);
        double r = Math.toRadians(degrees);
        MapNode c = node(10 * Math.cos(r), 10 * Math.sin(r));
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, c, LinkType.ONE_WAY);
        return new MapNode[]{a, b, c};
    }

    @Test
    public void aStraightRoadHasNoLimit() {
        MapNode[] n = bend(0);
        NodeSpeed s = speeds(n).get(n[1]);
        assertEquals(0, s.turnDegrees, 1e-9);
        assertTrue(s.isUnlimited());
    }

    @Test
    public void theSpeedFollowsAutoDrivesCornerRule() {
        // gentle 10 degrees: 12 + 48 * (1 - 5 / 25) = 50.4 km/h
        MapNode[] gentle = bend(10);
        assertEquals(50.4, speeds(gentle).get(gentle[1]).kmh, 0.02);
        // medium 40 degrees: 12 km/h
        MapNode[] medium = bend(40);
        assertEquals(12, speeds(medium).get(medium[1]).kmh, 1e-9);
        // sharp 90 degrees: 3 km/h
        MapNode[] sharp = bend(90);
        NodeSpeed s = speeds(sharp).get(sharp[1]);
        assertEquals(90, s.turnDegrees, 1e-9);
        assertEquals(3, s.kmh, 0);
        // the same rule as the checks, one source
        for (double t : new double[]{0, 4.9, 5, 17, 30, 49.9, 50, 120}) {
            MapNode[] n = bend(t);
            NodeSpeed m = speeds(n).get(n[1]);
            assertEquals(NetworkChecks.cornerSpeedKmh(m.turnDegrees), m.kmh, 0);
            assertEquals(t, m.turnDegrees, 0.01);
        }
    }

    @Test
    public void theEndsOfARoadHaveNoTurn() {
        MapNode[] n = bend(90);
        Map<MapNode, NodeSpeed> s = speeds(n);
        assertTrue(s.get(n[0]).isUnlimited());
        assertTrue(s.get(n[2]).isUnlimited());
    }

    @Test
    public void aJunctionTakesItsSlowestDrivableTurn() {
        // a two-way road west to east through b, and a two-way branch to the north:
        // going on straight is free, but turning into the branch is 90 degrees
        MapNode a = node(-10, 0), b = node(0, 0), c = node(10, 0), d = node(0, 10);
        LinkKinds.set(a, b, LinkType.TWO_WAY);
        LinkKinds.set(b, c, LinkType.TWO_WAY);
        LinkKinds.set(b, d, LinkType.TWO_WAY);
        NodeSpeed s = speeds(a, b, c, d).get(b);
        assertEquals(90, s.turnDegrees, 1e-9);
        assertEquals(3, s.kmh, 0);
    }

    @Test
    public void aGentleForkTakesItsSharperBranch() {
        // a one-way fork: straight on, or 20 degrees to the left
        MapNode a = node(-10, 0), b = node(0, 0), c = node(10, 0);
        double r = Math.toRadians(20);
        MapNode d = node(10 * Math.cos(r), 10 * Math.sin(r));
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, c, LinkType.ONE_WAY);
        LinkKinds.set(b, d, LinkType.ONE_WAY);
        assertEquals(20, speeds(a, b, c, d).get(b).turnDegrees, 0.01);
    }

    @Test
    public void onlyTheDirectionsAutoDriveCanDriveCount() {
        // straight one-way a to b to c; e only leads into b, so it is an arrival and never a way on
        MapNode a = node(-10, 0), b = node(0, 0), c = node(10, 0), e = node(0, -10);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, c, LinkType.ONE_WAY);
        // e to b then on to c: 90 degrees
        LinkKinds.set(e, b, LinkType.ONE_WAY);
        assertEquals(90, speeds(a, b, c, e).get(b).turnDegrees, 1e-9);

        // a branch e at 60 degrees linked from b to e: arriving from a and turning to e is 60 degrees
        MapNode a2 = node(-10, 0), b2 = node(0, 0), c2 = node(10, 0);
        MapNode e2 = node(10 * Math.cos(Math.toRadians(60)), -10 * Math.sin(Math.toRadians(60)));
        LinkKinds.set(a2, b2, LinkType.ONE_WAY);
        LinkKinds.set(b2, c2, LinkType.ONE_WAY);
        LinkKinds.set(b2, e2, LinkType.ONE_WAY);
        assertEquals(60, speeds(a2, b2, c2, e2).get(b2).turnDegrees, 0.01);

        // two one-way arrivals and no way on between them: nothing to drive through
        MapNode a3 = node(-10, 0), b3 = node(0, 0), e3 = node(0, -10);
        LinkKinds.set(a3, b3, LinkType.ONE_WAY);
        LinkKinds.set(e3, b3, LinkType.ONE_WAY);
        assertTrue(speeds(a3, b3, e3).get(b3).isUnlimited());
    }

    @Test
    public void goingStraightBackIsNoTurn() {
        // the end of a two-way road: AutoDrive does not turn around on it
        MapNode a = node(-10, 0), b = node(0, 0);
        LinkKinds.set(a, b, LinkType.TWO_WAY);
        assertTrue(speeds(a, b).get(b).isUnlimited());
    }

    @Test
    public void reverseLinksAreLeftOut() {
        // a reverse link from b back to the south at 90 degrees: driven backwards, not a corner
        MapNode a = node(-10, 0), b = node(0, 0), c = node(10, 0), r = node(0, -10);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, c, LinkType.ONE_WAY);
        LinkKinds.set(b, r, LinkType.REVERSE);
        assertTrue(speeds(a, b, c, r).get(b).isUnlimited());
        // and a reverse arrival into b is no arrival either
        MapNode a2 = node(-10, 0), b2 = node(0, 0), c2 = node(0, 10);
        LinkKinds.set(a2, b2, LinkType.REVERSE);
        LinkKinds.set(b2, c2, LinkType.ONE_WAY);
        assertTrue(speeds(a2, b2, c2).get(b2).isUnlimited());
    }

    @Test
    public void theChecksPassComputesTheSpeeds() {
        MapNode[] n = bend(90);
        ChecksRunner.Report report = ChecksRunner.compute(new ChecksRunner.Inputs(NetworkSnapshot.of(Arrays.asList(n)), true, "16-bit grey",
                2049, 2049, 1, 1024, 1024, 0.1, (x, z) -> 50.0));
        assertEquals(3, report.speeds.get(n[1]).kmh, 0);
        assertEquals(3, report.speeds.size());
    }

    @Test
    public void aOneWayBranchJoiningATwoWayRoadIsNoHairpin() {
        // Géraud's case: a two-way road x - b - y, a one-way branch z joins b at a sharp angle from
        // the x side. Arriving from z and going back towards x is a 178 degree reversal AutoDrive's
        // route calculation never takes (it routes through a node only within 80 degrees); from z
        // the way on is towards y, almost straight.
        MapNode x = node(-10, 0), b = node(0, 0), y = node(10, 0);
        double r = Math.toRadians(2);
        MapNode z = node(-10 * Math.cos(r), 10 * Math.sin(r));
        LinkKinds.set(x, b, LinkType.TWO_WAY);
        LinkKinds.set(b, y, LinkType.TWO_WAY);
        LinkKinds.set(z, b, LinkType.ONE_WAY);
        NodeSpeed s = speeds(x, b, y, z).get(b);
        assertEquals(2, s.turnDegrees, 0.01);
    }

    @Test
    public void waysOnBeyondEightyDegreesAreNotRoutedThrough() {
        // one arrival, ways on at 60 and 100 degrees: AutoDrive routes only the 60 degree one
        MapNode a = node(-10, 0), b = node(0, 0);
        MapNode c = node(10 * Math.cos(Math.toRadians(60)), 10 * Math.sin(Math.toRadians(60)));
        MapNode d = node(10 * Math.cos(Math.toRadians(-100)), 10 * Math.sin(Math.toRadians(-100)));
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, c, LinkType.ONE_WAY);
        LinkKinds.set(b, d, LinkType.ONE_WAY);
        assertEquals(60, speeds(a, b, c, d).get(b).turnDegrees, 0.01);
    }

    @Test
    public void aCornerAutoDriveCannotRouteThroughStillShowsItsTurn() {
        // a plain 90 degree corner: no way on within 80 degrees, the turn stays, the slowest speed
        MapNode[] n = bend(90);
        NodeSpeed s = speeds(n).get(n[1]);
        assertEquals(90, s.turnDegrees, 0.01);
        assertEquals(3, s.kmh, 0);
    }
}
