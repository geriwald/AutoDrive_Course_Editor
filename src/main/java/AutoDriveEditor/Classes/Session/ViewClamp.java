package AutoDriveEditor.Classes.Session;

import AutoDriveEditor.GUI.ViewExtent;

/**
 * Makes a saved view safe to apply: a finite zoom within [ViewExtent.MIN_ZOOM, max zoom].
 * The centre is free, the view may be anywhere.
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

        double zoom = Math.min(Math.max(saved.zoom, ViewExtent.MIN_ZOOM), Math.max(maxZoom, ViewExtent.MIN_ZOOM));
        return new FileView(zoom, saved.centreX, saved.centreY);
    }

    private static boolean isFinite(double d) { return !Double.isNaN(d) && !Double.isInfinite(d); }
}
