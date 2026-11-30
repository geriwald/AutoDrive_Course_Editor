package AutoDriveEditor.Classes.Curves;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Display rules for curve control points (handles): their on-screen size and
 * the control polygon drawn between them. Pure, so it can be unit tested.
 */
public final class CurveHandleDisplay {

    /** Smallest handle in pixels, so a handle stays easy to grab when zoomed out. */
    public static final int MIN_HANDLE_SIZE = 17;
    /** Largest handle in pixels, so handles do not grow huge when zoomed in. */
    public static final int MAX_HANDLE_SIZE = 21;
    /** Handles are this much larger than nodes between the two limits. */
    public static final double HANDLE_TO_NODE_RATIO = 1.5;

    private CurveHandleDisplay() {}

    /**
     * @param nodeSizePx the current on-screen node size in pixels
     * @return the on-screen handle size in pixels, always odd so the icon centres on the point
     */
    public static int handleSize(double nodeSizePx) {
        int size = (int) Math.round(nodeSizePx * HANDLE_TO_NODE_RATIO);
        size = Math.max(MIN_HANDLE_SIZE, Math.min(MAX_HANDLE_SIZE, size));
        // both limits are odd, so an even size lies strictly between them
        if (size % 2 == 0) size++;
        return size;
    }

    /** @return the classic Bézier control polygon: start, each handle in order, end */
    public static List<Point2D> bezierPolygon(Point2D start, List<? extends Point2D> handles, Point2D end) {
        List<Point2D> polygon = new ArrayList<>(handles.size() + 2);
        polygon.add(start);
        polygon.addAll(handles);
        polygon.add(end);
        return polygon;
    }

    /** @return the arc's radii as one line: start handle, centre, end handle */
    public static List<Point2D> arcPolygon(Point2D centre, Point2D start, Point2D end) {
        return Arrays.asList(start, centre, end);
    }
}
