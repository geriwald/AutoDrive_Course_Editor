package AutoDriveEditor.RoadNetwork;

import java.awt.geom.Point2D;
import java.util.*;

/**
 * What a "Merge into two-way" will do, computed by {@link LaneMerger} without touching the network
 * (spec 2026-12-01-merge-parallel-one-ways): the lane nodes it removes, the inner anchors it moves
 * onto the merged path, the nodes it merges, the lane links it drops, and the new two-way spans
 * between consecutive anchors. The preview draws it; {@code NetworkEdit.mergeLanes} applies it.
 */
public final class LaneMergePlan {

    /** One span of the merged path, between two consecutive anchors, each link two-way. */
    public static final class Span {
        public final MapNode first, last;
        /** The anchors' positions after the merge, {x, y, z}. */
        public final double[] firstAt, lastAt;
        /** The new nodes, from first to last, each as {x, y, z}. */
        public final List<double[]> created;

        Span(MapNode first, double[] firstAt, MapNode last, double[] lastAt, List<double[]> created) {
            this.first = first;
            this.last = last;
            this.firstAt = firstAt;
            this.lastAt = lastAt;
            this.created = Collections.unmodifiableList(created);
        }

        /** The span after the merge, in plan (x, z): first, the new nodes, last. */
        public List<Point2D> chain() {
            List<Point2D> chain = new ArrayList<>(created.size() + 2);
            chain.add(new Point2D.Double(firstAt[0], firstAt[2]));
            for (double[] q : created) chain.add(new Point2D.Double(q[0], q[2]));
            chain.add(new Point2D.Double(lastAt[0], lastAt[2]));
            return chain;
        }
    }

    /** Null when the merge can be done; else the locale key of the reason. */
    public final String refusalKey;
    /** The values of the refusal message: {gap}, {length}, {lane}. */
    public final Map<String, String> refusalArgs;
    /** The two lanes as they are now, in their driving order, end nodes included. */
    public final List<List<MapNode>> lanes;
    public final List<Span> spans;
    /** Lane nodes that go. */
    public final List<MapNode> removed;
    /** Inner anchors and their new positions {x, y, z}. */
    public final Map<MapNode, double[]> moves;
    /** Pairs {dropped, kept}: every link of the dropped node moves to the kept one, and the dropped node goes. */
    public final List<MapNode[]> merges;
    /** The lane links that go, as {from, to}. */
    public final List<MapNode[]> unlinks;
    /** The flag of the new nodes. */
    public final int flag;
    /** The number of inner anchors kept on the merged path, and of ends where two nodes merged. */
    public final int anchors, endsMerged;

    private LaneMergePlan(String refusalKey, Map<String, String> refusalArgs, List<List<MapNode>> lanes, List<Span> spans,
                          List<MapNode> removed, Map<MapNode, double[]> moves, List<MapNode[]> merges, List<MapNode[]> unlinks,
                          int flag, int anchors, int endsMerged) {
        this.refusalKey = refusalKey;
        this.refusalArgs = Collections.unmodifiableMap(refusalArgs);
        this.lanes = Collections.unmodifiableList(lanes);
        this.spans = Collections.unmodifiableList(spans);
        this.removed = Collections.unmodifiableList(removed);
        this.moves = Collections.unmodifiableMap(moves);
        this.merges = Collections.unmodifiableList(merges);
        this.unlinks = Collections.unmodifiableList(unlinks);
        this.flag = flag;
        this.anchors = anchors;
        this.endsMerged = endsMerged;
    }

    static LaneMergePlan refused(String key, Map<String, String> args) {
        return new LaneMergePlan(key, args, Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                Collections.emptyMap(), Collections.emptyList(), Collections.emptyList(), 0, 0, 0);
    }

    static LaneMergePlan of(List<List<MapNode>> lanes, List<Span> spans, List<MapNode> removed, Map<MapNode, double[]> moves,
                            List<MapNode[]> merges, List<MapNode[]> unlinks, int flag, int anchors, int endsMerged) {
        return new LaneMergePlan(null, Collections.emptyMap(), lanes, spans, removed, moves, merges, unlinks, flag, anchors, endsMerged);
    }

    public boolean isRefused() { return refusalKey != null; }

    /** The lane nodes that disappear: removed, and merged into another node. */
    public int oldCount() {
        int n = removed.size();
        Set<MapNode> lane = Collections.newSetFromMap(new IdentityHashMap<>());
        for (List<MapNode> l : lanes) lane.addAll(l);
        for (MapNode[] m : merges) if (lane.contains(m[0])) n++;
        return n;
    }

    public int createdCount() {
        int n = 0;
        for (Span s : spans) n += s.created.size();
        return n;
    }
}
