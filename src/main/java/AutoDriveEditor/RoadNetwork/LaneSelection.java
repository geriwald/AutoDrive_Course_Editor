package AutoDriveEditor.RoadNetwork;

import java.util.*;

/**
 * The two one-way lanes of a "Merge into two-way" (spec 2026-12-01-merge-parallel-one-ways, 3.1),
 * read from the selection, or why the selection cannot be read as two lanes (a locale key).
 * <p>
 * A lane follows one-way links between selected nodes. It also crosses an unselected junction when
 * the run enters it from a selected node and leaves it to exactly one selected node in the same
 * direction (a turn under 90 degrees), because a double-click stops at junctions. Two lanes may share an end node (see {@link #sharedEnds}). A lane's first and last nodes are its end
 * nodes: the node just beyond the selection (usually a junction), or the last selected node when
 * the run stops there. Pure: the network is read, never changed.
 */
public final class LaneSelection {

    public static final String TWO_LANES = "merge_lanes_refuse_two_lanes";
    public static final String NOT_ONE_WAY = "merge_lanes_refuse_not_one_way";
    public static final String BRANCH = "merge_lanes_refuse_branch";
    public static final String TURN = "merge_lanes_refuse_turn";

    /** A one-way lane in its driving order, its end nodes included. */
    public static final class Lane {
        public final List<MapNode> nodes;
        /** The unselected junctions the lane crosses. */
        public final Set<MapNode> crossed;

        Lane(List<MapNode> nodes, Set<MapNode> crossed) {
            this.nodes = Collections.unmodifiableList(nodes);
            this.crossed = crossed;
        }

        public MapNode first() { return nodes.get(0); }

        public MapNode last() { return nodes.get(nodes.size() - 1); }
    }

    public final List<Lane> lanes;
    /** Null when the selection holds two lanes. */
    public final String refusalKey;
    final PathWalk walk;

    private LaneSelection(List<Lane> lanes, String refusalKey, PathWalk walk) {
        this.lanes = Collections.unmodifiableList(lanes);
        this.refusalKey = refusalKey;
        this.walk = walk;
    }

    private static LaneSelection refuse(String key, PathWalk walk) {
        return new LaneSelection(Collections.emptyList(), key, walk);
    }

    public static LaneSelection of(Collection<MapNode> network, Collection<MapNode> selection) {
        return of(new PathWalk(network), selection);
    }

    static LaneSelection of(PathWalk walk, Collection<MapNode> selection) {
        Set<MapNode> sel = identitySet();
        sel.addAll(selection);
        Map<MapNode, MapNode> next = new IdentityHashMap<>(), prev = new IdentityHashMap<>();
        Map<MapNode, MapNode> endBefore = new IdentityHashMap<>(), endAfter = new IdentityHashMap<>();
        Set<MapNode> crossed = identitySet();

        for (MapNode u : selection) {
            for (MapNode v : laneNeighbours(walk, u, sel)) {
                boolean out = LinkKinds.kindOf(u, v) == LinkType.ONE_WAY, in = LinkKinds.kindOf(v, u) == LinkType.ONE_WAY;
                if (!out && !in) {
                    if (sel.contains(v)) return refuse(NOT_ONE_WAY, walk);
                    continue; // the lane stops at u; the other link is a road of the end node
                }
                if (!out) continue; // the in-link is seen from v's side, or below as an end
                if (sel.contains(v)) {
                    if (!edge(next, prev, u, v)) return refuse(BRANCH, walk);
                    continue;
                }
                MapNode w = crossing(walk, u, v, sel);
                if (w != null) {
                    if (!edge(next, prev, u, v) || !edge(next, prev, v, w)) return refuse(BRANCH, walk);
                    crossed.add(v);
                } else if (endAfter.put(u, v) != null) {
                    return refuse(BRANCH, walk);
                }
            }
        }
        for (MapNode u : selection) {
            for (MapNode v : laneNeighbours(walk, u, sel)) {
                if (sel.contains(v) || crossed.contains(v) || LinkKinds.kindOf(v, u) != LinkType.ONE_WAY) continue;
                if (prev.containsKey(u) || endBefore.put(u, v) != null) return refuse(BRANCH, walk);
            }
            if (next.containsKey(u) && endAfter.containsKey(u)) return refuse(BRANCH, walk);
        }

        // a shared end: the two lanes are one chain of next-links through it, doubling back there
        Set<MapNode> shared = sharedEnds(walk, selection, next, prev);

        List<Lane> lanes = new ArrayList<>();
        Set<MapNode> placed = identitySet();
        for (MapNode s : selection) {
            if ((prev.containsKey(s) && !shared.contains(s)) || (placed.contains(s) && !shared.contains(s))) continue;
            List<MapNode> nodes = new ArrayList<>();
            Set<MapNode> laneCrossed = identitySet();
            if (endBefore.containsKey(s)) nodes.add(endBefore.get(s));
            MapNode cur = s, last = s;
            while (cur != null) {
                placed.add(cur);
                nodes.add(cur);
                if (crossed.contains(cur)) laneCrossed.add(cur);
                last = cur;
                cur = next.get(cur);
                if (cur != null && shared.contains(cur)) {
                    nodes.add(cur);
                    last = null;
                    break;
                }
            }
            if (last != null && endAfter.containsKey(last)) nodes.add(endAfter.get(last));
            lanes.add(new Lane(nodes, laneCrossed));
        }
        for (MapNode s : selection) if (!placed.contains(s)) return refuse(TURN, walk); // a closed one-way ring
        if (lanes.size() == 1 && folds(lanes.get(0).nodes)) return refuse(TURN, walk);
        if (lanes.size() != 2) return refuse(TWO_LANES, walk);
        for (Lane lane : lanes) if (lane.nodes.size() < 2) return refuse(TWO_LANES, walk);
        return new LaneSelection(lanes, null, walk);
    }


    /**
     * The selected nodes where two lanes meet head to head: a node both lanes start from or arrive
     * at, because they share that end. In the chain of next-links it is a node whose way in and
     * way out double back (more than 90 degrees), and either a junction, or part of a closed loop
     * (the lanes share both ends). A lone doubling back on an open chain is a recording's turn,
     * and stays refused.
     */
    private static Set<MapNode> sharedEnds(PathWalk walk, Collection<MapNode> selection,
                                           Map<MapNode, MapNode> next, Map<MapNode, MapNode> prev) {
        Set<MapNode> shared = identitySet();
        for (MapNode u : selection) {
            MapNode p = prev.get(u), n = next.get(u);
            if (p == null || n == null) continue;
            double ax = u.x - p.x, az = u.z - p.z, bx = n.x - u.x, bz = n.z - u.z;
            if (ax * bx + az * bz >= 0) continue;
            if (walk.neighbours(u).size() >= 3 || onCycle(u, next)) shared.add(u);
        }
        return shared;
    }

    private static boolean onCycle(MapNode u, Map<MapNode, MapNode> next) {
        int steps = 0;
        for (MapNode cur = next.get(u); cur != null && steps <= next.size(); cur = next.get(cur), steps++) if (cur == u) return true;
        return false;
    }

    // a simple node's lane neighbours are all of them; a selected junction's are its selected ones
    private static List<MapNode> laneNeighbours(PathWalk walk, MapNode u, Set<MapNode> sel) {
        List<MapNode> around = walk.neighbours(u);
        if (around.size() <= 2) return around;
        List<MapNode> lane = new ArrayList<>();
        for (MapNode v : around) if (sel.contains(v)) lane.add(v);
        return lane;
    }

    // the one selected node an unselected junction v leads to, one way, coming from u; else null
    private static MapNode crossing(PathWalk walk, MapNode u, MapNode v, Set<MapNode> sel) {
        MapNode found = null;
        for (MapNode w : walk.neighbours(v)) {
            if (w == u || !sel.contains(w) || LinkKinds.kindOf(v, w) != LinkType.ONE_WAY) continue;
            // the run goes on through v: a junction where one lane ends and the other starts turns back
            double ax = v.x - u.x, az = v.z - u.z, bx = w.x - v.x, bz = w.z - v.z;
            if (ax * bx + az * bz <= 0) continue;
            if (found != null) return null;
            found = w;
        }
        return found;
    }

    private static boolean edge(Map<MapNode, MapNode> next, Map<MapNode, MapNode> prev, MapNode u, MapNode v) {
        MapNode n = next.get(u), p = prev.get(v);
        if ((n != null && n != v) || (p != null && p != u)) return false;
        next.put(u, v);
        prev.put(v, u);
        return true;
    }

    // a single lane that turns back on itself: both lanes recorded through a turnaround
    private static boolean folds(List<MapNode> nodes) {
        if (nodes.size() < 3) return false;
        MapNode a = nodes.get(0), b = nodes.get(1), c = nodes.get(nodes.size() - 2), d = nodes.get(nodes.size() - 1);
        double ux = b.x - a.x, uz = b.z - a.z, vx = d.x - c.x, vz = d.z - c.z;
        double lu = Math.hypot(ux, uz), lv = Math.hypot(vx, vz);
        if (lu == 0 || lv == 0) return false;
        return (ux * vx + uz * vz) / (lu * lv) <= Math.cos(Math.toRadians(135));
    }

    private static Set<MapNode> identitySet() { return Collections.newSetFromMap(new IdentityHashMap<>()); }
}
