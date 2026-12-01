package AutoDriveEditor.RoadNetwork;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** Pairing two lanes: opposite, parallel, tails (spec 2026-12-01-merge-parallel-one-ways, 3.2). */
public class LaneMatcherTest {

    private static MapNode n(double x, double z) { return new MapNode(1, x, 0, z, MapNode.NODE_FLAG_REGULAR, false); }

    // a straight lane along x at height z, from x0 to x1 with `count` nodes
    private static List<MapNode> line(double x0, double x1, double z, int count) {
        List<MapNode> l = new ArrayList<>();
        for (int i = 0; i < count; i++) l.add(n(x0 + (x1 - x0) * i / (count - 1), z));
        return l;
    }

    private static List<MapNode> arc(double r, double fromDeg, double toDeg, int count) {
        List<MapNode> l = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double a = Math.toRadians(fromDeg + (toDeg - fromDeg) * i / (count - 1));
            l.add(n(r * Math.cos(a), r * Math.sin(a)));
        }
        return l;
    }

    @Test
    public void oppositeStraightLanesFiveMetresApartPair() {
        LaneMatcher.Match m = LaneMatcher.match(line(0, 100, 2.5, 11), line(100, 0, -2.5, 31), null);
        assertNull(m.refusalKey);
        assertTrue(m.size() > 900);
        for (double[] mid : m.midpoints()) assertEquals(0, mid[2], 1e-6);
        for (int i = 0; i < m.size(); i++) assertEquals(5, m.width(i), 1e-6);
    }

    @Test
    public void concentricArcsPairAlongTheWholeCurve() {
        LaneMatcher.Match m = LaneMatcher.match(arc(40, 0, 90, 10), arc(45, 90, 0, 23), null);
        assertNull(m.refusalKey);
        // the lanes' curves pass through the old nodes, not exactly on the circle between them
        for (double[] mid : m.midpoints()) assertEquals(42.5, Math.hypot(mid[0], mid[2]), 0.05);
    }

    @Test
    public void lanesRunningTheSameWayAreRefused() {
        LaneMatcher.Match m = LaneMatcher.match(line(0, 100, 2.5, 11), line(0, 100, -2.5, 11), null);
        assertEquals(LaneMatcher.SAME_DIRECTION, m.refusalKey);
    }

    @Test
    public void lanesTwelveMetresApartAreRefused() {
        LaneMatcher.Match m = LaneMatcher.match(line(0, 100, 6, 11), line(100, 0, -6, 11), null);
        assertEquals(LaneMatcher.TOO_FAR, m.refusalKey);
        assertEquals(12, m.gap, 0.01);
    }

    @Test
    public void aStretchWhereTheLanesPartIsRefusedWithItsLength() {
        List<MapNode> b = line(100, 0, -2.5, 21);
        for (MapNode q : b) if (q.x > 35 && q.x < 65) q.z = -15;
        LaneMatcher.Match m = LaneMatcher.match(line(0, 100, 2.5, 21), b, null);
        assertEquals(LaneMatcher.TOO_FAR, m.refusalKey);
        assertTrue(m.gap > 8);
        assertTrue(m.length > 10);
    }

    @Test
    public void aTenMetreTailIsAccepted() {
        LaneMatcher.Match m = LaneMatcher.match(line(0, 110, 2.5, 12), line(100, 0, -2.5, 11), null);
        assertNull(m.refusalKey);
    }

    @Test
    public void aThirtyMetreTailIsRefusedWithItsLaneAndLength() {
        LaneMatcher.Match m = LaneMatcher.match(line(0, 100, 2.5, 11), line(130, 0, -2.5, 14), null);
        assertEquals(LaneMatcher.TAIL, m.refusalKey);
        assertEquals(2, m.lane);
        assertEquals(30, m.length, 0.5);
    }

    @Test
    public void heightsAreTheMeanOfBothLanes() {
        List<MapNode> a = line(0, 100, 2.5, 11), b = line(100, 0, -2.5, 11);
        for (MapNode q : a) q.y = 10;
        for (MapNode q : b) q.y = 20;
        for (double[] mid : LaneMatcher.match(a, b, null).midpoints()) assertEquals(15, mid[1], 1e-9);
    }

    @Test
    public void groundIsKnownOnlyWhereBothLanesLieOnTheTerrain() {
        List<MapNode> a = line(0, 100, 2.5, 11), b = line(100, 0, -2.5, 11);
        LaneMatcher.Match m = LaneMatcher.match(a, b, (x, z) -> 0);
        assertTrue(m.onGround(m.size() / 2));
        for (MapNode q : b) q.y = 5;
        m = LaneMatcher.match(a, b, (x, z) -> 0);
        assertFalse(m.onGround(m.size() / 2));
    }

    @Test
    public void lanesMeetingAtOneJunctionNodeAtEachEndPair() {
        MapNode j1 = n(-10, 0), j2 = n(110, 0);
        List<MapNode> a = line(0, 100, 2.5, 11), b = line(100, 0, -2.5, 31);
        a.add(0, j1);
        a.add(j2);
        b.add(0, j2);
        b.add(j1);
        assertNull(LaneMatcher.match(a, b, null).refusalKey);
    }
}
