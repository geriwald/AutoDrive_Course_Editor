package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.Interfaces.CurveInterface;
import AutoDriveEditor.Classes.Interfaces.WidgetInterface;
import AutoDriveEditor.Classes.Widgets.MoveWidget;
import AutoDriveEditor.Managers.CurveManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.image.BufferedImage;

import static AutoDriveEditor.Classes.Curves.BezierCurve.CURVE_TYPE_BEZIER;
import static org.junit.Assert.*;

/** A curve of the curve tool: its move widget follows the handles when their number changes. */
public class CurveToolControlPointsTest {

    private int savedControlPoints;
    private CurveManager manager;
    private CurveInterface curve;
    private WidgetInterface widget;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedControlPoints = EditorXML.curveControlPointDefault;
        EditorXML.curveControlPointDefault = 2;
        // the move widget sizes itself on the map image
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        manager = new CurveManager();
        MapNode start = new MapNode(1, 0, 0, 0, MapNode.NODE_FLAG_REGULAR, false);
        MapNode end = new MapNode(2, 40, 0, 10, MapNode.NODE_FLAG_REGULAR, false);
        curve = manager.addActiveCurve("test", CURVE_TYPE_BEZIER, MoveWidget.class, start, end);
        widget = manager.getCurrentCurveWidget();
    }

    @After
    public void tearDown() {
        manager.cancelAllCurves();
        MapImage.pdaImage = null;
        EditorXML.curveControlPointDefault = savedControlPoints;
    }

    @Test
    public void theWidgetMovesToTheLastHandleWhenItsHandleIsRemoved() {
        widget.setCurrentAnchor(curve.getActiveControlPoints().get(1));
        manager.setNumControlPoints(1);
        assertEquals(1, curve.getActiveControlPoints().size());
        assertSame(curve.getActiveControlPoints().get(0), widget.getCurrentAnchor());
    }

    @Test
    public void theWidgetStaysOnAHandleThatIsKept() {
        manager.setNumControlPoints(3);
        MapNode first = curve.getActiveControlPoints().get(0);
        widget.setCurrentAnchor(first);
        manager.setNumControlPoints(2);
        assertSame(first, widget.getCurrentAnchor());
    }

    @Test
    public void theWidgetMovesToAnAddedHandle() {
        widget.setCurrentAnchor(curve.getActiveControlPoints().get(0));
        manager.setNumControlPoints(4);
        assertSame(curve.getActiveControlPoints().get(3), widget.getCurrentAnchor());
    }
}
