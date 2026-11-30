package AutoDriveEditor.GUI;

/**
 * Arrowhead of a connection on the map. Its tip sits just outside the end node, on the
 * radius actually drawn on screen, and its wings are measured from the tip, so the
 * arrow stays visible whatever the zoom and the node size setting.
 */
public final class ArrowHead {

    /** Pixels between the node edge and the arrow tip. */
    public static final double TIP_GAP = 1;
    private static final double WING_ANGLE = Math.toRadians(20);
    private static final double MIN_LENGTH = 2;

    private ArrowHead() {}

    /**
     * @param nodeRadius radius of the nodes on screen
     * @param arrowLength wanted wing length; shortened when the link leaves less room
     * @param dual true when the link carries an arrow at each end, so they share the room
     * @return {tipX, tipY, leftX, leftY, rightX, rightY}, or null when there is no room for an arrow
     */
    public static double[] compute(double sx, double sy, double ex, double ey, double nodeRadius, double arrowLength, boolean dual) {
        double distance = Math.hypot(sx - ex, sy - ey);
        double room = distance - 2 * (nodeRadius + TIP_GAP);
        if (dual) room /= 2;
        double length = Math.min(arrowLength, room);
        if (length < MIN_LENGTH) return null;

        return wings(sx, sy, ex, ey, nodeRadius, length, WING_ANGLE);
    }

    private static double[] wings(double sx, double sy, double ex, double ey, double nodeRadius, double length, double angle) {
        double distance = Math.hypot(sx - ex, sy - ey);
        // unit vector from the end node back towards the start node
        double ux = (sx - ex) / distance, uy = (sy - ey) / distance;
        double tipX = ex + ux * (nodeRadius + TIP_GAP), tipY = ey + uy * (nodeRadius + TIP_GAP);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return new double[]{
                tipX, tipY,
                tipX + (ux * cos - uy * sin) * length, tipY + (ux * sin + uy * cos) * length,
                tipX + (ux * cos + uy * sin) * length, tipY + (-ux * sin + uy * cos) * length};
    }

    private static final double MAX_WIDE_ANGLE = Math.toRadians(35);

    /**
     * Same as {@link #compute} but at least minHalfWidth wide at its base: the wings open
     * up to 35 degrees, then grow longer. Used where the arrow must stick out of a wide line.
     */
    public static double[] compute(double sx, double sy, double ex, double ey, double nodeRadius, double arrowLength, boolean dual, double minHalfWidth) {
        double[] normal = compute(sx, sy, ex, ey, nodeRadius, arrowLength, dual);
        if (normal == null) return null;
        double length = Math.hypot(normal[2] - normal[0], normal[3] - normal[1]);
        if (length * Math.sin(WING_ANGLE) >= minHalfWidth) return normal;
        double angle = Math.asin(Math.min(Math.sin(MAX_WIDE_ANGLE), minHalfWidth / length));
        if (length * Math.sin(angle) < minHalfWidth) length = minHalfWidth / Math.sin(angle);
        return wings(sx, sy, ex, ey, nodeRadius, length, angle);
    }
}
