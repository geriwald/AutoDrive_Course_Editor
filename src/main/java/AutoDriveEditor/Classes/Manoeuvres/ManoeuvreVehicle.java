package AutoDriveEditor.Classes.Manoeuvres;

/**
 * The vehicle a manoeuvre is built for: its turning radius, its rig length (spec 16.2) and, for a
 * rig with a trailer, how far the trailer runs inside the tractor's line on a curve (spec 16.9).
 * The values are estimates, to tune in game.
 */
public enum ManoeuvreVehicle {
    CAR(6, 5, 0), TRACTOR(8, 8, 0), TRACTOR_TRAILER(10, 18, 1.8), TRUCK_TRAILER(12, 20, 1.8);

    public final double radius, length;
    /**
     * The trailer's off-tracking on a forward curve: a trailer runs about 1.6 to 1.9 m inside the
     * tractor's line on a 10 m curve (docs/notes/2026-12-02-autodrive-speed-and-steering-research.md,
     * 1.5). To calibrate in game.
     */
    public final double trailerOffset;

    ManoeuvreVehicle(double radius, double length, double trailerOffset) {
        this.radius = radius;
        this.length = length;
        this.trailerOffset = trailerOffset;
    }

    /** The radius the forward curves are drawn at: the tractor goes wider so the trailer stays on the trace. */
    public double curveRadius() { return radius + trailerOffset; }
}
