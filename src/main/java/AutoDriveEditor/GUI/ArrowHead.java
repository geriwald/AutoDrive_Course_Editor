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
     * @return {tipX, tipY, leftX, leftY, rightX, rightY}, or null when both nodes sit on the same point
     */
    public static double[] compute(double sx, double sy, double ex, double ey, double nodeRadius, double arrowLength, boolean dual) {
        double distance = Math.hypot(sx - ex, sy - ey);
        double room = distance - 2 * (nodeRadius + TIP_GAP);
        if (dual) room /= 2;
        // shrunk to the room left on short links, but never hidden for length alone
        if (distance == 0) return null;
        double length = Math.max(MIN_LENGTH, Math.min(arrowLength, room));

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

    private static final double CENTRED_WING_ANGLE = Math.toRadians(30);

    /**
     * Arrowhead in the middle of the link, wider than the classic one. A lone arrow is
     * centred on the middle; a paired one (the link back is a different one-way link)
     * has its base on the middle, so the two arrows meet base to base.
     *
     * @return {tipX, tipY, leftX, leftY, rightX, rightY}, or null when both nodes sit on the same point
     */
    public static double[] centred(double sx, double sy, double ex, double ey, double nodeRadius, double arrowLength, boolean paired) {
        double distance = Math.hypot(ex - sx, ey - sy);
        double room = distance - 2 * (nodeRadius + TIP_GAP);
        double cos = Math.cos(CENTRED_WING_ANGLE), sin = Math.sin(CENTRED_WING_ANGLE);
        // shrunk to the room left on short links, but never hidden for length alone
        if (distance == 0) return null;
        double length = Math.max(MIN_LENGTH, Math.min(arrowLength, room / (cos * (paired ? 2 : 1))));

        // unit vector from the start node towards the end node
        double ux = (ex - sx) / distance, uy = (ey - sy) / distance;
        double depth = length * cos;
        double midX = (sx + ex) / 2, midY = (sy + ey) / 2;
        double tipOffset = paired ? depth : depth / 2;
        double tipX = midX + ux * tipOffset, tipY = midY + uy * tipOffset;
        // wings go back from the tip, against the direction of travel
        double bx = -ux, by = -uy;
        return new double[]{
                tipX, tipY,
                tipX + (bx * cos - by * sin) * length, tipY + (bx * sin + by * cos) * length,
                tipX + (bx * cos + by * sin) * length, tipY + (-bx * sin + by * cos) * length};
    }
    /**
     * Nodes smaller than this on screen get no arrows on their links. Nodes vanish below
     * MapPanel.MIN_VISIBLE_NODE_SIZE (2 px); with wheel steps of x1.6 this hides the arrows
     * at least two steps before the nodes when zooming out. The link length plays no part,
     * so every link at a given zoom looks the same.
     */
    public static final int MIN_ARROW_NODE_SIZE = 7;

    /** Whether the map draws arrowheads at this node size, used by every link renderer. */
    public static boolean arrowVisible(double nodeSize) {
        return nodeSize >= MIN_ARROW_NODE_SIZE;
    }
}
