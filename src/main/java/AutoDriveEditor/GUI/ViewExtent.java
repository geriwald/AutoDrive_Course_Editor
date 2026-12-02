package AutoDriveEditor.GUI;

/**
 * Where the view may go, in map-image relative units (0..1 is the map image). The view may go
 * past each map edge by a third of the panel on that axis (a third of its width past the left
 * and right edges, a third of its height past the top and bottom), at any zoom, so that nodes
 * near an edge can be brought to the middle; a neutral background shows outside the image.
 * Showing nodes that lie beyond the map edge extends it further: the view may then centre on
 * those nodes and zoom out until the whole extent fits. A new config resets it.
 */
public final class ViewExtent {

    // how far past a map edge the view may go, as a share of the panel on that axis
    static final double OVERSCROLL = 1.0 / 3;

    // room kept around an included point, about 60 m on a 2 km map
    static final double MARGIN = 0.03;
    // a selection smaller than this (about 40 m) keeps the current zoom
    static final double TINY = 0.02;

    private static double minX = 0, minY = 0, maxX = 1, maxY = 1;

    private ViewExtent() {}

    public static void reset() {
        minX = 0;
        minY = 0;
        maxX = 1;
        maxY = 1;
    }

    public static boolean isExtended() {
        return minX < 0 || minY < 0 || maxX > 1 || maxY > 1;
    }

    /** Lets the view reach this point (relative units), when it lies beyond the map image. */
    public static void include(double rx, double ry) {
        if (!Double.isFinite(rx) || !Double.isFinite(ry)) return;
        if (rx < 0) minX = Math.min(minX, rx - MARGIN);
        if (rx > 1) maxX = Math.max(maxX, rx + MARGIN);
        if (ry < 0) minY = Math.min(minY, ry - MARGIN);
        if (ry > 1) maxY = Math.max(maxY, ry + MARGIN);
    }

    public static double clampCentreX(double centre, int panelWidth, double zoom, int imageWidth) {
        return clamp(centre, panelWidth, zoom, imageWidth, minX, maxX);
    }

    public static double clampCentreY(double centre, int panelHeight, double zoom, int imageHeight) {
        return clamp(centre, panelHeight, zoom, imageHeight, minY, maxY);
    }

    /** The same rule without the extended extent, for a saved view restored before any node is shown. */
    public static double clampToMap(double centre, int panel, double zoom, int image) {
        return clamp(centre, panel, zoom, image, 0, 1);
    }

    private static double clamp(double centre, int panel, double zoom, int image, double lo, double hi) {
        double half = panel * 0.5 / (zoom * image);
        double past = panel * OVERSCROLL / (zoom * image);
        // the view edge stops a third of the panel past the map edge; beyond an extended
        // extent, the view may also centre on its extreme point
        double low = half - past, high = 1 - half + past;
        if (lo < 0) low = Math.min(low, lo + MARGIN);
        if (hi > 1) high = Math.max(high, hi - MARGIN);
        // a map shown narrower than a third of the panel stays centred
        if (low > high) return (low + high) / 2;
        return Math.max(low, Math.min(centre, high));
    }

    /** The smallest zoom: the image covers the panel, or once extended, the whole extent fits in it. */
    public static double minZoom(int panelWidth, int panelHeight, int imageWidth, int imageHeight) {
        if (!isExtended()) return Math.max((double) panelWidth / imageWidth, (double) panelHeight / imageHeight);
        return Math.min(panelWidth / (imageWidth * (maxX - minX)), panelHeight / (imageHeight * (maxY - minY)));
    }

    /** The zoom showing the whole box (relative units) with some room, within [minZoom, maxZoom]. */
    public static double fitZoom(double x1, double y1, double x2, double y2, int panelWidth, int panelHeight,
                                 int imageWidth, int imageHeight, double maxZoom) {
        double w = Math.max(x2 - x1, TINY) * 1.2, h = Math.max(y2 - y1, TINY) * 1.2;
        double zoom = Math.min(panelWidth / (w * imageWidth), panelHeight / (h * imageHeight));
        return Math.max(minZoom(panelWidth, panelHeight, imageWidth, imageHeight), Math.min(zoom, maxZoom));
    }

    /** Like {@link #fitZoom}, but a box smaller than about 40 m keeps the current zoom. */
    public static double fitZoomOrKeep(double x1, double y1, double x2, double y2, double currentZoom, int panelWidth, int panelHeight,
                                       int imageWidth, int imageHeight, double maxZoom) {
        if (x2 - x1 < TINY && y2 - y1 < TINY) return currentZoom;
        return fitZoom(x1, y1, x2, y2, panelWidth, panelHeight, imageWidth, imageHeight, maxZoom);
    }
}
