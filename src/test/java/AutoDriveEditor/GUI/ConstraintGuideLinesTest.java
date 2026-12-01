package AutoDriveEditor.GUI;

import AutoDriveEditor.Classes.Curves.BezierCurve;
import AutoDriveEditor.Classes.Curves.HandleConstraint;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Links.PendingPath;
import AutoDriveEditor.Classes.Links.PendingPathSet;
import AutoDriveEditor.Listeners.ControlPointDragger;
import AutoDriveEditor.Listeners.ControlPointDragger.Guide;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/**
 * The road lines of a curve's ends are always shown for the handles that slide on them with Ctrl:
 * dim while Ctrl does not hold the handle, full while it does.
 */
public class ConstraintGuideLinesTest {

    private int savedControlPoints;
    private MapNode a, b;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedControlPoints = EditorXML.curveControlPointDefault;
        // A ends a road heading +x; B ends a road heading -z
        a = node(1, 0, 0);
        link(node(10, -20, 0), a);
        b = node(2, 40, 30);
        link(node(20, 40, 50), b);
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

    private static BezierCurve curve(LinkEnd from, LinkEnd to, int controlPoints) {
        EditorXML.curveControlPointDefault = controlPoints;
        PendingPathSet set = new PendingPathSet();
        set.setCurves(true, controlPoints);
        PendingPath path = new PendingPath(from, to);
        set.add(path);
        return path.getCurve();
    }

    @Test
    public void withoutCtrlEveryRoadEndShowsItsLineDim() {
        BezierCurve curve = curve(LinkEnd.at(a), LinkEnd.at(b), 3);
        List<Guide> guides = ControlPointDragger.guides(curve, Collections.emptyList());
        assertEquals(2, guides.size());
        List<MapNode> handles = curve.getActiveControlPoints();
        assertSame(handles.get(0), guides.get(0).handle);
        assertEquals(0, guides.get(0).line.origin.distance(new Point2D.Double(0, 0)), 1e-9);
        assertSame(handles.get(2), guides.get(1).handle);
        assertEquals(0, guides.get(1).line.origin.distance(new Point2D.Double(40, 30)), 1e-9);
        for (Guide g : guides) assertFalse(g.held);
        assertTrue(ControlPointDragger.GUIDE_ALPHA_IDLE < 0.5f && ControlPointDragger.GUIDE_ALPHA_IDLE > 0.3f);
    }

    @Test
    public void aFreeEndShowsNoLine() {
        BezierCurve curve = curve(LinkEnd.at(a), LinkEnd.newAt(40, 30), 2);
        List<Guide> guides = ControlPointDragger.guides(curve, Collections.emptyList());
        assertEquals(1, guides.size());
        assertSame(curve.getActiveControlPoints().get(0), guides.get(0).handle);
    }

    @Test
    public void theLineCtrlHoldsIsShownFull() {
        BezierCurve curve = curve(LinkEnd.at(a), LinkEnd.at(b), 2);
        MapNode first = curve.getActiveControlPoints().get(0);
        HandleConstraint.Result held = ControlPointDragger.constrain(curve, first, new Point2D.Double(12, 4), 1);
        List<Guide> guides = ControlPointDragger.guides(curve, held.lines);
        assertTrue(guides.get(0).held);
        assertFalse(guides.get(1).held);
    }

    @Test
    public void aSingleHandleShowsBothLines() {
        BezierCurve curve = curve(LinkEnd.at(a), LinkEnd.at(b), 1);
        List<Guide> guides = ControlPointDragger.guides(curve, Collections.emptyList());
        assertEquals(2, guides.size());
        for (Guide g : guides) assertSame(curve.getActiveControlPoints().get(0), g.handle);
    }
}
