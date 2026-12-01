package AutoDriveEditor.RoadNetwork;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.Classes.Curves.CatmullRom;

import java.awt.geom.Point2D;
import java.util.Set;

/**
 * What Resample and Merge into two-way share to place new nodes the same way: the arc-length
 * sample count of a span and the curve's tangent at a path end.
 */
final class SpanSampler {

    private SpanSampler() {}

    /** Arc-length samples per old link of a span of {@code links} links. */
    static int samplesPerLink(int links) {
        return Math.max(PathResampler.SAMPLES_PER_LINK, (AdaptiveSpacing.DEFAULT_SAMPLES + links - 1) / links);
    }

    /**
     * The phantom point beyond a path end: the end's neighbour that continues the path within
     * {@link PathResampler#ROAD_DEGREES}, or the reflection of the second point.
     *
     * @param skip the end's neighbours that belong to the path itself
     */
    static Point2D outerRoad(PathWalk walk, MapNode end, Point2D second, Set<MapNode> skip) {
        double dx = second.getX() - end.x, dz = second.getY() - end.z;
        double best = PathResampler.ROAD_DEGREES + 1e-9;
        MapNode road = null;
        for (MapNode o : walk.neighbours(end)) {
            if (skip.contains(o)) continue;
            double vx = end.x - o.x, vz = end.z - o.z;
            if (vx == 0 && vz == 0) continue;
            double angle = Math.toDegrees(Math.abs(Math.atan2(vx * dz - vz * dx, vx * dx + vz * dz)));
            if (angle <= best) {
                best = angle;
                road = o;
            }
        }
        Point2D at = new Point2D.Double(end.x, end.z);
        return road != null ? new Point2D.Double(road.x, road.z) : CatmullRom.reflect(at, second);
    }
}
