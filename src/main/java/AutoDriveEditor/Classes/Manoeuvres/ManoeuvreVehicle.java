package AutoDriveEditor.Classes.Manoeuvres;

/**
 * The vehicle a manoeuvre is built for: its turning radius and its rig length (spec 16.2). The
 * values are estimates, to tune in game.
 */
public enum ManoeuvreVehicle {
    CAR(6, 5), TRACTOR(8, 8), TRACTOR_TRAILER(10, 18), TRUCK_TRAILER(12, 20);

    public final double radius, length;

    ManoeuvreVehicle(double radius, double length) {
        this.radius = radius;
        this.length = length;
    }
}
