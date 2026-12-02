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
        assertEquals(4, plan.joints.size());
        for (Curve c : plan.curves) {
            assertEquals(30, c.control.getX(), 1e-6);
            assertEquals(0, c.control.getY(), 1e-6);
        }
        for (Joint j : plan.joints) {
            assertEquals(30, j.position.getX(), 1e-9);
            assertEquals(plan.distances.get(j.role), Math.abs(j.position.getY()), 1e-9);
        }
    }

    @Test
    public void everyCurveHasItsOwnJointAndASideKeepsItsTwoJointsApart() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8));
        java.util.Set<Joint> distinct = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (Curve c : plan.curves) {
            assertSame(c.role, c.joint.role);
            distinct.add(c.joint);
        }
        assertEquals(4, distinct.size());
        for (boolean before : new boolean[]{true, false}) {
            Joint in = plan.joint(before ? Role.ENTRY_BEFORE : Role.ENTRY_AFTER), out = plan.joint(before ? Role.EXIT_BEFORE : Role.EXIT_AFTER);
            assertTrue(in.position.distance(out.position) >= ReverseParkingPlanner.JOINT_GAP - 1e-9);
            assertTrue("the entry and the exit joint are on the same side", in.position.getY() * out.position.getY() > 0);
        }
    }

    @Test
    public void aSlidJointStaysWhereTheUserPutItAndTheOtherMovesAway() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(50, 0), 8);
        ReverseParkingPlan auto = ReverseParkingPlanner.plan(in);
        in.joints = new java.util.EnumMap<>(Role.class);
        in.joints.put(Role.EXIT_AFTER, 25.0);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(in);
        assertEquals(25, plan.joint(Role.EXIT_AFTER).position.getY(), 1e-9);
        assertEquals(auto.distances.get(Role.ENTRY_AFTER), plan.distances.get(Role.ENTRY_AFTER), 1e-9);
        // slid onto the entry joint: the entry, placed by the planner, moves away
        double entry = auto.distances.get(Role.ENTRY_AFTER);
        in.joints.put(Role.EXIT_AFTER, entry + 0.5);
        plan = ReverseParkingPlanner.plan(in);
        assertEquals(entry + 0.5, plan.distances.get(Role.EXIT_AFTER), 1e-9);
        assertTrue(Math.abs(plan.distances.get(Role.ENTRY_AFTER) - (entry + 0.5)) >= ReverseParkingPlanner.JOINT_GAP - 1e-9);
        // beyond the road's end: clamped one metre before it
        in.joints.put(Role.EXIT_AFTER, 500.0);
        assertEquals(54, ReverseParkingPlanner.plan(in).joint(Role.EXIT_AFTER).position.getY(), 1e-9);
    }

    @Test
    public void theRoadLineMeasuresAndPlacesAlongTheRoad() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlan.RoadLine line = ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8)).roadLine;
        assertEquals(12, line.distanceOf(p(33, 12), false), 1e-9);
        assertEquals(12, line.distanceOf(p(27, -12), true), 1e-9);
        assertEquals(-12, line.distanceOf(p(27, -12), false), 1e-9);
        assertEquals(-7, line.pointAt(7, true).getY(), 1e-9);
        assertEquals(15, line.distanceOfNode(line.chain.get(7), false), 1e-9);
        assertEquals(54, line.limit(false), 1e-9);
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
        for (Role role : new Role[]{Role.ENTRY_BEFORE, Role.ENTRY_AFTER}) {
            double d = plan.distances.get(role);
            assertTrue(ReverseParkingPlanner.tightest(in, role, d) >= 8 * 0.99);
            assertTrue(ReverseParkingPlanner.tightest(in, role, d - 0.25) < 8 * (1 - 1e-9));
        }
        // an exit is at its own smallest distance, or moved JOINT_GAP away from the entry of its side
        for (Role role : new Role[]{Role.EXIT_BEFORE, Role.EXIT_AFTER}) {
            double d = plan.distances.get(role);
            Role entry = role == Role.EXIT_BEFORE ? Role.ENTRY_BEFORE : Role.ENTRY_AFTER;
            boolean moved = Math.abs(Math.abs(d - plan.distances.get(entry)) - ReverseParkingPlanner.JOINT_GAP) < 1e-9;
            assertTrue(moved || ReverseParkingPlanner.tightest(in, role, d - 0.25) < 8 * (1 - 1e-9));
        }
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
        ReverseParkingPlanner.Input secondary = input(p(0, 0), p(50, 0), 8);
        secondary.secondaryRoads = true;
        for (Joint j : ReverseParkingPlanner.plan(secondary).joints) assertEquals(NODE_FLAG_SUBPRIO, j.flag);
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

    // spec 16.8: a road is a main road unless secondary roads are allowed (Shift)

    @Test
    public void theMainRoadIsPickedOverANearerSecondaryRoad() {
        road(20, LinkType.TWO_WAY, NODE_FLAG_SUBPRIO);
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(50, 0), 8);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(in);
        assertTrue(plan.problems.toString(), plan.isValid());
        assertEquals(30, plan.crossing.getX(), 1e-9);
        in.secondaryRoads = true;
        assertEquals(20, ReverseParkingPlanner.plan(in).crossing.getX(), 1e-9);
    }

    @Test
    public void aLinkWithOneSecondaryEndIsNotAMainRoad() {
        List<MapNode> mixed = road(20, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        mixed.get(6).flag = NODE_FLAG_SUBPRIO; // z = 5: the link crossing the axis has a secondary end
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        assertEquals(30, ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8)).crossing.getX(), 1e-9);
    }

    @Test
    public void aSecondaryOnlyAreaHasNoRoadAndSaysASecondaryOneCrosses() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_SUBPRIO);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(50, 0), 8);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(in);
        assertTrue(plan.problems.contains(Problem.NO_ROAD));
        assertTrue(plan.secondaryRoadCrosses);
        in.secondaryRoads = true;
        plan = ReverseParkingPlanner.plan(in);
        assertTrue(plan.problems.toString(), plan.isValid());
        assertEquals(30, plan.crossing.getX(), 1e-9);
        setUp();
        assertFalse("nothing crosses at all", ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8)).secondaryRoadCrosses);
    }

    @Test
    public void aPickedSecondaryRoadNeedsSecondaryRoads() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        List<MapNode> track = road(40, LinkType.TWO_WAY, NODE_FLAG_SUBPRIO);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(60, 0), 8);
        in.roadNode = track.get(0);
        assertTrue(ReverseParkingPlanner.plan(in).problems.contains(Problem.NO_ROAD));
        in.secondaryRoads = true;
        assertEquals(40, ReverseParkingPlanner.plan(in).crossing.getX(), 1e-9);
    }

    @Test
    public void theMainRoadRunsOnThroughTheJunctionsOfSecondaryBranches() {
        List<MapNode> main = road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        // secondary tracks leave the road at z = -15 and z = 5, as another manoeuvre's lanes do
        LinkKinds.set(main.get(4), node(40, -15, NODE_FLAG_SUBPRIO), LinkType.TWO_WAY);
        LinkKinds.set(node(40, 5, NODE_FLAG_SUBPRIO), main.get(6), LinkType.ONE_WAY);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(50, 0), 8);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(in);
        assertTrue(plan.problems.toString(), plan.isValid());
        assertTrue(plan.road.chain.contains(main.get(0)));
        assertTrue(plan.road.chain.contains(main.get(main.size() - 1)));
        assertEquals(54, plan.roadLine.limit(true), 1e-9);
        // with secondary roads the branches count: the road stops at their junctions
        in.secondaryRoads = true;
        ReverseParkingPlan.RoadLine line = ReverseParkingPlanner.plan(in).roadLine;
        assertEquals(4, Math.min(line.limit(true), line.limit(false)), 1e-9);
    }

    // --- spec 16.9: AutoDrive reverse geometry ------------------------------------------------

    @Test
    public void theReverseLegMustReachNineMetresPlusTheRig() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(50, 0), 8);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(in);
        assertEquals(50, plan.reverseLeg(), 1e-9);
        assertEquals(ReverseParkingPlanner.AD_REVERSE_REACH + 8, plan.reverseLegNeeded(), 1e-9);
        assertFalse(plan.reverseLegShort());
        in.rigLength = 45; // needs 54 m
        plan = ReverseParkingPlanner.plan(in);
        assertTrue(plan.reverseLegShort());
        // a warning, not a blocker: Apply stays allowed
        assertTrue(plan.problems.toString(), plan.isValid());
    }

    @Test
    public void autoDriveReachIsNineMetres() {
        assertEquals(9, ReverseParkingPlanner.AD_REVERSE_REACH, 0);
        assertEquals(100, ReverseParkingPlanner.AD_CUSP_MIN_TURN, 0);
    }

    @Test
    public void theCuspTurnIsOverAutoDrivesHundredDegrees() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(input(p(0, 0), p(50, 0), 8));
        assertEquals(180, plan.cuspTurn(), 1e-6);
        assertFalse(plan.cuspTooFlat());
    }

    @Test
    public void cuspTurnIsTheAngleBetweenTheIncomingAndTheOutgoingSegment() {
        assertEquals(180, ReverseParkingPlanner.turnDegrees(p(0, 0), p(10, 0), p(0, 0)), 1e-9);
        assertEquals(90, ReverseParkingPlanner.turnDegrees(p(0, 0), p(10, 0), p(10, 10)), 1e-9);
        assertEquals(0, ReverseParkingPlanner.turnDegrees(p(0, 0), p(10, 0), p(20, 0)), 1e-9);
        assertEquals(135, ReverseParkingPlanner.turnDegrees(p(0, 0), p(10, 0), p(0, -10)), 1e-9);
    }

    @Test
    public void theForwardLegEndsStraightOnTheReverseAxisForARigLength() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlanner.Input in = input(p(0, 0), p(60, 0), 10);
        in.rigLength = 18;
        ReverseParkingPlan plan = ReverseParkingPlanner.plan(in);
        assertTrue(plan.problems.toString(), plan.isValid());
        assertEquals(0, plan.align.getY(), 1e-9);
        assertTrue(plan.alignSpan() >= 18 - 1e-9);
        for (Curve c : plan.curves) {
            if (!c.role.isEntry()) continue;
            assertEquals(plan.align, c.to);
            assertTrue("entry ends along the axis", angleDeg(minus(c.to, c.control), p(1, 0)) < 1);
        }
    }

    @Test
    public void trailerPresetsCarryATrailerOffset() {
        assertEquals(0, ManoeuvreVehicle.CAR.trailerOffset, 0);
        assertEquals(0, ManoeuvreVehicle.TRACTOR.trailerOffset, 0);
        assertEquals(1.8, ManoeuvreVehicle.TRACTOR_TRAILER.trailerOffset, 1e-9);
        assertEquals(1.8, ManoeuvreVehicle.TRUCK_TRAILER.trailerOffset, 1e-9);
        assertEquals(11.8, ManoeuvreVehicle.TRACTOR_TRAILER.curveRadius(), 1e-9);
        assertEquals(13.8, ManoeuvreVehicle.TRUCK_TRAILER.curveRadius(), 1e-9);
        assertEquals(8, ManoeuvreVehicle.TRACTOR.curveRadius(), 1e-9);
    }

    @Test
    public void theTrailerOffsetWidensTheForwardCurves() {
        road(30, LinkType.TWO_WAY, NODE_FLAG_REGULAR);
        ReverseParkingPlanner.Input bare = input(p(0, 0), p(70, 0), ManoeuvreVehicle.TRACTOR_TRAILER.radius);
        bare.rigLength = ManoeuvreVehicle.TRACTOR_TRAILER.length;
        ReverseParkingPlanner.Input rig = input(p(0, 0), p(70, 0), 0);
        rig.vehicle(ManoeuvreVehicle.TRACTOR_TRAILER);
        assertEquals(11.8, rig.radius, 1e-9);
        assertEquals(18, rig.rigLength, 1e-9);
        ReverseParkingPlan narrow = ReverseParkingPlanner.plan(bare), wide = ReverseParkingPlanner.plan(rig);
        assertTrue(wide.problems.toString(), wide.isValid());
        assertTrue("tightest " + wide.tightest, wide.tightest >= 11.8 * 0.99);
        assertTrue(narrow.tightest < 11.8 * 0.99);
        for (Role role : wide.distances.keySet()) {
            assertTrue(role + " joint further out", wide.distances.get(role) > narrow.distances.get(role));
        }
    }
}
