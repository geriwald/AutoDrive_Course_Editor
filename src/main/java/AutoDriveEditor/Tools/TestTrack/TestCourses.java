package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle;
import AutoDriveEditor.Tools.TestTrack.LanePlacer.Variant;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The catalogue of test lanes and parking bays (one lane per course, a start and an end destination each). */
public final class TestCourses {

    public static final String PREFIX = "TT ";
    public static final String GROUP = "Test track";
    public static final String HUB = PREFIX + "Hub";
    public static final String SHOP = PREFIX + "Shop";
    public static final double STRAIGHT = 60;
    public static final double[] RADII = {5, 10, 20, 50};
    public static final double S_RADIUS = 15, HAIRPIN_RADIUS = 8;
    public static final double BRAKE_APPROACH = 300, BRAKE_RADIUS = 10;
    /** The braking lanes' approach spacing: sparse is AutoDrive's recorder maximum, dense 1 m (20 nodes = 20 m of look-ahead). */
    public static final double SPARSE_APPROACH = 12, DENSE_APPROACH = 1;

    /** One test lane. */
    public static final class Course {
        public final String name;
        public final LaneShape shape;
        public final Variant variant;
        /** The first straight's fixed spacing, or NaN. */
        public final double approach;

        Course(String name, LaneShape shape, Variant variant, double approach) {
            this.name = name;
            this.shape = shape;
            this.variant = variant;
            this.approach = approach;
        }

        public String startMarker() { return PREFIX + name + " start"; }

        public String endMarker() { return PREFIX + name + " end"; }

        public List<Point2D> nodes() { return LanePlacer.place(shape, variant, approach); }
    }

    private TestCourses() {}

    public static List<Course> all() {
        List<Course> out = new ArrayList<>();
        for (double r : RADII) {
            for (Variant v : Variant.values()) {
                out.add(new Course("R" + (int) r + " " + label(v), new LaneShape().straight(STRAIGHT).arc(r, 90).straight(STRAIGHT), v, Double.NaN));
            }
        }
        for (Variant v : Variant.values()) {
            out.add(new Course("S-curve " + label(v), new LaneShape().straight(STRAIGHT).arc(S_RADIUS, 90).arc(S_RADIUS, -90).straight(STRAIGHT), v, Double.NaN));
        }
        for (Variant v : Variant.values()) {
            out.add(new Course("Hairpin " + label(v), new LaneShape().straight(STRAIGHT).arc(HAIRPIN_RADIUS, 180).straight(STRAIGHT), v, Double.NaN));
        }
        out.add(new Course("Brake sparse", brakeShape(), Variant.SAFE, SPARSE_APPROACH));
        out.add(new Course("Brake dense", brakeShape(), Variant.SAFE, DENSE_APPROACH));
        return Collections.unmodifiableList(out);
    }

    private static LaneShape brakeShape() {
        return new LaneShape().straight(BRAKE_APPROACH).arc(BRAKE_RADIUS, 90).straight(STRAIGHT);
    }

    private static String label(Variant v) { return v == Variant.DENSE ? "dense" : "safe"; }

    /** The parking presets, in layout order. */
    public static List<ManoeuvreVehicle> parkingVehicles() { return Arrays.asList(ManoeuvreVehicle.values()); }

    public static String parkMarker(ManoeuvreVehicle v) {
        switch (v) {
            case CAR: return PREFIX + "Park Car";
            case TRACTOR: return PREFIX + "Park Tractor";
            case TRACTOR_TRAILER: return PREFIX + "Park Tractor+trailer";
            default: return PREFIX + "Park Truck+trailer";
        }
    }
}
