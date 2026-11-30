package AutoDriveEditor.GUI;

/**
 * On-screen size of the nodes and of the connection arrowheads. Both follow the zoom
 * like before, but stop growing at a medium-strong zoom so they do not become huge
 * when zoomed far in. The caps scale with the node size setting, so Size + and
 * Size - still change the size at every zoom.
 */
public final class NodeScreenSize {

    /** Node size setting the caps below are tuned for (EditorXML default NodeSizeScale). */
    public static final double DEFAULT_NODE_SIZE_SETTING = 2;
    /** Largest node diameter on screen at the default setting, in pixels (odd, so a node has a centre pixel). */
    public static final int MAX_NODE_SIZE = 13;
    /** Largest arrow base at the default setting; the map draws arrowheads 0.7 times as long, about 12 px. */
    public static final double MAX_ARROW_BASE = 17;

    private NodeScreenSize() {}

    public static int maxNodeSize(double nodeSizeSetting) {
        int cap = (int) Math.round(MAX_NODE_SIZE * nodeSizeSetting / DEFAULT_NODE_SIZE_SETTING);
        if (cap % 2 == 0) cap += 1;
        return Math.max(1, cap);
    }

    public static double maxArrowBase(double nodeSizeSetting) {
        return MAX_ARROW_BASE * nodeSizeSetting / DEFAULT_NODE_SIZE_SETTING;
    }

    public static int nodeSize(double nodeSizeSetting, double zoomLevel) {
        int size = (int) ((nodeSizeSetting * zoomLevel) * 0.5f);
        if (size % 2 == 0) size += 1;
        return Math.min(size, maxNodeSize(nodeSizeSetting));
    }

    public static double arrowBase(double nodeSizeSetting, double zoomLevel) {
        return Math.min(nodeSizeSetting * zoomLevel, maxArrowBase(nodeSizeSetting));
    }
}
