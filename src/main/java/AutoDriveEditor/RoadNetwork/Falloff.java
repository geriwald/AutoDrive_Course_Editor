package AutoDriveEditor.RoadNetwork;

/**
 * How much a node follows the Deform tool's drag, from its distance along the path to the grabbed
 * node over the radius (t, 0 at the grabbed node, 1 at the radius): 1 at t = 0, 0 from t = 1 on
 * (spec 2026-12-01-path-deform-tool, 3.3).
 */
public enum Falloff {
    /** Smoothstep: a bell with a flat top and flat feet. */
    SMOOTH,
    /** Straight slopes, a point at the grabbed node. */
    LINEAR,
    /** Steep near the grabbed node, with a long soft tail. */
    SHARP;

    public double weight(double t) {
        if (t <= 0) return 1;
        if (t >= 1) return 0;
        switch (this) {
            case LINEAR: return 1 - t;
            case SHARP: return (1 - t) * (1 - t);
            default: return 1 - t * t * (3 - 2 * t);
        }
    }
}
