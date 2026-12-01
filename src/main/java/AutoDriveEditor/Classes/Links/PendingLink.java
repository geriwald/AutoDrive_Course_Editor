package AutoDriveEditor.Classes.Links;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/** A link whose end is placed but which is not in the network yet: a straight chord from start to end. */
public final class PendingLink {

    private final LinkEnd start;
    private final LinkEnd end;

    public PendingLink(LinkEnd start, LinkEnd end) {
        this.start = start;
        this.end = end;
    }

    public LinkEnd getStart() { return start; }

    public LinkEnd getEnd() { return end; }

    /** True when both links join the same two nodes, in either direction. */
    public boolean samePair(PendingLink other) {
        return (start.sameAs(other.start) && end.sameAs(other.end)) || (start.sameAs(other.end) && end.sameAs(other.start));
    }

    /**
     * The intermediate node positions, evenly spread along the chord: as many segments as the
     * length divided by the spacing, rounded, and no intermediate node below two segments.
     */
    public List<Point2D> intermediates(double spacing) {
        return chord(start.getX(), start.getZ(), end.getX(), end.getZ(), spacing);
    }

    /** The intermediate positions of a straight chord, see {@link #intermediates(double)}. */
    public static List<Point2D> chord(double sx, double sz, double ex, double ez, double spacing) {
        List<Point2D> points = new ArrayList<>();
        int segments = (int) Math.round(Math.hypot(ex - sx, ez - sz) / spacing);
        for (int i = 1; i < segments; i++) {
            double t = (double) i / segments;
            points.add(new Point2D.Double(sx + t * (ex - sx), sz + t * (ez - sz)));
        }
        return points;
    }
}
