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

    /** The turn-angle lanes' approach, long enough to reach full speed before the turn. */
    public static final double LONG_APPROACH = 150;
    public static final double TURN_RADIUS = 20;
    public static final double[] TURN_ANGLES = {180, 270, 360};
    public static final double[] LONG_RADII = {10, 20};
    /** The straight in the full loop that takes its exit this far beside its approach. */
    public static final double LOOP_OFFSET = 15;

    /**
     * The lanes that test the turn angle and the long approach, for lanes with no roads to them:
     * a {@link #LONG_APPROACH} straight, right turns of {@link #TURN_RADIUS} through 180, 270 and
     * 360 degrees, then a {@link #STRAIGHT} exit; and the 90 degree lanes of radius 10 and 20 with
     * the long approach. A 270 degree exit crosses its own approach without a node, as a cloverleaf
     * loop does. A full circle would come back onto its approach, which would let AutoDrive skip the
     * loop: the loop turns 90 degrees, runs {@link #LOOP_OFFSET} straight, then turns the other
     * 270 degrees, so its exit leaves beside the approach, on no node of it.
     */
    public static List<Course> turnAngles() {
        List<Course> out = new ArrayList<>();
        for (double a : TURN_ANGLES) {
            for (Variant v : Variant.values()) {
                out.add(new Course("A" + (int) a + " R" + (int) TURN_RADIUS + " " + label(v), turnShape(a), v, Double.NaN));
            }
        }
        for (double r : LONG_RADII) {
            for (Variant v : Variant.values()) {
                out.add(new Course("L90 R" + (int) r + " " + label(v), new LaneShape().straight(LONG_APPROACH).arc(r, 90).straight(STRAIGHT), v, Double.NaN));
            }
        }
        return Collections.unmodifiableList(out);
    }

    private static LaneShape turnShape(double angle) {
        LaneShape s = new LaneShape().straight(LONG_APPROACH);
        if (angle < 360) s.arc(TURN_RADIUS, angle);
        else s.arc(TURN_RADIUS, 90).straight(LOOP_OFFSET).arc(TURN_RADIUS, 270);
        return s.straight(STRAIGHT);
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
