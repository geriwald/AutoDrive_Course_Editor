package AutoDriveEditor.Listeners;

import AutoDriveEditor.Classes.Curves.HandleConstraint;

import java.awt.geom.Point2D;
import java.util.function.Function;

/**
 * Where a dragged handle goes, with or without Ctrl. Without Ctrl it stays under the pointer with
 * the offset at which it was grabbed. With Ctrl it is projected on its end's outer line
 * ({@link HandleConstraint}). When Ctrl is released mid-drag, the handle stays where it is and
 * follows the pointer from there: the grab offset is taken again.
 */
public final class ConstrainedHandleDrag {

    private double offsetX;
    private double offsetZ;
    private HandleConstraint.Result active;

    public ConstrainedHandleDrag(Point2D handle, Point2D mouse) {
        regrab(handle, mouse);
    }

    private void regrab(Point2D handle, Point2D mouse) {
        offsetX = handle.getX() - mouse.getX();
        offsetZ = handle.getY() - mouse.getY();
    }

    /**
     * @param mouse      the pointer, in world coordinates
     * @param ctrl       true while Ctrl is held
     * @param constraint the handle's constraint for a desired position; null result for none
     * @param handle     where the handle is now
     * @return where the handle goes
     */
    public Point2D next(Point2D mouse, boolean ctrl, Function<Point2D, HandleConstraint.Result> constraint, Point2D handle) {
        if (!ctrl && active != null) regrab(handle, mouse);
        Point2D desired = new Point2D.Double(mouse.getX() + offsetX, mouse.getY() + offsetZ);
        active = ctrl ? constraint.apply(desired) : null;
        return active != null ? active.point : desired;
    }

    /** The constraint holding the handle now, or null when it moves freely. */
    public HandleConstraint.Result getActiveConstraint() { return active; }
}
