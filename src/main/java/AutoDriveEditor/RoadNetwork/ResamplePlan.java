package AutoDriveEditor.RoadNetwork;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What a resample will do, computed by {@link PathResampler} without touching the network: for
 * each span between two kept nodes (anchors), the old nodes it removes and the new nodes it
 * creates. The preview draws it; {@code ResampleEdit} applies it as one undo step.
 */
public final class ResamplePlan {

    /** One span: the part of a path between two consecutive anchors. */
    public static final class Span {
        /** The anchors at its ends, in the path's order; the same node for a loop with one anchor. */
        public final MapNode first, last;
        /** The old nodes inside the span, from first to last. */
        public final List<MapNode> removed;
        /** The new nodes, from first to last, each as {x, y, z}. */
        public final List<double[]> created;
        /** The type of every link of the span. */
        public final LinkType type;
        /** True when the links are driven forward from first to last (always true for two-way). */
        public final boolean forward;
        /** The flag of the new nodes. */
        public final int flag;

        Span(MapNode first, MapNode last, List<MapNode> removed, List<double[]> created, LinkType type, boolean forward, int flag) {
            this.first = first;
            this.last = last;
            this.removed = Collections.unmodifiableList(removed);
            this.created = Collections.unmodifiableList(created);
            this.type = type;
            this.forward = forward;
            this.flag = flag;
        }

        /** The node the span's links are driven forward from. */
        public MapNode from() { return forward ? first : last; }

        /** The span after the resample, in plan (x, z): first, the new nodes, last. */
        public List<Point2D> chain() {
            List<Point2D> chain = new ArrayList<>(created.size() + 2);
            chain.add(new Point2D.Double(first.x, first.z));
            for (double[] q : created) chain.add(new Point2D.Double(q[0], q[2]));
            chain.add(new Point2D.Double(last.x, last.z));
            return chain;
        }
    }

    public final List<Span> spans;
    /** The number of paths with at least one span to resample. */
    public final int paths;
    /** Selected nodes that no span uses: junctions alone, isolated nodes, nodes on unsupported links. */
    public final int skipped;

    ResamplePlan(List<Span> spans, int paths, int skipped) {
        this.spans = Collections.unmodifiableList(spans);
        this.paths = paths;
        this.skipped = skipped;
    }

    public boolean isEmpty() { return spans.isEmpty(); }

    public int removedCount() {
        int n = 0;
        for (Span s : spans) n += s.removed.size();
        return n;
    }

    public int createdCount() {
        int n = 0;
        for (Span s : spans) n += s.created.size();
        return n;
    }
}
