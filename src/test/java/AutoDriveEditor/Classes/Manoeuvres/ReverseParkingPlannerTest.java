package AutoDriveEditor.Classes.Manoeuvres;

import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Curve;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Joint;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Problem;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan.Role;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Before;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_SUBPRIO;
import static org.junit.Assert.*;

/** The reverse parking planner: road choice, door, joints, curves and the validation rules (spec 4.4 to 4.6). */
public class ReverseParkingPlannerTest {

    private List<MapNode> network;
    private int nextId;

    @Before
    public void setUp() {
        network = new ArrayList<>();
        nextId = 1;
    }

    private MapNode node(double x, double z) { return node(x, z, NODE_FLAG_REGULAR); }

    private MapNode node(double x, double z, int flag) {
        MapNode n = new MapNode(nextId++, x, 0, z, flag, false);
        network.add(n);
        return n;
    }

    // a straight road at x, nodes every 10 m from z = -55 to 55 (so no node sits on the axis z = 0)
    private List<MapNode> road(double x, LinkType type, int flag) {
        List<MapNode> nodes = new ArrayList<>();
        for (double z = -55; z <= 55.1; z += 10) nodes.add(node(x, z, flag));
        for (int i = 0; i + 1 < nodes.size(); i++) LinkKinds.set(nodes.get(i), nodes.get(i + 1), type);
        return nodes;
    }

    private ReverseParkingPlanner.Input input(Point2D g, Point2D t, double radius) {
        ReverseParkingPlanner.Input in = new ReverseParkingPlanner.Input();
        in.garage = g;
        in.turnaround = t;
        in.radius = radius;
        in.rigLength = 8;
        in.overlap = 0.10;
        in.network = network;
        return in;
    }

    private static Point2D p(double x, double z) { return new Point2D.Double(x, z); }

    private static double angleDeg(Point2D a, Point2D b) {
        double c = (a.getX() * b.getX() + a.getY() * b.getY()) / (a.distance(0, 0) * b.distance(0, 0));
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, c))));
    }

    private static Point2D minus(Point2D a, Point2D b) { return p(a.getX() - b.getX(), a.getY() - b.getY()); }

    private static Curve curve(ReverseParkingPlan plan, Role role) {
        for (Curve c : plan.curves) if (c.role == role) return c;
        return null;
    }

    @Test
    public void straightTwoWayRoadGivesFourCurvesThroughTheCrossing() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8));
        assertTrue(plan.problems.toString(), plan.problems.isEmpty());
        assertEquals(30, plan.crossing.getX(), 1e-9);
        assertEquals(0, plan.crossing.getY(), 1e-9);
        assertEquals(10, plan.door.getX(), 1e-9);
        assertEquals(0, plan.door.getY(), 1e-9);
        assertEquals(4, plan.curves.size());
        assertEquals(2, plan.joints.size());
        for (Curve c : plan.curves) {
            assertEquals(30, c.control.getX(), 1e-6);
            assertEquals(0, c.control.getY(), 1e-6);
        }
        for (Joint j : plan.joints) {
            assertEquals(30, j.position.getX(), 1e-9);
            assertEquals(plan.jointDistance, Math.abs(j.position.getY()), 1e-9);
        }
    }

    @Test
    public void curvesAreTangentToTheRoadAtTheJointsAndToTheAxisAtTheirOtherEnd() {
        // a road at 70 degrees to the axis
        List<MapNode> nodes = new ArrayList<>();
        double ang = Math.toRadians(70);
        for (double s = -55; s <= 55.1; s += 10) nodes.add(node(30 + s * Math.cos(ang), s * Math.sin(ang)));
        for (int i = 0; i + 1 < nodes.size(); i++) LinkKinds.set(nodes.get(i), nodes.get(i + 1), LinkType.TWO_WAY);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(input(p(0, 0), p(55, 0), 8));
        assertTrue(plan.problems.toString(), plan.problems.isEmpty());
        assertEquals(4, plan.curves.size());
        Point2D road = p(Math.cos(ang), Math.sin(ang));
        for (Curve c : plan.curves) {
            Point2D atJoint = c.role.isEntry() ? minus(c.control, c.from) : minus(c.to, c.control);
            double a = angleDeg(atJoint, road);
            assertTrue("road tangent " + a, Math.min(a, 180 - a) < 1);
            Point2D atAxis = c.role.isEntry() ? minus(c.to, c.control) : minus(c.control, c.from);
            assertTrue("axis tangent", angleDeg(atAxis, p(c.role.isEntry() ? 1 : 1, 0)) < 1);
        }
    }

    @Test
    public void jointDistanceIsTheSmallestOnTheGridThatKeepsTheRadius() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(50, 0), 8);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(in);
        assertTrue(plan.tightest >= 8 * 0.99);
        assertTrue(ReverseParkingPlanner.tightest(in, plan.jointDistance) >= 8 * 0.99);
        assertTrue(ReverseParkingPlanner.tightest(in, plan.jointDistance - 0.25) < 8 * 0.99);
        for (Curve c : plan.curves) assertTrue(c.minRadius >= 8 * 0.99);
    }

    @Test
    public void doorDefaultsToTenMetresAndStaysOnTheAxisWithinItsClamp() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(50, 0), 8);
        in.door = p(14, 3);
        assertEquals(14, ReverseParkingPlanner.plan(in).door.getX(), 1e-9);
        assertEquals(0, ReverseParkingPlanner.plan(in).door.getY(), 1e-9);
        in.door = p(29, -2);
        assertEquals(27, ReverseParkingPlanner.plan(in).door.getX(), 1e-9);
        in.door = p(-5, 0);
        assertEquals(3, ReverseParkingPlanner.plan(in).door.getX(), 1e-9);
    }

    @Test
    public void noRoadAcrossTheAxis() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(input(p(0, 0), p(20, 0), 8));
        assertTrue(plan.problems.contains(Problem.NO_ROAD));
        assertTrue(plan.curves.isEmpty());
        assertFalse(plan.isValid());
    }

    @Test
    public void reverseLinksAreNotARoad() {
        road(30, LinkType.REVERSE, NODE_FLAG_REGULAR);
        assertTrue(ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8)).problems.contains(Problem.NO_ROAD));
    }

    @Test
    public void turnaroundMustBeAFreeNode() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        MapNode t = node(50, 0);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(50, 0), 8);
        in.turnaroundNode = t;
        assertFalse(ReverseParkingPlanner.plan(in).problems.contains(Problem.TURNAROUND_NOT_FREE));
        MapNode other = node(60, 10);
        LinkKinds.set(other, t, LinkType.REVERSE); // stored on 'other' only
        assertTrue(ReverseParkingPlanner.plan(in).problems.contains(Problem.TURNAROUND_NOT_FREE));
    }

    @Test
    public void garageAndTurnaroundMustBeOffTheRoad() {
        // a road that runs through the garage node, then bends back across the axis
        MapNode a = node(0, -30), g = node(0, 0), c = node(20, -20), d = node(40, 10), e = node(40, 40);
        LinkKinds.set(a, g, LinkType.TWO_WAY);
        LinkKinds.set(g, c, LinkType.TWO_WAY);
        LinkKinds.set(c, d, LinkType.TWO_WAY);
        LinkKinds.set(d, e, LinkType.TWO_WAY);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(70, 0), 8);
        in.garageNode = g;
        assertTrue(ReverseParkingPlanner.plan(in).problems.contains(Problem.ON_ROAD));
    }

    @Test
    public void turnaroundTooCloseToTheGarage() {
        road(8, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        assertTrue(ReverseParkingPlanner.plan(input(p(0, 0), p(14, 0), 8)).problems.contains(Problem.TOO_CLOSE));
    }

    @Test
    public void oneWayRoadGivesTheUpstreamEntryAndTheDownstreamExit() {
        road(30, LinkType.ONE_WAY, NODE_FLAG_REGULAR); // flows towards +z
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8));
        assertTrue(plan.problems.toString(), plan.problems.isEmpty());
        assertEquals(2, plan.curves.size());
        for (Curve c : plan.curves) {
            if (c.role.isEntry()) assertTrue("entry from upstream", c.from.getY() < 0);
            else assertTrue("exit downstream", c.to.getY() > 0);
        }
    }

    @Test
    public void roadNearestTheGarageIsChosenUnlessAnotherIsPicked() {
        road(20, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        List<MapNode> second = road(40, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(65, 0), 8);
        assertEquals(20, ReverseParkingPlanner.plan(in).crossing.getX(), 1e-9);
        in.roadNode = second.get(0);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(in);
        assertEquals(40, plan.crossing.getX(), 1e-9);
        assertTrue(plan.road.chain.contains(second.get(0)));
    }

    @Test
    public void pickedRoadThatDoesNotCrossTheAxisIsNoRoad() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        MapNode a = node(100, 100), b = node(110, 100);
        LinkKinds.set(a, b, LinkType.TWO_WAY);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(50, 0), 8);
        in.roadNode = a;
        assertTrue(ReverseParkingPlanner.plan(in).problems.contains(Problem.NO_ROAD));
    }

    @Test
    public void jointStopsOneMetreBeforeAJunctionAndTheRadiusIsReported() {
        List<MapNode> r = road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        MapNode side = node(20, 25);
        LinkKinds.set(r.get(7), side, LinkType.TWO_WAY); // junction at (30, 15)
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(input(p(0, 0), p(60, 0), 12));
        assertTrue(plan.problems.toString(), plan.problems.isEmpty());
        double maxZ = Double.NEGATIVE_INFINITY;
        for (Joint j : plan.joints) maxZ = Math.max(maxZ, j.position.getY());
        assertEquals(14, maxZ, 1e-9);
        assertTrue(plan.tightest < 12);
    }

    @Test
    public void notEnoughRoadWhenAJunctionIsAtTheCrossing() {
        MapNode a = node(30, -20), b = node(30, 1.5), c = node(40, 20), d = node(20, 20);
        LinkKinds.set(a, b, LinkType.TWO_WAY);
        LinkKinds.set(b, c, LinkType.TWO_WAY);
        LinkKinds.set(b, d, LinkType.TWO_WAY);
        assertTrue(ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8)).problems.contains(Problem.NOT_ENOUGH_ROAD));
    }

    @Test
    public void jointUsesAnExistingRoadNodeWithinTheOverlapDistance() {
        List<MapNode> nodes = new ArrayList<>();
        for (double z = -40.9; z <= 41.2; z += 2) nodes.add(node(30, z));
        for (int i = 0; i + 1 < nodes.size(); i++) LinkKinds.set(nodes.get(i), nodes.get(i + 1), LinkType.TWO_WAY);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(50, 0), 8);
        in.overlap = 1.1;
        for (Joint j : ReverseParkingPlanner.plan(in).joints) assertFalse(j.end.isNew());
        in.overlap = 0.01;
        for (Joint j : ReverseParkingPlanner.plan(in).joints) {
            assertTrue(j.end.isNew());
            assertNotNull(j.end.getLink());
        }
    }

    @Test
    public void jointTakesTheRoadFlag() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_SUBPRIO);
        for (Joint j : ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8)).joints) assertEquals(NODE_FLAG_SUBPRIO, j.flag);
        setUp();
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        for (Joint j : ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8)).joints) assertEquals(NODE_FLAG_REGULAR, j.flag);
    }

    @Test
    public void validPlanHasNoProblem() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8));
        assertTrue(plan.isValid());
        assertEquals(EnumSet.noneOf(Problem.class), plan.problems);
    }

    @Test
    public void entryCurvesEndAtAlignWhichDefaultsToTheRigLengthBeforeTheTurnaround() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(60, 0), 8);
        in.rigLength = 18;
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(in);
        assertEquals(42, plan.align.getX(), 1e-9);
        assertEquals(0, plan.align.getY(), 1e-9);
        for (Curve c : plan.curves) if (c.role.isEntry()) assertEquals(plan.align, c.to);
        assertEquals(ReverseParkingPlan.Measure.LONG_ENOUGH, plan.measure());
    }

    @Test
    public void alignIsClampedBetweenTheCrossingClearanceAndTheTurnaround() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(50, 0), 8);
        in.rigLength = 40; // would put Align across the road
        assertEquals(33, ReverseParkingPlanner.plan(in).align.getX(), 1e-9);
        in.align = p(49.8, 4); // a drag: projected on the axis, kept 1 m before T
        assertEquals(49, ReverseParkingPlanner.plan(in).align.getX(), 1e-9);
        assertEquals(0, ReverseParkingPlanner.plan(in).align.getY(), 1e-9);
        in.align = p(40, 0);
        assertEquals(40, ReverseParkingPlanner.plan(in).align.getX(), 1e-9);
    }

    @Test
    public void alignNeedsRoomBetweenTheRoadAndTheTurnaround() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        assertTrue(ReverseParkingPlanner.plan(input(p(0, 0), p(33.5, 0), 8)).problems.contains(Problem.ALIGN_NO_ROOM));
        assertFalse(ReverseParkingPlanner.plan(input(p(0, 0), p(34.5, 0), 8)).problems.contains(Problem.ALIGN_NO_ROOM));
    }

    @Test
    public void theMeasureIsGreenAmberOrRedAgainstTheRigLength() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(60, 0), 8);
        in.rigLength = 20;
        in.align = p(40, 0);
        assertEquals(ReverseParkingPlan.Measure.LONG_ENOUGH, ReverseParkingPlanner.plan(in).measure());
        in.align = p(45, 0);
        assertEquals(ReverseParkingPlan.Measure.SHORT, ReverseParkingPlanner.plan(in).measure());
        in.align = p(45.5, 0);
        assertEquals(ReverseParkingPlan.Measure.TOO_SHORT, ReverseParkingPlanner.plan(in).measure());
        assertTrue("a short measure does not block", ReverseParkingPlanner.plan(in).isValid());
    }
}
