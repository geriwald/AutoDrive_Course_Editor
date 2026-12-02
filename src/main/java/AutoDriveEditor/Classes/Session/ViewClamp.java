package AutoDriveEditor.Classes.Session;

import AutoDriveEditor.GUI.ViewExtent;

/**
 * Makes a saved view safe to apply: zoom within [fit-to-panel, max zoom] and a
 * centre at most a third of the panel past the map edges (same rule as MapPanel, see ViewExtent).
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
                ViewExtent.clampToMap(saved.centreX, Math.max(0, panelW), zoom, imageW),
                ViewExtent.clampToMap(saved.centreY, Math.max(0, panelH), zoom, imageH));
    }

    private static boolean isFinite(double d) { return !Double.isNaN(d) && !Double.isInfinite(d); }
}
