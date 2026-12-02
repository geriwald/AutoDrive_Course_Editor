package AutoDriveEditor.Classes.Manoeuvres;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;

/**
 * A test stand-in for AutoDrive's route choice, written from the rules read in FS25_AutoDrive
 * 3.0.1.4 (not copied):
 * <ul>
 *   <li>{@code ADGraphManager:prepareWayPoints}: from a node reached by a link listed in its
 *   incoming list, an outgoing link is allowed when the turn is 80 degrees or less, or when the
 *   outgoing link is reverse (reverse start), or when it is forward and the arriving link was
 *   reverse (reverse end). Only arrivals listed in incoming get this mapping.</li>
 *   <li>{@code ADPathCalculator}: at the start, or when the arriving link is not in the node's
 *   incoming list (it was reverse), every outgoing link is allowed; a Secondary node costs 20
 *   times its distance.</li>
 * </ul>
 * Costs are plain distances where AutoDrive uses drive times; enough to check which way a
 * manoeuvre is driven.
 */
public final class AutoDriveRouteRules {

    private AutoDriveRouteRules() {}

    public static boolean isReverse(MapNode from, MapNode to) { return from.outgoing.contains(to) && !to.incoming.contains(from); }

    private static double turn(MapNode in, MapNode wp, MapNode out) {
        double ax = wp.x - in.x, az = wp.z - in.z, bx = out.x - wp.x, bz = out.z - wp.z;
        double a = Math.toDegrees(Math.atan2(ax * bz - az * bx, ax * bx + az * bz));
        return Math.abs(a);
    }

    private static List<MapNode> allowed(MapNode prev, MapNode wp) {
        if (prev == null || !wp.incoming.contains(prev)) return wp.outgoing;
        List<MapNode> outs = new ArrayList<>();
        for (MapNode out : wp.outgoing) {
            boolean reverseStart = !out.incoming.contains(wp);
            boolean reverseEnd = out.incoming.contains(wp) && !wp.incoming.contains(prev);
            if (turn(prev, wp, out) <= 80 || reverseStart || reverseEnd) outs.add(out);
        }
        return outs;
    }

    /** The cheapest route from start to target as AutoDrive would drive it, or null. */
    public static List<MapNode> route(MapNode start, MapNode target) {
        // states are (previous node, node)
        Map<List<MapNode>, Double> dist = new HashMap<>();
        Map<List<MapNode>, List<MapNode>> back = new HashMap<>();
        PriorityQueue<Object[]> queue = new PriorityQueue<>(Comparator.comparingDouble(o -> (Double) o[0]));
        List<MapNode> s0 = Arrays.asList(null, start);
        dist.put(s0, 0.0);
        queue.add(new Object[]{0.0, s0});
        while (!queue.isEmpty()) {
            Object[] top = queue.poll();
            @SuppressWarnings("unchecked") List<MapNode> state = (List<MapNode>) top[1];
            double d = (Double) top[0];
            if (d > dist.get(state)) continue;
            MapNode wp = state.get(1);
            if (wp == target) {
                LinkedList<MapNode> path = new LinkedList<>();
                for (List<MapNode> s = state; s != null; s = back.get(s)) path.addFirst(s.get(1));
                return path;
            }
            for (MapNode out : allowed(state.get(0), wp)) {
                double cost = Math.hypot(out.x - wp.x, out.z - wp.z) * (MapNode.isSubprio(out.flag) ? 20 : 1);
                List<MapNode> next = Arrays.asList(wp, out);
                if (d + cost < dist.getOrDefault(next, Double.POSITIVE_INFINITY)) {
                    dist.put(next, d + cost);
                    back.put(next, state);
                    queue.add(new Object[]{d + cost, next});
                }
            }
        }
        return null;
    }
}
