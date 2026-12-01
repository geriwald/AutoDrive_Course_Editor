package AutoDriveEditor.Listeners;

import AutoDriveEditor.Classes.Curves.HandleConstraint;
import AutoDriveEditor.Classes.Curves.HandleConstraint.Line;
import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.function.Function;

import static org.junit.Assert.*;

/**
 * The drag state behind Ctrl: the handle follows the pointer with its grab offset; with Ctrl it
 * is projected on the end's line; Ctrl released mid-drag frees it from where it is.
 */
public class ConstrainedHandleDragTest {

    private static Point2D p(double x, double z) { return new Point2D.Double(x, z); }

    private static final Line ROAD = new Line(p(0, 0), p(1, 0));
    private static final Function<Point2D, HandleConstraint.Result> ON_ROAD =
            d -> HandleConstraint.constrain(d, 0, 2, ROAD, null, 1);
    private static final Function<Point2D, HandleConstraint.Result> FREE_END = d -> null;

    private static void assertPoint(double x, double z, Point2D actual) {
        assertEquals(x, actual.getX(), 1e-9);
        assertEquals(z, actual.getY(), 1e-9);
    }

    @Test
    public void withoutCtrlTheHandleKeepsItsGrabOffset() {
        ConstrainedHandleDrag drag = new ConstrainedHandleDrag(p(10, 5), p(9, 4));
        assertPoint(16, 8, drag.next(p(15, 7), false, ON_ROAD, p(10, 5)));
        assertNull(drag.getActiveConstraint());
    }

    @Test
    public void withCtrlTheHandleSlidesOnTheLine() {
        ConstrainedHandleDrag drag = new ConstrainedHandleDrag(p(10, 5), p(10, 5));
        assertPoint(20, 0, drag.next(p(20, 6), true, ON_ROAD, p(10, 5)));
        assertNotNull(drag.getActiveConstraint());
    }

    @Test
    public void releasingCtrlFreesTheHandleFromWhereItIs() {
        ConstrainedHandleDrag drag = new ConstrainedHandleDrag(p(10, 5), p(10, 5));
        Point2D onLine = drag.next(p(20, 6), true, ON_ROAD, p(10, 5));
        assertPoint(20, 0, onLine);
        // Ctrl released, pointer still: the handle does not jump back under the pointer
        Point2D freed = drag.next(p(20, 6), false, ON_ROAD, onLine);
        assertPoint(20, 0, freed);
        assertNull(drag.getActiveConstraint());
        // then it follows the pointer from there
        assertPoint(23, 4, drag.next(p(23, 10), false, ON_ROAD, freed));
    }

    @Test
    public void aFreeEndIgnoresCtrl() {
        ConstrainedHandleDrag drag = new ConstrainedHandleDrag(p(10, 5), p(10, 5));
        assertPoint(20, 6, drag.next(p(20, 6), true, FREE_END, p(10, 5)));
        assertNull(drag.getActiveConstraint());
        assertPoint(22, 7, drag.next(p(22, 7), false, FREE_END, p(20, 6)));
    }
}
