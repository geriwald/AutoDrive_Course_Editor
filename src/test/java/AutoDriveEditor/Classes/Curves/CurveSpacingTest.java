package AutoDriveEditor.Classes.Curves;

import org.junit.Test;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class CurveSpacingTest {

    private static Point2D p(double x, double z) { return new Point2D.Double(x, z); }

    // arc length

    @Test
    public void straightBezierLengthIsTheChord() {
        // controls on the chord from (0,0) to (30,40)
        List<Point2D> ctrl = Arrays.asList(p(0, 0), p(6, 8), p(24, 32), p(30, 40));
        double length = CurveSpacing.length(CurveSpacing.sampleBezier(ctrl));
        assertEquals(50.0, length, 1e-6);
    }

    @Test
    public void quarterCircleBezierLengthIsWithinHalfAPercent() {
        double r = 100;
        double k = 0.5522847498 * r;
        List<Point2D> ctrl = Arrays.asList(p(r, 0), p(r, k), p(k, r), p(0, r));
        double length = CurveSpacing.length(CurveSpacing.sampleBezier(ctrl));
        double expected = Math.PI * r / 2;
        assertEquals(expected, length, expected * 0.005);
    }

    @Test
    public void quadraticBezierPointMatchesTheClosedForm() {
        List<Point2D> ctrl = Arrays.asList(p(0, 0), p(10, 20), p(20, 0));
        Point2D mid = CurveSpacing.bezierPoint(ctrl, 0.5);
        assertEquals(10, mid.getX(), 1e-9);
        assertEquals(10, mid.getY(), 1e-9);
    }

    // node count

    @Test
    public void segmentCountIsLengthOverSpacingRounded() {
        assertEquals(10, CurveSpacing.segmentCount(120, 12));
        assertEquals(10, CurveSpacing.segmentCount(125, 12));
        assertEquals(11, CurveSpacing.segmentCount(127, 12));
    }

    @Test
    public void segmentCountKeepsAtLeastOneIntermediateNode() {
        assertEquals(CurveSpacing.MIN_SEGMENTS, CurveSpacing.segmentCount(5, 12));
        assertEquals(CurveSpacing.MIN_SEGMENTS, CurveSpacing.segmentCount(0, 12));
    }

    // equal arc-length resampling

    @Test
    public void resampledNodesAreEquallySpacedAlongACurveWithUnevenParameter() {
        // a cubic whose t speed varies a lot: controls bunched near the start
        List<Point2D> ctrl = Arrays.asList(p(0, 0), p(1, 0), p(2, 0), p(100, 60));
        List<Point2D> fine = CurveSpacing.sampleBezier(ctrl);
        int segments = 12;
        List<Point2D> interior = CurveSpacing.resample(fine, segments);
        assertEquals(segments - 1, interior.size());

        List<Point2D> all = new ArrayList<>();
        all.add(ctrl.get(0));
        all.addAll(interior);
        all.add(ctrl.get(3));
        double step = CurveSpacing.length(fine) / segments;
        for (int i = 1; i < all.size(); i++) {
            assertEquals("gap " + i, step, all.get(i).distance(all.get(i - 1)), step * 0.02);
        }
    }

    @Test
    public void resampleOnAStraightLineGivesExactPositions() {
        List<Point2D> fine = Arrays.asList(p(0, 0), p(10, 0), p(40, 0));
        List<Point2D> interior = CurveSpacing.resample(fine, 4);
        assertEquals(Arrays.asList(p(10, 0), p(20, 0), p(30, 0)), interior);
    }
}
