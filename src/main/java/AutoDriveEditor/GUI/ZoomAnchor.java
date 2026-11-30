package AutoDriveEditor.GUI;

/** Keeps the map point under the mouse pointer in place when the zoom changes. */
public final class ZoomAnchor {

    private ZoomAnchor() {}

    /**
     * @return the relative centre {x, y} after zooming from oldZoom to newZoom around the
     * screen point (anchorX, anchorY), clamped like MapPanel keeps the view inside the map
     */
    public static double[] centreAfterZoom(double centreX, double centreY, double oldZoom, double newZoom,
                                           double anchorX, double anchorY, int panelWidth, int panelHeight,
                                           int imageWidth, int imageHeight) {
        if (newZoom == oldZoom) return new double[]{centreX, centreY};
        return new double[]{
                axis(centreX, oldZoom, newZoom, anchorX, panelWidth, imageWidth),
                axis(centreY, oldZoom, newZoom, anchorY, panelHeight, imageHeight)};
    }

    private static double axis(double centre, double oldZoom, double newZoom, double anchor, int panel, int image) {
        // image pixel under the anchor, kept under it at the new zoom
        double pixel = centre * image - (panel / oldZoom) / 2 + anchor / oldZoom;
        double newCentre = (pixel + (panel / newZoom) / 2 - anchor / newZoom) / image;
        double half = panel * 0.5 / (newZoom * image);
        return Math.max(half, Math.min(newCentre, 1 - half));
    }
}
