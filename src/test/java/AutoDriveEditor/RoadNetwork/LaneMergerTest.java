package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.Classes.Links.NetworkEdit;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.*;

import static org.junit.Assert.*;

/** Merge into two-way: the merged path, its ends and anchors (spec 2026-12-01-merge-parallel-one-ways, 3.3 to 3.6). */
public class LaneMergerTest {

    private static final double MAX = 12;
    private static final AutoDriveEditor.Classes.Util_Classes.TurnLimit TURN = AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(AdaptiveSpacing.MAX_TURN_DEGREES);
    private final LinkedList<MapNode> network = new LinkedList<>();

    private MapNode node(double x, double z) { return node(x, 0, z); }

    private MapNode node(double x, double y, double z) {
        MapNode n = new MapNode(network.size() + 1, x, y, z, MapNode.NODE_FLAG_REGULAR, false);
        network.add(n);
        return n;
    }

    private static void link(LinkType type, MapNode... chain) {
        for (int i = 0; i + 1 < chain.length; i++) LinkKinds.set(chain[i], chain[i + 1], type);
    }

    private static void link(LinkType type, List<MapNode> chain) { link(type, chain.toArray(new MapNode[0])); }

    private List<MapNode> line(double x0, double z0, double x1, double z1, int count) {
        List<MapNode> l = new ArrayList<>();
        for (int i = 0; i < count; i++) l.add(node(x0 + (x1 - x0) * i / (count - 1), z0 + (z1 - z0) * i / (count - 1)));
        return l;
    }

    private List<MapNode> arc(double r, double fromDeg, double toDeg, int count) {
        List<MapNode> l = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double a = Math.toRadians(fromDeg + (toDeg - fromDeg) * i / (count - 1));
            l.add(node(r * Math.cos(a), r * Math.sin(a)));
        }
        return l;
    }

    private LaneMergePlan plan(Collection<MapNode> selection) {
        return LaneMerger.plan(network, selection, MAX, null, TURN);
    }

    private static List<MapNode> all(List<MapNode> a, List<MapNode> b) {
        List<MapNode> s = new ArrayList<>(a);
        s.addAll(b);
        return s;
    }

    private static List<MapNode> with(List<MapNode> l, MapNode first, MapNode last) {
        List<MapNode> out = new ArrayList<>();
        if (first != null) out.add(first);
        out.addAll(l);
        if (last != null) out.add(last);
        return out;
    }

    // a junction with a two-way road leaving in the given direction
    private MapNode junction(double x, double z, double dx, double dz) {
        MapNode j = node(x, z);
        link(LinkType.TWO_WAY, j, node(x + dx, z + dz));
        return j;
    }

    // ---- the midline (AC1, AC2)

    // AC1: away from the ends, each new node is the mean of its closest points on the two lanes' curves
    private static void assertOnMidline(LaneMergePlan p, List<MapNode> laneA, List<MapNode> laneB, double margin) {
        assertOnMidline(p, laneA, laneB, margin, 0.10);
    }

    private static void assertOnMidline(LaneMergePlan p, List<MapNode> laneA, List<MapNode> laneB, double margin, double tolerance) {
        LaneMatcher.Samples sa = LaneMatcher.sample(laneA, null), sb = LaneMatcher.sample(laneB, null);
        MapNode[] ends = {laneA.get(0), laneA.get(laneA.size() - 1), laneB.get(0), laneB.get(laneB.size() - 1)};
        int checked = 0;
        for (LaneMergePlan.Span s : p.spans) {
            for (double[] q : s.created) {
                boolean nearEnd = false;
                for (MapNode e : ends) nearEnd |= Math.hypot(q[0] - e.x, q[2] - e.z) < margin;
                if (nearEnd) continue;
                Point2D a = closest(sa, q), b = closest(sb, q);
                double mx = (a.getX() + b.getX()) / 2, mz = (a.getY() + b.getY()) / 2;
                assertEquals("node at " + q[0] + ", " + q[2], 0, Math.hypot(q[0] - mx, q[2] - mz), tolerance);
                checked++;
            }
        }
        assertTrue(checked > 0);
    }

    private static Point2D closest(LaneMatcher.Samples s, double[] q) {
        double best = Double.MAX_VALUE;
        Point2D at = null;
        for (int i = 0; i + 1 < s.size(); i++) {
            double x0 = s.x[i], z0 = s.z[i], dx = s.x[i + 1] - x0, dz = s.z[i + 1] - z0, l2 = dx * dx + dz * dz;
            double t = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((q[0] - x0) * dx + (q[2] - z0) * dz) / l2));
            double fx = x0 + t * dx, fz = z0 + t * dz, d = Math.hypot(q[0] - fx, q[2] - fz);
            if (d < best) {
                best = d;
                at = new Point2D.Double(fx, fz);
            }
        }
        return at;
    }

    private static void assertSpacing(LaneMergePlan p) {
        for (LaneMergePlan.Span s : p.spans) {
            List<Point2D> c = s.chain();
            for (int i = 0; i + 1 < c.size(); i++) {
                double d = c.get(i).distance(c.get(i + 1));
                assertTrue("link " + d, d <= MAX + 1e-6 && d >= AdaptiveSpacing.MIN_SPACING - 1e-6);
            }
        }
    }

    @Test
    public void straightLanesBetweenTwoJunctionsMergeOnTheirMidline() {
        MapNode j1 = junction(-10, 0, -20, 0), j2 = junction(110, 0, 20, 0);
        List<MapNode> a = line(0, 2.5, 100, 2.5, 11), b = line(100, -2.5, 0, -2.5, 31);
        link(LinkType.ONE_WAY, with(a, j1, j2));
        link(LinkType.ONE_WAY, with(b, j2, j1));
        LaneMergePlan p = plan(all(a, b));
        assertNull(p.refusalKey);
        assertEquals(1, p.spans.size());
        assertSame(j1, p.spans.get(0).first);
        assertSame(j2, p.spans.get(0).last);
        assertEquals(42, p.removed.size());
        assertOnMidline(p, with(a, j1, j2), with(b, j2, j1), 16);
        assertSpacing(p);
        for (LaneMergePlan.Span s : p.spans) for (double[] q : s.created) if (q[0] > 16 && q[0] < 84) assertEquals(0, q[2], 0.10);
    }

    @Test
    public void concentricArcsWithOneToFiveNodeCountsMergeOnTheirMidlineUnderTheTurnLimit() {
        MapNode j1 = junction(42.5, -10, 0, -20), j2 = junction(-10, 42.5, -20, 0);
        List<MapNode> a = arc(40, 0, 90, 10), b = arc(45, 90, 0, 50);
        link(LinkType.ONE_WAY, with(a, j1, j2));
        link(LinkType.ONE_WAY, with(b, j2, j1));
        LaneMergePlan p = plan(all(a, b));
        assertNull(p.refusalKey);
        assertOnMidline(p, with(a, j1, j2), with(b, j2, j1), 16);
        assertSpacing(p);
        for (LaneMergePlan.Span s : p.spans) {
            List<Point2D> c = s.chain();
            for (int i = 1; i + 1 < c.size(); i++) {
                assertTrue(AdaptiveSpacing.turnDegrees(c.get(i - 1), c.get(i), c.get(i + 1)) < TURN.straightDegrees() + 1e-6);
            }
        }
    }

    @Test
    public void lanesOfUnequalLengthMerge() {
        MapNode j1 = junction(-10, 0, -20, 0), j2 = junction(120, 0, 20, 0);
        List<MapNode> a = line(0, 2.5, 110, 2.5, 12), b = line(100, -2.5, 0, -2.5, 11);
        link(LinkType.ONE_WAY, with(a, j1, j2));
        link(LinkType.ONE_WAY, with(b, j2, j1));
        LaneMergePlan p = plan(all(a, b));
        assertNull(p.refusalKey);
        assertOnMidline(p, with(a, j1, j2), with(b, j2, j1), 20);
    }

    // ---- ends (3.4, AC5)

    @Test
    public void lanesLeavingAMainRoadAtTwoLinkedNodesEndAtOneOfThemAndMoveNothing() {
        MapNode m0 = node(-30, 0), pNode = node(-2.5, 0), q = node(2.5, 0), m3 = node(30, 0);
        link(LinkType.TWO_WAY, m0, pNode, q, m3);
        MapNode far = junction(0, 110, 0, 20);
        List<MapNode> a = line(-2.5, 5, -2.5, 100, 11), b = line(2.5, 100, 2.5, 5, 11);
        link(LinkType.ONE_WAY, with(a, pNode, far));
        link(LinkType.ONE_WAY, with(b, far, q));
        LaneMergePlan p = plan(all(a, b));
        assertNull(p.refusalKey);
        assertTrue(p.merges.isEmpty());
        assertEquals(0, p.endsMerged);
        assertSame(pNode, p.spans.get(0).first);
        assertSame(far, p.spans.get(p.spans.size() - 1).last);
        assertFalse(p.removed.contains(q));
    }

    @Test
    public void lanesEndingAtTwoUnrelatedRoadsMergeTheirEndNodes() {
        MapNode r1 = junction(-2.5, 0, -20, 0), r2 = junction(2.5, 0, 20, 0);
        MapNode far = junction(0, 110, 0, 20);
        List<MapNode> a = line(-2.5, 5, -2.5, 100, 11), b = line(2.5, 100, 2.5, 5, 11);
        link(LinkType.ONE_WAY, with(a, r1, far));
        link(LinkType.ONE_WAY, with(b, far, r2));
        LaneMergePlan p = plan(all(a, b));
        assertNull(p.refusalKey);
        assertEquals(1, p.endsMerged);
        assertEquals(1, p.merges.size());
        assertSame(r2, p.merges.get(0)[0]);
        assertSame(r1, p.merges.get(0)[1]);
    }

    @Test
    public void twoDestinationsAtOneEndAreRefused() {
        MapNode r1 = junction(-2.5, 0, -20, 0), r2 = junction(2.5, 0, 20, 0);
        r1.createMapMarker("West", "All");
        r2.createMapMarker("East", "All");
        MapNode far = junction(0, 110, 0, 20);
        List<MapNode> a = line(-2.5, 5, -2.5, 100, 11), b = line(2.5, 100, 2.5, 5, 11);
        link(LinkType.ONE_WAY, with(a, r1, far));
        link(LinkType.ONE_WAY, with(b, far, r2));
        assertEquals(LaneMerger.TWO_MARKERS, plan(all(a, b)).refusalKey);
    }

    // ---- inner anchors (3.5, AC6)

    @Test
    public void sideRoadsAndDestinationsMoveOntoTheMidlineAsTheSameNodes() {
        MapNode j1 = junction(-10, 0, -20, 0), j2 = junction(110, 0, 20, 0);
        List<MapNode> a = line(0, 2.5, 100, 2.5, 11), b = line(100, -2.5, 0, -2.5, 11);
        link(LinkType.ONE_WAY, with(a, j1, j2));
        link(LinkType.ONE_WAY, with(b, j2, j1));
        MapNode side = node(30, 30);
        link(LinkType.TWO_WAY, a.get(3), side);
        b.get(3).createMapMarker("Farm", "All"); // x = 70
        List<MapNode> selection = all(a, b);
        selection.remove(a.get(3)); // a double-click stops at the junction
        LaneMergePlan p = plan(selection);
        assertNull(p.refusalKey);
        assertEquals(2, p.anchors);
        assertEquals(0, p.moves.get(a.get(3))[2], 0.01);
        assertEquals(30, p.moves.get(a.get(3))[0], 0.01);
        assertEquals(0, p.moves.get(b.get(3))[2], 0.01);
        assertFalse(p.removed.contains(a.get(3)));
        assertFalse(p.removed.contains(b.get(3)));
        assertEquals(3, p.spans.size());
        NetworkEdit.mergeLanes(network, p);
        assertTrue(network.contains(a.get(3)));
        assertTrue(a.get(3).outgoing.contains(side) && side.outgoing.contains(a.get(3)));
        assertEquals("Farm", b.get(3).getMarkerName());
        assertEquals(0, b.get(3).z, 0.01);
    }

    @Test
    public void aRoadCrossingBothLanesBecomesOneCrossroads() {
        MapNode j1 = junction(-10, 0, -20, 0), j2 = junction(110, 0, 20, 0);
        List<MapNode> a = line(0, 2.5, 100, 2.5, 11), b = line(100, -2.5, 0, -2.5, 11);
        link(LinkType.ONE_WAY, with(a, j1, j2));
        link(LinkType.ONE_WAY, with(b, j2, j1));
        MapNode north = node(50, 30), south = node(50, -30);
        link(LinkType.TWO_WAY, north, a.get(5));
        link(LinkType.TWO_WAY, b.get(5), south);
        LaneMergePlan p = plan(all(a, b));
        assertNull(p.refusalKey);
        assertEquals(1, p.anchors);
        assertEquals(1, p.merges.size());
        NetworkEdit.mergeLanes(network, p);
        MapNode cross = network.contains(a.get(5)) ? a.get(5) : b.get(5);
        assertTrue(cross.outgoing.contains(north) && cross.outgoing.contains(south));
        assertEquals(4, new PathWalk(network).neighbours(cross).size());
    }

    // ---- attributes (3.6, AC3, AC9)

    @Test
    public void everyLinkOfTheMergedPathIsTwoWayAndNoLaneLinkRemains() {
        MapNode j1 = junction(-10, 0, -20, 0), j2 = junction(110, 0, 20, 0);
        List<MapNode> a = line(0, 2.5, 100, 2.5, 11), b = line(100, -2.5, 0, -2.5, 11);
        link(LinkType.ONE_WAY, with(a, j1, j2));
        link(LinkType.ONE_WAY, with(b, j2, j1));
        NetworkEdit edit = NetworkEdit.mergeLanes(network, plan(all(a, b)));
        PathWalk walk = new PathWalk(network);
        List<MapNode> chain = walk.fromNode(edit.getCreatedNodes().get(0)).chain;
        assertTrue(chain.contains(j1) && chain.contains(j2));
        for (int i = 0; i + 1 < chain.size(); i++) assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(chain.get(i), chain.get(i + 1)));
        for (MapNode n : all(a, b)) assertFalse(network.contains(n));
    }

    @Test
    public void secondaryWinsAndOtherFlagsMustMatch() {
        MapNode j1 = junction(-10, 0, -20, 0), j2 = junction(110, 0, 20, 0);
        List<MapNode> a = line(0, 2.5, 100, 2.5, 11), b = line(100, -2.5, 0, -2.5, 11);
        link(LinkType.ONE_WAY, with(a, j1, j2));
        link(LinkType.ONE_WAY, with(b, j2, j1));
        for (MapNode n : b) n.flag = MapNode.NODE_FLAG_SUBPRIO;
        assertEquals(MapNode.NODE_FLAG_SUBPRIO, plan(all(a, b)).flag);
        a.get(4).flag = 8;
        assertEquals(LaneMerger.FLAGS, plan(all(a, b)).refusalKey);
    }

    @Test
    public void heightsFollowTheTerrainOnTheGroundAndTheLanesOnABridge() {
        MapNode j1 = junction(-10, 0, -20, 0), j2 = junction(110, 0, 20, 0);
        List<MapNode> a = line(0, 2.5, 100, 2.5, 11), b = line(100, -2.5, 0, -2.5, 11);
        link(LinkType.ONE_WAY, with(a, j1, j2));
        link(LinkType.ONE_WAY, with(b, j2, j1));
        PathResampler.Terrain terrain = (x, z) -> 0.01 * x;
        for (MapNode n : all(a, b)) n.y = 0.01 * n.x;
        for (MapNode n : new MapNode[]{j1, j2}) n.y = 0.01 * n.x;
        LaneMergePlan ground = LaneMerger.plan(network, all(a, b), MAX, terrain, TURN);
        for (double[] q : ground.spans.get(0).created) assertEquals(0.01 * q[0], q[1], 1e-9);
        for (MapNode n : all(a, b)) n.y = 5 + 0.01 * n.x;
        LaneMergePlan bridge = LaneMerger.plan(network, all(a, b), MAX, terrain, TURN);
        for (double[] q : bridge.spans.get(0).created) if (q[0] > 16 && q[0] < 84) assertEquals(5 + 0.01 * q[0], q[1], 0.05);
    }

    // ---- the turnaround (3.1, AC5)

    @Test
    public void aDeselectedTurnBecomesAClosedTurnaroundLoop() {
        MapNode j = junction(-10, 0, -20, 0);
        List<MapNode> a = line(0, 3, 100, 3, 11), b = line(100, -3, 0, -3, 11);
        MapNode t1 = node(104, 3), ta = node(108, 2), tb = node(108, -2), t2 = node(104, -3);
        link(LinkType.ONE_WAY, with(a, j, t1));
        link(LinkType.ONE_WAY, t1, ta, tb, t2);
        link(LinkType.ONE_WAY, with(b, t2, j));
        LaneMergePlan p = plan(all(a, b));
        assertNull(p.refusalKey);
        assertEquals(1, p.endsMerged);
        NetworkEdit.mergeLanes(network, p);
        MapNode keeper = network.contains(t1) ? t1 : t2;
        assertTrue(reachable(keeper, ta) && reachable(ta, keeper) && reachable(j, keeper) && reachable(keeper, j));
    }

    // ---- every former connection stays drivable (AC4, AC8)

    private static boolean reachable(MapNode from, MapNode to) {
        Deque<MapNode> queue = new ArrayDeque<>(Collections.singleton(from));
        Set<MapNode> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        seen.add(from);
        while (!queue.isEmpty()) {
            MapNode u = queue.poll();
            if (u == to) return true;
            for (MapNode v : u.outgoing) if (seen.add(v)) queue.add(v);
        }
        return false;
    }

    private void assertConnectionsKept(List<MapNode> selection, List<MapNode> outside) {
        Map<MapNode, Set<MapNode>> before = new IdentityHashMap<>();
        for (MapNode x : outside) {
            Set<MapNode> r = Collections.newSetFromMap(new IdentityHashMap<>());
            for (MapNode y : outside) if (reachable(x, y)) r.add(y);
            before.put(x, r);
        }
        Map<MapNode, double[]> positions = new IdentityHashMap<>();
        for (MapNode n : network) positions.put(n, new double[]{n.x, n.y, n.z});
        LaneMergePlan p = plan(selection);
        assertNull(p.refusalKey);
        NetworkEdit.mergeLanes(network, p);
        for (MapNode x : outside) {
            if (!network.contains(x)) continue;
            for (MapNode y : before.get(x)) {
                MapNode target = y;
                for (MapNode[] m : p.merges) if (m[0] == y) target = m[1];
                assertTrue(reachable(x, target));
            }
        }
        // nodes off the lanes keep their positions
        Set<MapNode> lane = Collections.newSetFromMap(new IdentityHashMap<>());
        for (List<MapNode> l : p.lanes) lane.addAll(l);
        for (MapNode n : network) {
            if (lane.contains(n) || !positions.containsKey(n)) continue;
            assertArrayEquals(positions.get(n), new double[]{n.x, n.y, n.z}, 0);
        }
    }

    @Test
    public void connectionsSurviveOnAMainRoadWithASideRoadOnEachLane() {
        MapNode m0 = node(-30, 0), pNode = node(-2.5, 0), q = node(2.5, 0), m3 = node(30, 0);
        link(LinkType.TWO_WAY, m0, pNode, q, m3);
        MapNode far = junction(0, 110, 0, 20);
        MapNode farRoad = far.outgoing.get(0);
        List<MapNode> a = line(-2.5, 5, -2.5, 100, 11), b = line(2.5, 100, 2.5, 5, 11);
        link(LinkType.ONE_WAY, with(a, pNode, far));
        link(LinkType.ONE_WAY, with(b, far, q));
        MapNode west = node(-40, 40), east = node(40, 70);
        link(LinkType.ONE_WAY, a.get(3), west);
        link(LinkType.ONE_WAY, east, b.get(3));
        List<MapNode> selection = all(a, b);
        selection.remove(a.get(3));
        selection.remove(b.get(3));
        assertConnectionsKept(selection, Arrays.asList(m0, pNode, q, m3, far, farRoad, west, east));
    }

    @Test
    public void connectionsSurviveWhenTheEndNodesMerge() {
        MapNode r1 = junction(-2.5, 0, -20, 0), r2 = junction(2.5, 0, 20, 0);
        MapNode w = r1.outgoing.get(0), e = r2.outgoing.get(0);
        MapNode far = junction(0, 110, 0, 20);
        List<MapNode> a = line(-2.5, 5, -2.5, 100, 11), b = line(2.5, 100, 2.5, 5, 11);
        link(LinkType.ONE_WAY, with(a, r1, far));
        link(LinkType.ONE_WAY, with(b, far, r2));
        assertConnectionsKept(all(a, b), Arrays.asList(r1, r2, w, e, far, far.outgoing.get(0)));
    }

    // ---- a moved anchor lies on the curve, not on the recording's jitter

    @Test
    public void aSideRoadJunctionOnJitteredLanesLiesOnTheCurveAndLeavesTheSpacingAlone() {
        Random r = new Random(5);
        MapNode j1 = junction(-8, 0, -22, -4), j2 = junction(104, 0, 20, 0);
        List<MapNode> a = new ArrayList<>(), b = new ArrayList<>();
        for (double x = 2; x < 96; x += 3.5 + r.nextDouble()) a.add(node(x, 2.5 + (r.nextDouble() - 0.5) * 0.5));
        for (double x = 95; x > 3; x -= 5.5 + r.nextDouble()) b.add(node(x, -2.5 + (r.nextDouble() - 0.5) * 0.5));
        link(LinkType.ONE_WAY, with(a, j1, j2));
        link(LinkType.ONE_WAY, with(b, j2, j1));
        MapNode junction = a.get(a.size() / 3), side = node(junction.x - 8, junction.z + 22);
        link(LinkType.TWO_WAY, junction, side);
        List<MapNode> selection = all(a, b);
        selection.remove(junction);
        LaneMergePlan p = LaneMerger.plan(network, selection, MAX, null, AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(10.2));
        assertNull(p.refusalKey);
        double[] at = p.moves.get(junction);
        // around it the links keep a road's spacing (no bunching to absorb a kink), and the turn
        // at the junction stays under the Target speed's limit
        List<Point2D> chain = new ArrayList<>();
        for (LaneMergePlan.Span s : p.spans) {
            List<Point2D> c = s.chain();
            chain.addAll(chain.isEmpty() ? c : c.subList(1, c.size()));
        }
        for (int i = 0; i + 1 < chain.size(); i++) {
            Point2D u = chain.get(i), v = chain.get(i + 1);
            if (Math.abs(u.getX() - at[0]) < 10 && Math.abs(v.getX() - at[0]) < 10) assertTrue("link " + u.distance(v), u.distance(v) > 4);
        }
        for (int i = 1; i + 1 < chain.size(); i++) {
            if (Math.abs(chain.get(i).getX() - at[0]) < 1e-9) {
                assertTrue(AdaptiveSpacing.turnDegrees(chain.get(i - 1), chain.get(i), chain.get(i + 1)) < 10.2);
            }
        }
    }

    // ---- a straight two-node lane against a dense arc (bug, Les Alpes, 2026-12-01)

    // lane A: one straight one-way link from (0, 0) to (length, 0); lane B: 20 nodes back, bowing out to 3 + bulge metres
    private List<List<MapNode>> straightAndArc(double length, double bulge) {
        List<MapNode> a = Arrays.asList(node(0, 0), node(length, 0));
        List<MapNode> b = new ArrayList<>();
        for (int i = 0; i < 20; i++) b.add(node(length - length * i / 19, -3 - bulge * Math.sin(Math.PI * i / 19)));
        link(LinkType.ONE_WAY, a);
        link(LinkType.ONE_WAY, b);
        return Arrays.asList(a, b);
    }

    @Test
    public void aShortStraightLaneAndAnArcMergeOnTheirMidlineNotOnAChord() {
        for (double length : new double[]{25, 35, 60}) {
            network.clear();
            List<List<MapNode>> lanes = straightAndArc(length, 4);
            // the straight lane first: its end nodes are the ones kept, as in the reported case
            LaneMergePlan p = plan(all(lanes.get(0), lanes.get(1)));
            assertNull(p.refusalKey);
            assertTrue("length " + length + ": " + p.createdCount() + " new nodes", p.createdCount() >= 3);
            // in the middle the path runs halfway between the lanes, 3.5 m from the straight one
            double best = Double.MAX_VALUE, z = 0;
            for (LaneMergePlan.Span s : p.spans) {
                for (Point2D q : s.chain()) {
                    if (Math.abs(q.getX() - length / 2) < best) {
                        best = Math.abs(q.getX() - length / 2);
                        z = q.getY();
                    }
                }
            }
            assertEquals("length " + length, -3.5, z, 0.4);
            // past the easing at each end (a quarter of a short midline) and the step to the first midpoint
            // lanes up to 30 degrees apart: the mean of the closest points and the matched pairs' mean differ a little
            assertOnMidline(p, lanes.get(0), lanes.get(1), length / 4 + 2 * LaneMerger.MID_STEP, 0.25);
        }
    }

    @Test
    public void anArcBowingMoreThanTheGapAwayIsRefusedWithTheGap() {
        List<List<MapNode>> lanes = straightAndArc(35, 7);
        LaneMergePlan p = plan(all(lanes.get(0), lanes.get(1)));
        assertEquals(LaneMatcher.TOO_FAR, p.refusalKey);
        assertEquals("10.0", p.refusalArgs.get("{gap}"));
    }

    @Test
    public void twoDeadEndsMergeHalfwayBetweenThemSinceNoRoadHoldsThem() {
        List<List<MapNode>> lanes = straightAndArc(35, 4);
        LaneMergePlan p = plan(all(lanes.get(0), lanes.get(1)));
        assertNull(p.refusalKey);
        assertEquals(2, p.endsMerged);
        MapNode start = p.spans.get(0).first, end = p.spans.get(p.spans.size() - 1).last;
        assertArrayEquals(new double[]{0, 0, -1.5}, p.moves.get(start), 1e-9);
        assertArrayEquals(new double[]{35, 0, -1.5}, p.moves.get(end), 1e-9);
        assertEquals(-1.5, p.spans.get(0).firstAt[2], 1e-9);
    }

    @Test
    public void anEndNodeOnARoadStaysWhereItIs() {
        MapNode r1 = junction(-2.5, 0, -20, 0), r2 = junction(2.5, 0, 20, 0);
        MapNode far = junction(0, 110, 0, 20);
        List<MapNode> a = line(-2.5, 5, -2.5, 100, 11), b = line(2.5, 100, 2.5, 5, 11);
        link(LinkType.ONE_WAY, with(a, r1, far));
        link(LinkType.ONE_WAY, with(b, far, r2));
        LaneMergePlan p = plan(all(a, b));
        assertFalse(p.moves.containsKey(r1));
        assertFalse(p.moves.containsKey(r2));
    }
}
