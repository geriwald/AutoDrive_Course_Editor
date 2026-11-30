package AutoDriveEditor.GUI;

/** Keeps the map point under the mouse pointer in place when the zoom changes. */
public final class ZoomAnchor {

    private ZoomAnchor() {}

    /**
     * @return the relative centre {x, y} after zooming from oldZoom to newZoom around the
     * screen point (anchorX, anchorY), clamped to the {@link ViewExtent} like MapPanel does
     */
    public static double[] centreAfterZoom(double centreX, double centreY, double oldZoom, double newZoom,
                                           double anchorX, double anchorY, int panelWidth, int panelHeight,
                                           int imageWidth, int imageHeight) {
        if (newZoom == oldZoom) return new double[]{centreX, centreY};
        return new double[]{
                ViewExtent.clampCentreX(axis(centreX, oldZoom, newZoom, anchorX, panelWidth, imageWidth), panelWidth, newZoom, imageWidth),
                ViewExtent.clampCentreY(axis(centreY, oldZoom, newZoom, anchorY, panelHeight, imageHeight), panelHeight, newZoom, imageHeight)};
    }

    private static double axis(double centre, double oldZoom, double newZoom, double anchor, int panel, int image) {
        // image pixel under the anchor, kept under it at the new zoom
        double pixel = centre * image - (panel / oldZoom) / 2 + anchor / oldZoom;
        return (pixel + (panel / newZoom) / 2 - anchor / newZoom) / image;
    }
}
