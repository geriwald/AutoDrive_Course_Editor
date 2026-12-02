package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.Classes.Curves.CatmullRom;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.*;

import static org.junit.Assert.*;

/** The resample planner: which nodes stay, and where the new ones go (spec 2026-12-01-resample-path). */
public class PathResamplerTest {

    private static final double MAX = 12;
    private final List<MapNode> network = new ArrayList<>();

    private MapNode node(double x, double z) { return node(x, 0, z); }

    private MapNode node(double x, double y, double z) {
        MapNode n = new MapNode(network.size() + 1, x, y, z, MapNode.NODE_FLAG_REGULAR, false);
        network.add(n);
        return n;
    }

    private static void link(LinkType type, MapNode... chain) {
        for (int i = 0; i + 1 < chain.length; i++) LinkKinds.set(chain[i], chain[i + 1], type);
    }

    private ResamplePlan plan(Collection<MapNode> selection) {
        return PathResampler.plan(network, selection, MAX, null);
    }

    private ResamplePlan planAll() { return plan(network); }

    // an arc of old nodes every `step` degrees, radius r, centred on the origin
    private MapNode[] arc(double r, int count, double step) {
        MapNode[] n = new MapNode[count];
        for (int i = 0; i < count; i++) {
            double a = Math.toRadians(i * step);
            n[i] = node(r * Math.cos(a), r * Math.sin(a));
        }
        return n;
    }

    private static Set<MapNode> anchorsOf(ResamplePlan plan) {
        Set<MapNode> anchors = new HashSet<>();
        for (ResamplePlan.Span s : plan.spans) { anchors.add(s.first); anchors.add(s.last); }
        return anchors;
    }

    private static Set<MapNode> removedOf(ResamplePlan plan) {
        Set<MapNode> removed = new HashSet<>();
        for (ResamplePlan.Span s : plan.spans) removed.addAll(s.removed);
        return removed;
    }

    // ---- anchors (spec 3.1)

    @Test
    public void theEndsOfAPathStayAndItsInsideIsReplaced() {
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.ONE_WAY, n);
        ResamplePlan p = planAll();
        assertEquals(1, p.spans.size());
        assertSame(n[0], p.spans.get(0).first);
        assertSame(n[8], p.spans.get(0).last);
        assertEquals(new HashSet<>(Arrays.asList(n).subList(1, 8)), removedOf(p));
    }

    @Test
    public void aJunctionIsAnAnchorAndIsNotRemoved() {
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.TWO_WAY, n);
        MapNode side = node(n[4].x + 10, n[4].z);
        link(LinkType.TWO_WAY, n[4], side);
        ResamplePlan p = planAll();
        assertTrue(anchorsOf(p).contains(n[4]));
        assertFalse(removedOf(p).contains(n[4]));
    }

    @Test
    public void aDestinationIsAnAnchor() {
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.ONE_WAY, n);
        n[3].createMapMarker("Farm", "All");
        ResamplePlan p = planAll();
        assertTrue(anchorsOf(p).contains(n[3]));
        assertEquals(2, p.spans.size());
    }

    @Test
    public void aFlagChangeIsAnAnchorOnBothSides() {
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.ONE_WAY, n);
        for (int i = 5; i < 9; i++) n[i].flag = MapNode.NODE_FLAG_SUBPRIO;
        ResamplePlan p = planAll();
        assertTrue(anchorsOf(p).contains(n[4]));
        assertTrue(anchorsOf(p).contains(n[5]));
        for (ResamplePlan.Span s : p.spans) {
            if (s.first == n[0]) assertEquals(MapNode.NODE_FLAG_REGULAR, s.flag);
            if (s.last == n[8]) assertEquals(MapNode.NODE_FLAG_SUBPRIO, s.flag);
        }
    }

    @Test
    public void otherAutoDriveFlagBitsAreAnchorsToo() {
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.ONE_WAY, n);
        n[4].flag = 8; // field point
        ResamplePlan p = planAll();
        assertFalse(removedOf(p).contains(n[4]));
        // its neighbours have another flag: they stay too, and the short links around it need no node
        assertFalse(removedOf(p).contains(n[3]));
        assertFalse(removedOf(p).contains(n[5]));
        assertTrue(removedOf(p).contains(n[1]));
    }

    @Test
    public void aLinkTypeChangeIsAnAnchor() {
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.ONE_WAY, n[0], n[1], n[2], n[3], n[4]);
        link(LinkType.TWO_WAY, n[4], n[5], n[6], n[7], n[8]);
        ResamplePlan p = planAll();
        assertTrue(anchorsOf(p).contains(n[4]));
        for (ResamplePlan.Span s : p.spans) {
            if (s.first == n[0] || s.last == n[0]) assertEquals(LinkType.ONE_WAY, s.type);
            if (s.first == n[8] || s.last == n[8]) assertEquals(LinkType.TWO_WAY, s.type);
        }
    }

    @Test
    public void aDirectionChangeIsAnAnchor() {
        // n0 -> n4 <- n8 has no way out at n4, so PathWalk stops there anyway; a reverse half
        // keeps a way in and out: n0 -> n4 forward, then n4 -> n8 reversing
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.ONE_WAY, n[0], n[1], n[2], n[3], n[4]);
        link(LinkType.REVERSE, n[4], n[5], n[6], n[7], n[8]);
        assertTrue(anchorsOf(planAll()).contains(n[4]));
    }

    @Test
    public void aSharpCornerIsAnAnchor() {
        MapNode a = node(0, 0), b = node(10, 0), c = node(20, 0), d = node(20, 10), e = node(20, 20);
        link(LinkType.ONE_WAY, a, b, c, d, e);
        ResamplePlan p = planAll();
        assertTrue(anchorsOf(p).contains(c));
        // both sides stay straight: a corner is kept as a corner
        for (ResamplePlan.Span s : p.spans) {
            for (double[] q : s.created) {
                assertTrue(Math.abs(q[2]) < 1e-9 || Math.abs(q[0] - 20) < 1e-9);
            }
        }
    }

    @Test
    public void aGentleBendIsNotAnAnchor() {
        MapNode a = node(0, 0), b = node(10, 0), c = node(20, 5), d = node(30, 10);
        link(LinkType.ONE_WAY, a, b, c, d);
        ResamplePlan p = planAll();
        assertEquals(1, p.spans.size());
        assertEquals(new HashSet<>(Arrays.asList(b, c)), removedOf(p));
    }

    @Test
    public void aNodeWithACheckFindingOrALongLinkIsNotAnAnchor() {
        MapNode a = node(0, 0), b = node(40, 0), c = node(80, 0);
        link(LinkType.ONE_WAY, a, b, c);
        assertTrue(removedOf(planAll()).contains(b));
    }

    @Test
    public void theSelectionBoundaryIsAnAnchorAndNodesOutsideStay() {
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.ONE_WAY, n);
        ResamplePlan p = plan(Arrays.asList(n[0], n[1], n[2], n[3], n[4]));
        assertEquals(1, p.spans.size());
        assertSame(n[0], p.spans.get(0).first);
        assertSame(n[4], p.spans.get(0).last);
        assertEquals(new HashSet<>(Arrays.asList(n[1], n[2], n[3])), removedOf(p));
    }

    @Test
    public void aLoopWithoutAnchorKeepsOneNode() {
        MapNode[] n = arc(30, 12, 30);
        link(LinkType.ONE_WAY, n);
        LinkKinds.set(n[11], n[0], LinkType.ONE_WAY);
        ResamplePlan p = planAll();
        assertEquals(1, p.spans.size());
        ResamplePlan.Span s = p.spans.get(0);
        assertSame(s.first, s.last);
        assertEquals(11, s.removed.size());
        // the new loop is still round: every new node at the radius
        for (double[] q : s.created) assertEquals(30, Math.hypot(q[0], q[2]), 0.3);
    }

    @Test
    public void aLoopWithADestinationKeepsOnlyThatNode() {
        MapNode[] n = arc(30, 12, 30);
        link(LinkType.ONE_WAY, n);
        LinkKinds.set(n[11], n[0], LinkType.ONE_WAY);
        n[5].createMapMarker("Silo", "All");
        ResamplePlan p = planAll();
        assertEquals(1, p.spans.size());
        assertSame(n[5], p.spans.get(0).first);
        assertSame(n[5], p.spans.get(0).last);
    }

    // ---- geometry (AC1 to AC3, AC8)

    @Test
    public void newNodesLieOnTheCurveThroughTheOldNodes() {
        MapNode[] n = {node(0, 0), node(9, 3), node(15, 11), node(17, 23), node(25, 31), node(40, 33)};
        link(LinkType.ONE_WAY, n);
        ResamplePlan.Span s = planAll().spans.get(0);
        List<Point2D> pts = new ArrayList<>();
        for (MapNode m : n) pts.add(new Point2D.Double(m.x, m.z));
        CatmullRom spline = new CatmullRom(pts, CatmullRom.reflect(pts.get(0), pts.get(1)),
                CatmullRom.reflect(pts.get(5), pts.get(4)));
        List<Point2D> dense = new ArrayList<>();
        for (int k = 0; k < spline.segments(); k++) for (int j = 0; j <= 10000; j++) dense.add(spline.at(k, j / 10000.0));
        for (double[] q : s.created) {
            double best = Double.MAX_VALUE;
            for (Point2D d : dense) best = Math.min(best, d.distance(q[0], q[2]));
            assertTrue("off the curve by " + best, best < 0.01);
        }
    }

    @Test
    public void turnsStayUnderFiveDegreesAndLinksWithinTheLimits() {
        MapNode[] n = arc(25, 10, 10);
        link(LinkType.ONE_WAY, n);
        ResamplePlan.Span s = planAll().spans.get(0);
        List<Point2D> chain = s.chain();
        for (int i = 1; i < chain.size(); i++) {
            double gap = chain.get(i).distance(chain.get(i - 1));
            assertTrue(gap <= MAX + 1e-6);
            assertTrue(gap >= AdaptiveSpacing.MIN_SPACING - 1e-6);
            if (i + 1 < chain.size()) assertTrue(AdaptiveSpacing.turnDegrees(chain.get(i - 1), chain.get(i), chain.get(i + 1)) < 5);
        }
    }

    @Test
    public void aTargetSpeedAllowsWiderTurnsAndFewerNodes() {
        MapNode[] n = arc(25, 10, 10);
        link(LinkType.ONE_WAY, n);
        int noLimit = planAll().spans.get(0).created.size();
        double fifty = AutoDriveEditor.Classes.Util_Classes.TargetSpeed.maxTurnDegrees(50);
        ResamplePlan.Span s = PathResampler.plan(network, network, MAX, null, AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(fifty)).spans.get(0);
        List<Point2D> chain = s.chain();
        for (int i = 1; i + 1 < chain.size(); i++) assertTrue(AdaptiveSpacing.turnDegrees(chain.get(i - 1), chain.get(i), chain.get(i + 1)) < fifty);
        assertTrue(s.created.size() + " vs " + noLimit, s.created.size() < noLimit * 0.7);
    }

    @Test
    public void aStraightRoadStaysStraightAndEvenlySpaced() {
        MapNode a = node(0, 0), b = node(3, 0), c = node(50, 0), d = node(51, 0), e = node(100, 0);
        link(LinkType.TWO_WAY, a, b, c, d, e);
        ResamplePlan.Span s = planAll().spans.get(0);
        assertEquals(8, s.created.size()); // 100 m at 12 m: 9 links of 11.1 m
        for (double[] q : s.created) assertEquals(0, q[2], 1e-9);
    }

    @Test
    public void aSingleLongLinkBetweenTwoAnchorsIsSubdivided() {
        MapNode a = node(0, 0), b = node(50, 0);
        link(LinkType.ONE_WAY, a, b);
        ResamplePlan.Span s = planAll().spans.get(0);
        assertTrue(s.removed.isEmpty());
        assertEquals(4, s.created.size());
    }

    @Test
    public void aShortLinkThatNeedsNoNodeChangesNothing() {
        MapNode a = node(0, 0), b = node(5, 0);
        link(LinkType.ONE_WAY, a, b);
        assertTrue(planAll().spans.isEmpty());
    }

    // ---- attributes (3.4)

    @Test
    public void heightsAreInterpolatedWithoutHeightmap() {
        MapNode a = node(0, 0, 0), b = node(24, 12, 0), c = node(48, 0, 0);
        link(LinkType.ONE_WAY, a, b, c);
        for (double[] q : planAll().spans.get(0).created) {
            double expected = q[0] <= 24 ? q[0] / 2 : (48 - q[0]) / 2;
            assertEquals(expected, q[1], 1e-6);
        }
    }

    @Test
    public void heightsFollowTheGroundWhereThePathLayOnIt() {
        PathResampler.Terrain terrain = (x, z) -> x / 10;
        MapNode a = node(0, 0, 0), b = node(24, 2.4, 0), c = node(48, 4.8, 0);
        link(LinkType.ONE_WAY, a, b, c);
        for (double[] q : PathResampler.plan(network, network, MAX, terrain).spans.get(0).created) {
            assertEquals(q[0] / 10, q[1], 1e-9);
        }
    }

    @Test
    public void aBridgeKeepsItsOwnHeights() {
        PathResampler.Terrain terrain = (x, z) -> 0;
        MapNode a = node(0, 5, 0), b = node(24, 5, 0), c = node(48, 5, 0);
        link(LinkType.ONE_WAY, a, b, c);
        for (double[] q : PathResampler.plan(network, network, MAX, terrain).spans.get(0).created) {
            assertEquals(5, q[1], 1e-9);
        }
    }

    @Test
    public void everyLinkTypeAndDirectionIsKept() {
        for (LinkType type : LinkType.values()) {
            network.clear();
            MapNode[] n = arc(40, 6, 10);
            link(type, n);
            ResamplePlan.Span s = planAll().spans.get(0);
            assertEquals(type, s.type);
            if (type != LinkType.TWO_WAY) assertSame("forward end of " + type, n[0], s.from());
        }
        network.clear();
        MapNode[] n = arc(40, 6, 10);
        for (int i = 5; i > 0; i--) LinkKinds.set(n[i], n[i - 1], LinkType.ONE_WAY);
        assertSame(n[5], planAll().spans.get(0).from());
    }

    @Test
    public void aSpanWithoutInsideTakesTheFlagOfTheNodeTheLinkEnters() {
        MapNode a = node(0, 0), b = node(50, 0);
        b.flag = MapNode.NODE_FLAG_SUBPRIO;
        link(LinkType.ONE_WAY, a, b);
        assertEquals(MapNode.NODE_FLAG_SUBPRIO, planAll().spans.get(0).flag);
    }

    // ---- selections (3.5)

    @Test
    public void severalPathsBranchesAndStrayNodesAreHandledTogether() {
        MapNode[] first = arc(40, 7, 10);
        link(LinkType.ONE_WAY, first);
        MapNode[] second = new MapNode[5];
        for (int i = 0; i < 5; i++) second[i] = node(200 + i * 20, 0);
        link(LinkType.TWO_WAY, second);
        MapNode branch = node(260, 30);
        link(LinkType.TWO_WAY, second[3], branch);
        MapNode isolated = node(-500, -500);
        List<MapNode> selection = new ArrayList<>(Arrays.asList(first));
        selection.addAll(Arrays.asList(second));
        selection.add(isolated);
        ResamplePlan p = plan(selection);
        // the junction cuts the second road in two paths
        assertEquals(3, p.paths);
        assertTrue(anchorsOf(p).contains(second[3]));
        assertFalse(removedOf(p).contains(branch));
        // the junction itself is selected but bounds processed spans; the isolated node is skipped
        assertEquals(1, p.skipped);
    }

    @Test
    public void aSelectedJunctionAloneIsSkipped() {
        MapNode c = node(0, 0), a = node(-20, 0), b = node(20, 0), d = node(0, 20);
        link(LinkType.TWO_WAY, a, c, b);
        link(LinkType.TWO_WAY, c, d);
        ResamplePlan p = plan(Collections.singletonList(c));
        assertTrue(p.spans.isEmpty());
        assertEquals(1, p.skipped);
    }

    @Test
    public void thePlanChangesNothing() {
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.ONE_WAY, n);
        List<MapNode> before = new ArrayList<>(network);
        planAll();
        assertEquals(before, network);
        for (int i = 0; i + 1 < n.length; i++) assertTrue(n[i].outgoing.contains(n[i + 1]));
    }

    // ---- stability (AC14)

    @Test
    public void aSecondResampleBarelyMovesAnything() {
        MapNode[] n = {node(0, 0), node(9, 3), node(15, 11), node(17, 23), node(25, 31), node(40, 33), node(60, 30)};
        link(LinkType.ONE_WAY, n);
        ResamplePlan.Span once = planAll().spans.get(0);
        // the same road built from the first result's nodes
        network.clear();
        List<MapNode> again = new ArrayList<>();
        for (Point2D q : once.chain()) again.add(node(q.getX(), q.getY()));
        link(LinkType.ONE_WAY, again.toArray(new MapNode[0]));
        ResamplePlan.Span twice = planAll().spans.get(0);
        assertTrue(Math.abs(twice.created.size() - once.created.size()) <= 1);
        List<Point2D> first = once.chain();
        for (double[] q : twice.created) {
            double best = Double.MAX_VALUE;
            for (int i = 0; i + 1 < first.size(); i++) {
                best = Math.min(best, new java.awt.geom.Line2D.Double(first.get(i), first.get(i + 1)).ptSegDist(q[0], q[2]));
            }
            assertTrue("moved " + best, best < 0.1);
        }
    }

    // ---- a walk built once (the Deform tool's live preview)

    @Test
    public void aPrebuiltWalkGivesTheSamePlan() {
        MapNode[] n = arc(40, 9, 10);
        link(LinkType.TWO_WAY, n);
        MapNode side = node(n[4].x + 10, n[4].z);
        link(LinkType.TWO_WAY, n[4], side);
        ResamplePlan fresh = PathResampler.plan(network, network, MAX, null, AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(10));
        ResamplePlan reused = PathResampler.plan(new PathWalk(network), network, MAX, null, AutoDriveEditor.Classes.Util_Classes.TurnLimit.fixed(10));
        assertEquals(fresh.spans.size(), reused.spans.size());
        for (int i = 0; i < fresh.spans.size(); i++) {
            ResamplePlan.Span a = fresh.spans.get(i), b = reused.spans.get(i);
            assertSame(a.first, b.first);
            assertSame(a.last, b.last);
            assertEquals(a.removed, b.removed);
            assertEquals(a.created.size(), b.created.size());
            for (int k = 0; k < a.created.size(); k++) assertArrayEquals(a.created.get(k), b.created.get(k), 0);
        }
    }
}
