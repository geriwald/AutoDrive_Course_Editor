package AutoDriveEditor.RoadNetwork;

import org.junit.Test;

import static org.junit.Assert.*;

/** The Deform tool's falloff shapes (spec 2026-12-01-path-deform-tool, 3.3, AC2). */
public class FalloffTest {

    @Test
    public void everyShapeIsOneAtTheGrabbedNodeAndZeroAtTheRadius() {
        for (Falloff f : Falloff.values()) {
            assertEquals(f.name(), 1, f.weight(0), 1e-12);
            assertEquals(f.name(), 0, f.weight(1), 1e-12);
            assertEquals(f.name() + " beyond the radius", 0, f.weight(1.5), 0);
        }
    }

    @Test
    public void everyShapeNeverRisesWithTheDistance() {
        for (Falloff f : Falloff.values()) {
            double previous = f.weight(0);
            for (int i = 1; i <= 1000; i++) {
                double w = f.weight(i / 1000.0);
                assertTrue(f.name() + " at " + i, w <= previous + 1e-12);
                previous = w;
            }
        }
    }

    @Test
    public void smoothIsFlatAtBothEnds() {
        double h = 1e-6;
        assertEquals(0, (Falloff.SMOOTH.weight(h) - Falloff.SMOOTH.weight(0)) / h, 1e-4);
        assertEquals(0, (Falloff.SMOOTH.weight(1) - Falloff.SMOOTH.weight(1 - h)) / h, 1e-4);
    }

    @Test
    public void linearAndSharpHaveTheirShapes() {
        assertEquals(0.5, Falloff.LINEAR.weight(0.5), 1e-12);
        assertEquals(0.25, Falloff.SHARP.weight(0.5), 1e-12);
        assertEquals(0.5, Falloff.SMOOTH.weight(0.5), 1e-12);
    }
}
