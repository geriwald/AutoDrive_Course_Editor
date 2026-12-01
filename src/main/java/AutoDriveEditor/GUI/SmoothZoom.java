package AutoDriveEditor.GUI;

/**
 * The wheel zoom animation: one animation, retargeted by every wheel step, from the zoom on
 * screen to the latest target. Pure arithmetic: the caller supplies the time.
 */
public final class SmoothZoom {

    public static final long DURATION_MS = 120;

    private double from;
    private double target;
    private long start;
    private boolean running;

    /** Starts, or restarts, the animation from {@code current} to {@code newTarget}. */
    public void zoomTo(double current, double newTarget, long now) {
        from = current;
        target = newTarget;
        start = now;
        running = true;
    }

    /** @return the zoom the next wheel step starts from: the pending target, or the current zoom */
    public double targetOr(double current) {
        return running ? target : current;
    }

    public boolean isRunning() { return running; }

    /** @return the zoom to show at {@code now}; the animation ends once it reaches the target */
    public double valueAt(long now) {
        if (!running) return target;
        double t = Math.min(1.0, Math.max(0.0, (now - start) / (double) DURATION_MS));
        if (t >= 1.0) {
            running = false;
            return target;
        }
        double eased = 1 - Math.pow(1 - t, 3);
        // geometric: each frame scales the map by the same factor
        return from * Math.pow(target / from, eased);
    }

    public void stop() { running = false; }
}
