package AutoDriveEditor.GUI;

/**
 * Zoom limits and framing of a box of nodes. The view itself is free: it may be panned to any
 * distance from the map, and a neutral background shows wherever the map image is not.
 */
public final class ViewExtent {

    /** The smallest zoom, only there to keep the view from collapsing to nothing. */
    public static final double MIN_ZOOM = 0.02;

    // room kept around an included point, about 60 m on a 2 km map
    static final double MARGIN = 0.03;
    // a selection smaller than this (about 40 m) keeps the current zoom
    static final double TINY = 0.02;

    private ViewExtent() {}

    /** The zoom showing the whole box (relative units) with some room, within [minZoom, maxZoom]. */
    public static double fitZoom(double x1, double y1, double x2, double y2, int panelWidth, int panelHeight,
                                 int imageWidth, int imageHeight, double maxZoom) {
        double w = Math.max(x2 - x1, TINY) * 1.2, h = Math.max(y2 - y1, TINY) * 1.2;
        double zoom = Math.min(panelWidth / (w * imageWidth), panelHeight / (h * imageHeight));
        return Math.max(MIN_ZOOM, Math.min(zoom, maxZoom));
    }

    /** Like {@link #fitZoom}, but a box smaller than about 40 m keeps the current zoom. */
    public static double fitZoomOrKeep(double x1, double y1, double x2, double y2, double currentZoom, int panelWidth, int panelHeight,
                                       int imageWidth, int imageHeight, double maxZoom) {
        if (x2 - x1 < TINY && y2 - y1 < TINY) return currentZoom;
        return fitZoom(x1, y1, x2, y2, panelWidth, panelHeight, imageWidth, imageHeight, maxZoom);
    }
}
