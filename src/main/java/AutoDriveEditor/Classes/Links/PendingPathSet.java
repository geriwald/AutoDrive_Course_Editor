package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.awt.geom.Point2D;
import java.util.*;

/**
 * The links the Link tool has drawn but not written yet. Apply writes them all, as one undo
 * step, with the Tool panel's settings of that moment; Cancel drops them and creates nothing.
 */
public final class PendingPathSet {

    /** The terrain height at a world position, for new nodes off the network. */
    public interface Terrain {
        double heightAt(double x, double z);
    }

    /** The shared settings every pending path is written with. */
    public static final class Settings {
        public final LinkType type;
        public final int nodeFlag;
        public final double spacing;
        /** The Checks overlap distance: an intermediate node this close to another node is not written; 0 keeps them all. */
        public final double minDistance;

        public Settings(LinkType type, int nodeFlag, double spacing, double minDistance) {
            this.type = type;
            this.nodeFlag = nodeFlag;
            this.spacing = spacing;
            this.minDistance = minDistance;
        }
    }

    // one pending path as Apply writes it: its intermediate positions, their heights, and the ones it leaves out
    private static final class Plan {
        final List<Point2D> points;
        final double[] heights;
        final boolean[] dropped;

        Plan(List<Point2D> points, double startY, double endY) {
            this.points = points;
            int n = points.size();
            heights = new double[n];
            for (int i = 0; i < n; i++) heights[i] = startY + (endY - startY) * (i + 1) / (n + 1);
            dropped = new boolean[n];
        }
    }

    private final List<PendingPath> links = new ArrayList<>();
    private int lastDropped;
    private boolean curves;
    private int controlPoints = 1;
    // a destination Apply creates on an end's node when it has none
    private LinkEnd markerEnd;
    private String markerName, markerGroup;

    /** Adds a link with the set's shape; a pending path between the same two nodes is replaced by it. */
    public void add(PendingPath link) {
        links.removeIf(link::samePair);
        if (curves) link.makeCurve(controlPoints);
        links.add(link);
    }

    /** The shared shape: every pending path, and every link added later, is a curve or straight. */
    public void setCurves(boolean curved, int controlPointCount) {
        curves = curved;
        controlPoints = controlPointCount;
        for (PendingPath link : links) {
            if (curved) link.makeCurve(controlPointCount); else link.makeStraight();
        }
    }

    /** The number of handles every pending curve has. */
    public int getControlPoints() { return controlPoints; }

    public void setControlPoints(int count) {
        controlPoints = count;
        for (PendingPath link : links) link.setControlPoints(count);
    }

    /** Puts the handles of every pending path back to their default layout. */
    public void resetHandles() {
        for (PendingPath link : links) link.resetHandles();
    }

    /** Reverses every pending path. */
    public void reverseAll() {
        for (PendingPath link : links) link.reverse();
    }

    public List<PendingPath> getLinks() { return Collections.unmodifiableList(links); }

    public int size() { return links.size(); }

    public boolean isEmpty() { return links.isEmpty(); }

    public void cancel() {
        links.clear();
        markerEnd = null;
    }

    /** Apply also creates a destination on that end's node, in the same undo step, unless the node has one. */
    public void setMarker(LinkEnd end, String name, String group) {
        markerEnd = end;
        markerName = name;
        markerGroup = group;
    }

    /**
     * After an end was moved: a path whose two ends are now the same node is dropped, and of two
     * paths between the same two nodes the later one is kept, as when it is drawn.
     */
    public void normalize() {
        links.removeIf(link -> link.getStart().sameAs(link.getEnd()));
        for (int i = links.size() - 1; i > 0; i--) {
            PendingPath later = links.get(i);
            for (int j = i - 1; j >= 0; j--) {
                if (links.get(j).samePair(later)) {
                    links.remove(j);
                    i--;
                }
            }
        }
    }

    /** The new end of a pending path within the distance of the world point, or null; a new link may start there. */
    public LinkEnd newEndNear(double x, double z, double distance) {
        return newEndNear(x, z, distance, null);
    }

    /** As {@link #newEndNear(double, double, double)}, leaving out one end (the one being dragged). */
    public LinkEnd newEndNear(double x, double z, double distance, LinkEnd ignored) {
        for (PendingPath link : links) {
            for (LinkEnd end : new LinkEnd[]{link.getStart(), link.getEnd()}) {
                if (end == ignored) continue;
                if (end.isNew() && Math.hypot(end.getX() - x, end.getZ() - z) <= distance) return end;
            }
        }
        return null;
    }

    /**
     * Writes every pending path and empties the set. An intermediate node that would lie within
     * the overlap distance of another node (an existing node, an end, or an intermediate node
     * kept before it, in path order) is left out: its path links straight over it.
     * @return the undo step, or null when nothing was pending
     */
    public LinkEdit apply(Settings settings, Terrain terrain) {
        lastDropped = 0;
        if (links.isEmpty()) return null;
        List<Plan> plans = plan(settings, terrain);
        LinkEdit.Builder edit = new LinkEdit.Builder();
        Map<String, TreeMap<Double, MapNode>> inserted = new HashMap<>();
        for (int k = 0; k < links.size(); k++) {
            PendingPath link = links.get(k);
            Plan plan = plans.get(k);
            MapNode start = resolve(link.getStart(), edit, settings, terrain, inserted);
            MapNode end = resolve(link.getEnd(), edit, settings, terrain, inserted);
            List<MapNode> chain = new ArrayList<>();
            chain.add(start);
            for (int i = 0; i < plan.points.size(); i++) {
                if (plan.dropped[i]) {
                    lastDropped++;
                    continue;
                }
                Point2D p = plan.points.get(i);
                chain.add(edit.newNode(p.getX(), plan.heights[i], p.getY(), settings.nodeFlag));
            }
            chain.add(end);
            LinkType type = link.getFixedType() != null ? link.getFixedType() : settings.type;
            for (int i = 0; i + 1 < chain.size(); i++) {
                edit.touch(chain.get(i)).touch(chain.get(i + 1));
                LinkKinds.set(chain.get(i), chain.get(i + 1), type);
            }
        }
        if (markerEnd != null) {
            MapNode node = resolve(markerEnd, edit, settings, terrain, inserted);
            if (!node.hasMapMarker()) edit.marker(node, markerName, markerGroup);
            markerEnd = null;
        }
        for (PendingPath link : links) {
            link.getStart().created = null;
            link.getEnd().created = null;
        }
        links.clear();
        return edit.finish();
    }

    /** The number of intermediate nodes the last Apply left out for being too close to another node. */
    public int droppedByLastApply() { return lastDropped; }

    /** For the preview: per pending path, which of its intermediate positions Apply would leave out. */
    public Map<PendingPath, boolean[]> droppedIntermediates(Settings settings, Terrain terrain) {
        Map<PendingPath, boolean[]> result = new IdentityHashMap<>();
        List<Plan> plans = plan(settings, terrain);
        for (int k = 0; k < links.size(); k++) result.put(links.get(k), plans.get(k).dropped);
        return result;
    }

    // every path's intermediate nodes, deciding in path order which ones are too close to a node
    // already there: the network's nodes, every path end, and the intermediate nodes kept so far
    private List<Plan> plan(Settings settings, Terrain terrain) {
        List<Plan> plans = new ArrayList<>();
        for (PendingPath link : links) {
            plans.add(new Plan(link.intermediates(settings.spacing), heightOf(link.getStart(), terrain), heightOf(link.getEnd(), terrain)));
        }
        double d = settings.minDistance;
        if (!(d > 0)) return plans;
        double minX = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (Plan plan : plans) {
            for (Point2D p : plan.points) {
                minX = Math.min(minX, p.getX()); maxX = Math.max(maxX, p.getX());
                minZ = Math.min(minZ, p.getY()); maxZ = Math.max(maxZ, p.getY());
            }
        }
        if (minX > maxX) return plans;
        PointGrid taken = new PointGrid(d);
        for (MapNode n : RoadMap.networkNodesList) {
            if (n.x >= minX - d && n.x <= maxX + d && n.z >= minZ - d && n.z <= maxZ + d) taken.add(n.x, n.y, n.z);
        }
        for (PendingPath link : links) {
            for (LinkEnd e : new LinkEnd[]{link.getStart(), link.getEnd()}) {
                if (e.isNew()) taken.add(e.getX(), heightOf(e, terrain), e.getZ());
            }
        }
        for (Plan plan : plans) {
            for (int i = 0; i < plan.points.size(); i++) {
                Point2D p = plan.points.get(i);
                if (taken.anyWithin(p.getX(), plan.heights[i], p.getY())) plan.dropped[i] = true;
                else taken.add(p.getX(), plan.heights[i], p.getY());
            }
        }
        return plans;
    }

    // the height an end's node has, or will have once created
    private static double heightOf(LinkEnd end, Terrain terrain) {
        if (!end.isNew()) return end.getNode().y;
        if (end.getLink() != null) return end.getLink().y();
        return terrain.heightAt(end.getX(), end.getZ());
    }

    // points in square cells one distance wide (x, z), compared in 3D as the overlap check does
    private static final class PointGrid {
        private final double d;
        private final Map<Long, List<double[]>> cells = new HashMap<>();

        PointGrid(double d) { this.d = d; }

        private static long key(long cx, long cz) { return (cx << 32) ^ (cz & 0xffffffffL); }

        void add(double x, double y, double z) {
            cells.computeIfAbsent(key((long) Math.floor(x / d), (long) Math.floor(z / d)), k -> new ArrayList<>(2)).add(new double[]{x, y, z});
        }

        boolean anyWithin(double x, double y, double z) {
            long cx = (long) Math.floor(x / d), cz = (long) Math.floor(z / d);
            for (long dx = -1; dx <= 1; dx++) for (long dz = -1; dz <= 1; dz++) {
                List<double[]> cell = cells.get(key(cx + dx, cz + dz));
                if (cell == null) continue;
                for (double[] q : cell) {
                    double ex = q[0] - x, ey = q[1] - y, ez = q[2] - z;
                    if (ex * ex + ey * ey + ez * ez <= d * d) return true;
                }
            }
            return false;
        }
    }

    // an existing node, or the node made for a new end (once, even when two links share the end).
    // Several new ends on one existing link are inserted in their order along it: each splits the
    // piece of the link that is left between the nodes inserted before it (inserted: per link,
    // the nodes put on it so far by their fraction from its lower-id node)
    private static MapNode resolve(LinkEnd end, LinkEdit.Builder edit, Settings settings, Terrain terrain,
                                   Map<String, TreeMap<Double, MapNode>> inserted) {
        if (!end.isNew()) return end.getNode();
        if (end.created != null) return end.created;
        ConnectionSplitter.Hit hit = end.getLink();
        if (hit != null) {
            boolean startLow = hit.start.id <= hit.end.id;
            MapNode low = startLow ? hit.start : hit.end, high = startLow ? hit.end : hit.start;
            double t = startLow ? hit.t : 1 - hit.t;
            TreeMap<Double, MapNode> onLink = inserted.computeIfAbsent(low.id + ":" + high.id, k -> new TreeMap<>());
            Map.Entry<Double, MapNode> lower = onLink.lowerEntry(t), higher = onLink.higherEntry(t);
            MapNode left = lower != null ? lower.getValue() : low, right = higher != null ? higher.getValue() : high;
            edit.touch(left).touch(right);
            MapNode n = edit.newNode(hit.x, hit.y(), hit.z, end.flagOr(settings.nodeFlag));
            ConnectionSplitter.split(left, right, n);
            onLink.put(t, n);
            end.created = n;
        } else {
            end.created = edit.newNode(end.getX(), terrain.heightAt(end.getX(), end.getZ()), end.getZ(), end.flagOr(settings.nodeFlag));
        }
        return end.created;
    }
}
