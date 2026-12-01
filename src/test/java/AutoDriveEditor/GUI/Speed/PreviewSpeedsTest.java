package AutoDriveEditor.GUI.Speed;

import AutoDriveEditor.GUI.Checks.NetworkSnapshot;
import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.Checks.NodeSpeeds;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.*;

import static org.junit.Assert.*;

/** The speed view on previews: the turn at each node of a path not built yet, as NodeSpeeds will measure it once built. */
public class PreviewSpeedsTest {

    private static int ids = 100;

    private static MapNode node(double x, double z) { return new MapNode(++ids, x, 50, z, MapNode.NODE_FLAG_REGULAR, false); }

    private static Point2D p(double x, double z) { return new Point2D.Double(x, z); }

    private static List<Point2D> at(MapNode... nodes) {
        List<Point2D> list = new ArrayList<>();
        for (MapNode n : nodes) list.add(p(n.x, n.z));
        return list;
    }

    @Test
    public void aStraightNewPathHasNoLimitAnywhere() {
        double[] t = PreviewSpeeds.turns(Arrays.asList(p(0, 0), p(10, 0), p(20, 0), p(30, 0)), null, null, LinkType.ONE_WAY, Collections.emptySet());
        assertEquals(4, t.length);
        for (double v : t) assertEquals(0, v, 1e-9);
    }

    @Test
    public void innerTurnsUseTheRuleOfTheChecks() {
        double[] t = PreviewSpeeds.turns(Arrays.asList(p(0, 0), p(10, 0), p(10, 10)), null, null, LinkType.ONE_WAY, Collections.emptySet());
        assertEquals(90, t[1], 1e-9);
        assertEquals(3, new NodeSpeed(t[1]).kmh, 0);
    }

    @Test
    public void anEndOnAnExistingRoadTakesItsJunctionTurn() {
        // an existing one-way road west to east ends at b; the new path leaves b 45 degrees to the north-east
        MapNode a = node(-10, 0), b = node(0, 0);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        List<Point2D> path = Arrays.asList(p(0, 0), p(10, -10), p(20, -20));
        double[] t = PreviewSpeeds.turns(path, b, null, LinkType.ONE_WAY, Collections.emptySet());
        assertEquals(45, t[0], 1e-6);
        // the existing road also goes on straight: b is now a junction, its slowest way through is 45 degrees
        MapNode c = node(10, 0);
        LinkKinds.set(b, c, LinkType.ONE_WAY);
        t = PreviewSpeeds.turns(path, b, null, LinkType.ONE_WAY, Collections.emptySet());
        assertEquals(45, t[0], 1e-6);
    }

    @Test
    public void thePreviewMatchesTheSpeedsOnceBuilt() {
        // the existing road a -> b, a new two-way path from b through a bend to a new end
        MapNode a = node(-10, 0), b = node(0, 0);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        List<Point2D> chain = Arrays.asList(p(0, 0), p(8, -3), p(14, -9), p(17, -17));
        double[] preview = PreviewSpeeds.turns(chain, b, null, LinkType.TWO_WAY, Collections.emptySet());

        MapNode n1 = node(8, -3), n2 = node(14, -9), n3 = node(17, -17);
        LinkKinds.set(b, n1, LinkType.TWO_WAY);
        LinkKinds.set(n1, n2, LinkType.TWO_WAY);
        LinkKinds.set(n2, n3, LinkType.TWO_WAY);
        Map<MapNode, NodeSpeed> built = NodeSpeeds.of(NetworkSnapshot.of(Arrays.asList(a, b, n1, n2, n3)));
        MapNode[] order = {b, n1, n2, n3};
        for (int i = 0; i < order.length; i++) assertEquals("node " + i, built.get(order[i]).turnDegrees, preview[i], 1e-6);
    }

    @Test
    public void anEndInTheMiddleOfALinkSplitsIt() {
        // the new path starts on the existing one-way road a -> c, and leaves it at 45 degrees
        MapNode a = node(-10, 0), c = node(10, 0);
        LinkKinds.set(a, c, LinkType.ONE_WAY);
        double[] t = PreviewSpeeds.turns(Arrays.asList(p(0, 0), p(10, -10)), PreviewSpeeds.split(a, c), null, LinkType.ONE_WAY);
        assertEquals(45, t[0], 1e-6);
    }

    @Test
    public void reverseLinksHaveNoCornerSpeed() {
        double[] t = PreviewSpeeds.turns(Arrays.asList(p(0, 0), p(10, 0), p(10, 10)), null, null, LinkType.REVERSE, Collections.emptySet());
        for (double v : t) assertEquals(0, v, 0);
    }

    @Test
    public void nodesThePreviewReplacesAreLeftOut() {
        // resample: the old node o between anchor b and the rest goes; only the new path counts at b
        MapNode a = node(-10, 0), b = node(0, 0), o = node(10, -10);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, o, LinkType.ONE_WAY);
        List<Point2D> chain = Arrays.asList(p(0, 0), p(10, 0), p(20, 0));
        assertEquals(45, PreviewSpeeds.turns(chain, b, null, LinkType.ONE_WAY, Collections.emptySet())[0], 1e-6);
        assertEquals(0, PreviewSpeeds.turns(chain, b, null, LinkType.ONE_WAY, Collections.singleton(o))[0], 1e-9);
    }
}
