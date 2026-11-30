package AutoDriveEditor.Classes.Session;

/**
 * Makes a saved view safe to apply: zoom within [fit-to-panel, max zoom] and a
 * centre that keeps the map image covering the panel (same rule as MapPanel's paint).
 */
public final class ViewClamp {

    private ViewClamp() {}

    /**
     * @return the clamped view, or null when the saved view cannot be used and the
     *         default framing must be kept.
     */
    public static FileView clamp(FileView saved, int panelW, int panelH, int imageW, int imageH, double maxZoom) {
        if (saved == null || imageW <= 0 || imageH <= 0) return null;
        if (!isFinite(saved.zoom) || !isFinite(saved.centreX) || !isFinite(saved.centreY) || saved.zoom <= 0) return null;

        double minZoom = Math.max(Math.max(0, panelW) / (double) imageW, Math.max(0, panelH) / (double) imageH);
        double upper = Math.max(maxZoom, minZoom);
        double zoom = Math.min(Math.max(saved.zoom, minZoom), upper);

        return new FileView(zoom,
                clampCentre(saved.centreX, panelW, zoom, imageW),
                clampCentre(saved.centreY, panelH, zoom, imageH));
    }

    private static double clampCentre(double centre, int panelSize, double zoom, int imageSize) {
        double half = Math.max(0, panelSize) * 0.5 / (zoom * imageSize);
        if (half >= 0.5) return 0.5;
        return Math.max(half, Math.min(centre, 1 - half));
    }

    private static boolean isFinite(double d) { return !Double.isNaN(d) && !Double.isInfinite(d); }
}
