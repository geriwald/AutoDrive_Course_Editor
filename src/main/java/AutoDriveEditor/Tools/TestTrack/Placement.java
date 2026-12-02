package AutoDriveEditor.Tools.TestTrack;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * Puts the local layout frame (x east, y north) on the map (x east, z south): the layout's
 * bounds fill the world rectangle from (x0, z0), mirrored on either axis when asked.
 */
public final class Placement {

    public final Rectangle2D local;
    public final double x0, z0;
    public final boolean flipX, flipY;

    public Placement(Rectangle2D local, double x0, double z0, boolean flipX, boolean flipY) {
        this.local = local;
        this.x0 = x0;
        this.z0 = z0;
        this.flipX = flipX;
        this.flipY = flipY;
    }

    /** World (x, z) of a local point. */
    public Point2D world(Point2D p) {
        double u = p.getX() - local.getMinX(), v = p.getY() - local.getMinY();
        double x = flipX ? x0 + local.getWidth() - u : x0 + u;
        // local north is world -z: without a flip the local bottom edge is the world's southern (larger z) edge
        double z = flipY ? z0 + v : z0 + local.getHeight() - v;
        return new Point2D.Double(x, z);
    }

    /** Local point of a world (x, z): the inverse of {@link #world}. */
    public Point2D local(Point2D w) {
        double u = flipX ? x0 + local.getWidth() - w.getX() : w.getX() - x0;
        double v = flipY ? w.getY() - z0 : z0 + local.getHeight() - w.getY();
        return new Point2D.Double(u + local.getMinX(), v + local.getMinY());
    }

    /** The world rectangle (x, z). */
    public Rectangle2D worldBounds() {
        return new Rectangle2D.Double(x0, z0, local.getWidth(), local.getHeight());
    }
}
