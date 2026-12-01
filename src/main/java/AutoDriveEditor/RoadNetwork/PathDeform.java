package AutoDriveEditor.RoadNetwork;

import java.util.*;

/**
 * Who follows a node dragged with the Deform tool, and how much (spec 2026-12-01-path-deform-tool,
 * 3.2 to 3.4). From the grabbed node, the path is walked in each direction (one ray per
 * neighbour) up to the first anchor: a junction, a node that ends the path (one neighbour, no
 * way in or no way out) or a destination. A node's weight comes from its distance along the
 * path to the grabbed node, never the straight distance, over the ray's effective radius: the
 * radius, or the distance to the ray's anchor when that is closer, so the falloff ends at the
 * anchor without a kink. On a closed loop both rays meet; the radius is at most half its length.
 * Nothing here touches the network.
 */
public final class PathDeform {

    public static final double MIN_RADIUS = 2, MAX_RADIUS = 200, DEFAULT_RADIUS = 25;
    /** One wheel notch multiplies or divides the radius by this. */
    public static final double WHEEL_FACTOR = 1.15;

    /** The path from the grabbed node in one direction. */
    public static final class Ray {
        /** From the grabbed node's neighbour on; the last is where the walk stopped (an anchor, the node past the largest radius, or the grabbed node again on a loop). */
        public final List<MapNode> nodes;
        final double[] distance;
        /** The ray's largest effective radius: the anchor's distance, half the loop, or infinity. */
        final double limit;

        Ray(List<MapNode> nodes, double[] distance, double limit) {
            this.nodes = Collections.unmodifiableList(nodes);
            this.distance = distance;
            this.limit = limit;
        }
    }

    private final MapNode grabbed;
    private final List<Ray> rays;

    private PathDeform(MapNode grabbed, List<Ray> rays) {
        this.grabbed = grabbed;
        this.rays = Collections.unmodifiableList(rays);
    }

    public static double clampRadius(double radius) { return Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, radius)); }

    /** The radius after wheel notches: a negative rotation (wheel up) grows it. */
    public static double wheel(double radius, int notches) {
        return clampRadius(radius * Math.pow(WHEEL_FACTOR, -notches));
    }

    /** True for a node that never moves unless it is the grabbed one, and stops the influence. */
    public static boolean isAnchor(PathWalk walk, MapNode node) {
        List<MapNode> around = walk.neighbours(node);
        return !PathWalk.isSimple(node, around) || node.hasMapMarker();
    }

    public static PathDeform of(PathWalk walk, MapNode grabbed) {
        List<Ray> rays = new ArrayList<>();
        for (MapNode first : walk.neighbours(grabbed)) rays.add(ray(walk, grabbed, first));
        return new PathDeform(grabbed, rays);
    }

    private static Ray ray(PathWalk walk, MapNode grabbed, MapNode first) {
        List<MapNode> nodes = new ArrayList<>();
        List<Double> distances = new ArrayList<>();
        Set<MapNode> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        MapNode prev = grabbed, cur = first;
        double s = dist(grabbed, first), limit;
        while (true) {
            nodes.add(cur);
            distances.add(s);
            if (cur == grabbed) {
                limit = s / 2;
                break;
            }
            if (!seen.add(cur) || isAnchor(walk, cur)) {
                limit = s;
                break;
            }
            if (s > MAX_RADIUS) {
                limit = Double.POSITIVE_INFINITY;
                break;
            }
            List<MapNode> around = walk.neighbours(cur);
            MapNode next = around.get(0) == prev ? around.get(1) : around.get(0);
            s += dist(cur, next);
            prev = cur;
            cur = next;
        }
        double[] d = new double[distances.size()];
        for (int i = 0; i < d.length; i++) d[i] = distances.get(i);
        return new Ray(nodes, d, limit);
    }

    public MapNode grabbed() { return grabbed; }

    public List<Ray> rays() { return rays; }

    /** The weight of every node that moves (above zero), the grabbed node at 1; by identity. */
    public Map<MapNode, Double> weights(double radius, Falloff falloff) {
        Map<MapNode, Double> weights = new IdentityHashMap<>();
        weights.put(grabbed, 1.0);
        for (Ray ray : rays) {
            double r = Math.min(radius, ray.limit);
            if (r <= 0) continue;
            for (int i = 0; i < ray.nodes.size(); i++) {
                MapNode n = ray.nodes.get(i);
                if (n == grabbed) continue;
                double w = falloff.weight(ray.distance[i] / r);
                if (w <= 0) break;
                weights.merge(n, w, Math::max);
            }
        }
        return weights;
    }

    /** On each ray, the first node that does not move: where the deformed span ends. */
    public List<MapNode> fixedEnds(Map<MapNode, Double> weights) {
        List<MapNode> ends = new ArrayList<>();
        for (Ray ray : rays) {
            for (MapNode n : ray.nodes) {
                if (!weights.containsKey(n)) {
                    if (!ends.contains(n)) ends.add(n);
                    break;
                }
            }
        }
        return ends;
    }

    private static double dist(MapNode a, MapNode b) { return Math.hypot(a.x - b.x, a.z - b.z); }
}
