package AutoDriveEditor.GUI;

/**
 * On-screen size of the nodes and of the connection arrowheads. Both follow the zoom
 * like before, but stop growing at a medium-strong zoom so they do not become huge
 * when zoomed far in.
 */
public final class NodeScreenSize {

    /** Largest node diameter on screen, in pixels (odd, so a node has a centre pixel). */
    public static final int MAX_NODE_SIZE = 13;
    /** Largest arrow base; the map draws arrowheads 0.7 times as long, about 12 px. */
    public static final double MAX_ARROW_BASE = 17;

    private NodeScreenSize() {}

    public static int nodeSize(double nodeSizeSetting, double zoomLevel) {
        int size = (int) ((nodeSizeSetting * zoomLevel) * 0.5f);
        if (size % 2 == 0) size += 1;
        return Math.min(size, MAX_NODE_SIZE);
    }

    public static double arrowBase(double nodeSizeSetting, double zoomLevel) {
        return Math.min(nodeSizeSetting * zoomLevel, MAX_ARROW_BASE);
    }
}
