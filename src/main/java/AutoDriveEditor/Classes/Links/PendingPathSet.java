package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;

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

        public Settings(LinkType type, int nodeFlag, double spacing) {
            this.type = type;
            this.nodeFlag = nodeFlag;
            this.spacing = spacing;
        }
    }

    private final List<PendingPath> links = new ArrayList<>();
    private boolean curves;
    private int controlPoints = 1;

    /**
     * Adds a link with the set's shape; a pending path between the same two nodes is replaced by
     * it. A curve that continues the roads at both ends gets one control point, and so does every
     * pending curve: the count is shared.
     */
    public void add(PendingPath link) {
        links.removeIf(link::samePair);
        boolean junction = curves && link.makeCurve(controlPoints);
        links.add(link);
        if (junction) setControlPoints(1);
    }

    /**
     * The shared shape: every pending path, and every link added later, is a curve or straight.
     * When a path becoming a curve continues the roads at both ends, the shared count becomes 1.
     */
    public void setCurves(boolean curved, int controlPointCount) {
        curves = curved;
        controlPoints = controlPointCount;
        boolean junction = false;
        for (PendingPath link : links) {
            if (curved) junction |= link.makeCurve(controlPointCount); else link.makeStraight();
        }
        if (junction) setControlPoints(1);
    }

    /** The number of handles every pending curve has. */
    public int getControlPoints() { return controlPoints; }

    public void setControlPoints(int count) {
        controlPoints = count;
        for (PendingPath link : links) link.setControlPoints(count);
    }

    /** Reverses every pending path. */
    public void reverseAll() {
        for (PendingPath link : links) link.reverse();
    }

    public List<PendingPath> getLinks() { return Collections.unmodifiableList(links); }

    public int size() { return links.size(); }

    public boolean isEmpty() { return links.isEmpty(); }

    public void cancel() { links.clear(); }

    /** The new end of a pending path within the distance of the world point, or null; a new link may start there. */
    public LinkEnd newEndNear(double x, double z, double distance) {
        for (PendingPath link : links) {
            for (LinkEnd end : new LinkEnd[]{link.getStart(), link.getEnd()}) {
                if (end.isNew() && Math.hypot(end.getX() - x, end.getZ() - z) <= distance) return end;
            }
        }
        return null;
    }

    /**
     * Writes every pending path and empties the set.
     * @return the undo step, or null when nothing was pending
     */
    public LinkEdit apply(Settings settings, Terrain terrain) {
        if (links.isEmpty()) return null;
        LinkEdit.Builder edit = new LinkEdit.Builder();
        for (PendingPath link : links) {
            MapNode start = resolve(link.getStart(), edit, settings, terrain);
            MapNode end = resolve(link.getEnd(), edit, settings, terrain);
            List<Point2D> points = link.intermediates(settings.spacing);
            List<MapNode> chain = new ArrayList<>();
            chain.add(start);
            for (int i = 0; i < points.size(); i++) {
                double y = start.y + (end.y - start.y) * (i + 1) / (points.size() + 1);
                chain.add(edit.newNode(points.get(i).getX(), y, points.get(i).getY(), settings.nodeFlag));
            }
            chain.add(end);
            for (int i = 0; i + 1 < chain.size(); i++) {
                edit.touch(chain.get(i)).touch(chain.get(i + 1));
                LinkKinds.set(chain.get(i), chain.get(i + 1), settings.type);
            }
        }
        for (PendingPath link : links) {
            link.getStart().created = null;
            link.getEnd().created = null;
        }
        links.clear();
        return edit.finish();
    }

    // an existing node, or the node made for a new end (once, even when two links share the end)
    private static MapNode resolve(LinkEnd end, LinkEdit.Builder edit, Settings settings, Terrain terrain) {
        if (!end.isNew()) return end.getNode();
        if (end.created != null) return end.created;
        ConnectionSplitter.Hit hit = end.getLink();
        if (hit != null) {
            edit.touch(hit.start).touch(hit.end);
            MapNode n = edit.newNode(hit.x, hit.y(), hit.z, settings.nodeFlag);
            ConnectionSplitter.split(hit.start, hit.end, n);
            end.created = n;
        } else {
            end.created = edit.newNode(end.getX(), terrain.heightAt(end.getX(), end.getZ()), end.getZ(), settings.nodeFlag);
        }
        return end.created;
    }
}
