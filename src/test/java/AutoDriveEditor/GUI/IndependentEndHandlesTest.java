package AutoDriveEditor.GUI;

import AutoDriveEditor.Classes.Curves.HandleConstraint;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.Classes.Links.PendingPathSet;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/**
 * Géraud's case (live, 2026-12-01): A ends a road coming from the east and heads west-north-west;
 * B, above it, ends a road coming from the north and heads south-south-east. The two road lines
 * cross behind A, so there is no tangent crossing. With two or more control points, the default
 * layout still puts the first handle on the start's road line and the last on the end's, the same
 * lines Ctrl slides them on, whichever way the path is drawn.
 */
public class IndependentEndHandlesTest {

    private int savedControlPoints;
    private MapNode a, b;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedControlPoints = EditorXML.curveControlPointDefault;
        a = node(1, 0, 0);
        link(node(10, 20, 8), a);
        b = node(2, 10, -40);
        link(node(20, 6, -60), b);
    }

    @After
    public void tearDown() {
        EditorXML.curveControlPointDefault = savedControlPoints;
    }

    private static MapNode node(int id, double x, double z) {
        return new MapNode(id, x, 0, z, MapNode.NODE_FLAG_REGULAR, false);
    }

    private static void link(MapNode from, MapNode to) {
        from.outgoing.add(to);
        to.incoming.add(from);
    }

    private static PendingPath curve(MapNode from, MapNode to, int controlPoints) {
        EditorXML.curveControlPointDefault = controlPoints;
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, controlPoints);
        PendingPath path = new PendingPath(LinkEnd.at(from), LinkEnd.at(to));
        set.add(path);
        return path;
    }

    // on the line, in front of the node, at a sensible reach
    private static void assertOnLine(String what, HandleConstraint.Line line, MapNode handle, double chord) {
        assertNotNull(what + ": the end has a road line", line);
        double dx = handle.x - line.origin.getX(), dz = handle.z - line.origin.getY();
        double along = dx * line.direction.getX() + dz * line.direction.getY();
        double off = dx * line.direction.getY() - dz * line.direction.getX();
        assertEquals(what + " off the road line", 0, off, 1e-2);
        assertTrue(what + " in front of its node", along > 0.1 * chord);
        assertTrue(what + " not beyond the chord", along < chord);
    }

    private static void assertEndHandlesOnTheirLines(PendingPath path, int count) {
        List<MapNode> handles = path.getCurve().getActiveControlPoints();
        assertEquals(count, handles.size());
        double chord = Math.hypot(path.getEnd().getX() - path.getStart().getX(), path.getEnd().getZ() - path.getStart().getZ());
        assertOnLine("first handle", path.outerLine(true), handles.get(0), chord);
        assertOnLine("last handle", path.outerLine(false), handles.get(count - 1), chord);
    }

    @Test
    public void drawnFromAToBBothHandlesSitOnTheirRoads() {
        assertEndHandlesOnTheirLines(curve(a, b, 2), 2);
    }

    @Test
    public void drawnFromBToABothHandlesSitOnTheirRoads() {
        assertEndHandlesOnTheirLines(curve(b, a, 2), 2);
    }

    @Test
    public void withThreeOrFourHandlesTheEndHandlesSitOnTheirRoads() {
        for (int count = 3; count <= 4; count++) {
            assertEndHandlesOnTheirLines(curve(a, b, count), count);
            assertEndHandlesOnTheirLines(curve(b, a, count), count);
        }
    }

    @Test
    public void bothDrawingDirectionsGiveTheSameCurve() {
        List<MapNode> ab = curve(a, b, 2).getCurve().getActiveControlPoints();
        List<MapNode> ba = curve(b, a, 2).getCurve().getActiveControlPoints();
        assertEquals(ab.get(0).x, ba.get(1).x, 1e-3);
        assertEquals(ab.get(0).z, ba.get(1).z, 1e-3);
        assertEquals(ab.get(1).x, ba.get(0).x, 1e-3);
        assertEquals(ab.get(1).z, ba.get(0).z, 1e-3);
    }

    @Test
    public void anEndWithAFreeOtherEndStillGetsItsHandleOnItsRoad() {
        EditorXML.curveControlPointDefault = 2;
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, 2);
        PendingPath path = new PendingPath(LinkEnd.newAt(-30, -20), LinkEnd.at(b));
        set.add(path);
        double chord = Math.hypot(b.x + 30, b.z + 20);
        assertNull(path.outerLine(true));
        assertOnLine("last handle", path.outerLine(false), path.getCurve().getActiveControlPoints().get(1), chord);
    }
}
