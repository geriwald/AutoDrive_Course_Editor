package AutoDriveEditor.Classes.Curves;

import java.awt.geom.Point2D;

/**
 * Default placement of the control points (handles) of a new Bézier curve.
 * <p>
 * The n handles are spread evenly along the start to end chord, at
 * (i + 1) / (n + 1) of its length, and pushed sideways by the same distance
 * along the chord normal. One handle sits at the midpoint, two handles sit at
 * one third and two thirds, and so on. The curve therefore bows visibly and
 * every handle can be grabbed on its own.
 * <p>
 * Pure geometry, world coordinates (x, z), so it can be unit tested.
 */
public final class CurveHandleLayout {

    /** Sideways offset as a fraction of the chord length. */
    public static final double OFFSET_RATIO = 0.2;
    /** Minimum sideways offset in world units, so short curves still get grabbable handles. */
    public static final double MIN_OFFSET = 2.0;
    /** Chord length used along +x when start and end share the same position. */
    public static final double ZERO_CHORD_LENGTH = 10.0;

    private CurveHandleLayout() {}

    /**
     * @param side +1 for the left normal of the chord (-dz, dx), -1 for the right one
     * @return the default positions of {@code count} handles, in curve order
     */
    public static Point2D[] defaultHandles(double startX, double startZ, double endX, double endZ, int count, int side) {
        double dx = endX - startX;
        double dz = endZ - startZ;
        double length = Math.hypot(dx, dz);
        if (length == 0) {
            // no direction to follow: lay the handles out along +x so they stay apart
            dx = ZERO_CHORD_LENGTH;
            dz = 0;
            length = ZERO_CHORD_LENGTH;
        }
        double normalX = -dz / length;
        double normalZ = dx / length;
        double offset = Math.max(length * OFFSET_RATIO, MIN_OFFSET) * (side < 0 ? -1 : 1);

        Point2D[] handles = new Point2D[count];
        for (int i = 0; i < count; i++) {
            double t = (i + 1) / (double) (count + 1);
            handles[i] = new Point2D.Double(startX + dx * t + normalX * offset, startZ + dz * t + normalZ * offset);
        }
        return handles;
    }

    /**
     * @param hint a world position on the side the curve should bow towards (the mouse), or null
     * @return +1 or -1 for {@link #defaultHandles}; +1 when the hint is unknown or on the chord line
     */
    public static int sideOf(double startX, double startZ, double endX, double endZ, Point2D hint) {
        if (hint == null) return +1;
        double cross = (endX - startX) * (hint.getY() - startZ) - (endZ - startZ) * (hint.getX() - startX);
        return cross < 0 ? -1 : +1;
    }
}
