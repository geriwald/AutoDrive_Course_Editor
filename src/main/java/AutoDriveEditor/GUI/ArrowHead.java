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
        if (!arrowVisible(distance, arrowLength)) return null;
        double room = distance - 2 * (nodeRadius + TIP_GAP);
        if (dual) room /= 2;
        double length = Math.min(arrowLength, room);
        if (length < MIN_LENGTH) return null;

        // unit vector from the end node back towards the start node
        double ux = (sx - ex) / distance, uy = (sy - ey) / distance;
        double tipX = ex + ux * (nodeRadius + TIP_GAP), tipY = ey + uy * (nodeRadius + TIP_GAP);
        double cos = Math.cos(WING_ANGLE), sin = Math.sin(WING_ANGLE);
        return new double[]{
                tipX, tipY,
                tipX + (ux * cos - uy * sin) * length, tipY + (ux * sin + uy * cos) * length,
                tipX + (ux * cos + uy * sin) * length, tipY + (-ux * sin + uy * cos) * length};
    }

    /** Links shorter than this many arrow lengths get no arrow: far out they would only be specks. */
    public static final double MIN_LINK_IN_ARROWS = 3;

    public static boolean arrowVisible(double linkLength, double arrowLength) {
        return linkLength >= MIN_LINK_IN_ARROWS * arrowLength;
    }
}
