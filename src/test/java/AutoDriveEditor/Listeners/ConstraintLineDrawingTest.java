package AutoDriveEditor.Listeners;

import AutoDriveEditor.Classes.Curves.HandleConstraint;
import AutoDriveEditor.Classes.Curves.HandleConstraint.Line;
import org.junit.Test;

import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.function.Function;

import static org.junit.Assert.*;

/**
 * The dashed line drawn while Ctrl holds a handle is the line the handle is projected on: after a
 * Ctrl drag, the handle's screen position lies on the drawn segment, for a road at any angle and
 * at any zoom.
 */
public class ConstraintLineDrawingTest {

    // a road at 27 degrees ending at a node with fractional coordinates
    private static final double ANGLE = Math.toRadians(27);
    private static final Line ROAD = new Line(new Point2D.Double(103.37, -41.81), new Point2D.Double(Math.cos(ANGLE), Math.sin(ANGLE)));

    // the map panel's world -> screen mapping at a zoom, with a fractional pan
    private static Function<Point2D, Point2D> screen(double pxPerMetre) {
        return w -> new Point2D.Double((w.getX() + 2048) * pxPerMetre - 2381.6, (w.getY() + 2048) * pxPerMetre - 1907.3);
    }

    @Test
    public void theDraggedHandleLiesOnTheDrawnLineAtEveryZoom() {
        for (double zoom : new double[]{0.25, 0.9, 2.7, 6.3, 17, 64}) {
            Function<Point2D, Point2D> toScreen = screen(zoom);
            for (double[] pointer : new double[][]{{140, -10}, {108, -38}, {400, 90}}) {
                Point2D desired = new Point2D.Double(pointer[0], pointer[1]);
                HandleConstraint.Result held = HandleConstraint.constrain(desired, 0, 2, ROAD, null, 1);
                Line2D drawn = ControlPointDragger.constraintSegment(held.lines.get(0), held.point, toScreen);
                Point2D handle = toScreen.apply(held.point);
                assertEquals("zoom " + zoom + ", pointer " + desired, 0, drawn.ptSegDist(handle), 0.5);
                assertEquals("the line starts at the end node", 0, drawn.getP1().distance(toScreen.apply(ROAD.origin)), 1e-6);
            }
        }
    }

    @Test
    public void theDrawnLineReachesPastTheHandle() {
        Function<Point2D, Point2D> toScreen = screen(3);
        Point2D handle = new Point2D.Double(ROAD.origin.getX() + 80 * ROAD.direction.getX(), ROAD.origin.getY() + 80 * ROAD.direction.getY());
        Line2D drawn = ControlPointDragger.constraintSegment(ROAD, handle, toScreen);
        assertTrue(drawn.getP1().distance(drawn.getP2()) > toScreen.apply(ROAD.origin).distance(toScreen.apply(handle)));
    }
}
