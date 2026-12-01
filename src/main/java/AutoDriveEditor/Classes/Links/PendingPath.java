package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.Classes.Curves.AdaptiveSpacing;
import AutoDriveEditor.Classes.Curves.BezierCurve;
import AutoDriveEditor.Classes.Curves.HandleConstraint;
import AutoDriveEditor.Classes.Curves.TangentJunction;
import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * A link whose end is placed but which is not in the network yet: a straight chord from start to
 * end, or a Bézier curve. Switching a curve back to straight keeps its handles, so switching to
 * curve again in the same edit puts them back.
 */
public final class PendingPath {

    private LinkEnd start;
    private LinkEnd end;
    private BezierCurve curve;
    private List<Point2D> savedHandles;
    private LinkType fixedType;
    private boolean noIntermediates;

    public PendingPath(LinkEnd start, LinkEnd end) {
        this.start = start;
        this.end = end;
    }

    public LinkEnd getStart() { return start; }

    public LinkEnd getEnd() { return end; }

    public boolean isCurve() { return curve != null; }

    /** The link type Apply writes for this path whatever the set's type, or null to follow the set (manoeuvres). */
    public LinkType getFixedType() { return fixedType; }

    public PendingPath withFixedType(LinkType type) {
        fixedType = type;
        return this;
    }

    /** A straight path written as one link, whatever its length (a manoeuvre's link that must have no node in its span). */
    public PendingPath withoutIntermediates() {
        noIntermediates = true;
        return this;
    }

    /** The curve's geometry, or null for a straight link. */
    public BezierCurve getCurve() { return curve; }

    /** True when both links join the same two nodes, in either direction. */
    public boolean samePair(PendingPath other) {
        return (start.sameAs(other.start) && end.sameAs(other.end)) || (start.sameAs(other.end) && end.sameAs(other.start));
    }

    /**
     * Turns the link into a curve with the handles it had before, else the default handles. When
     * both ends are on roads that cross in front of them, the default handles continue both roads:
     * one control point sits where they cross, more draw the same curve ({@link TangentJunction}).
     * Otherwise, with two or more control points, the first and last handles still sit on their
     * end's road line ({@link #outerLine}), the line Ctrl slides them on.
     */
    public void makeCurve(int controlPoints) {
        if (curve != null) return;
        curve = new BezierCurve(anchor(start), anchor(end));
        curve.setNumCurrentControlPoints(controlPoints);
        if (savedHandles != null) {
            curve.setHandlePositions(savedHandles);
            return;
        }
        curve.setEndLines(outerLine(true), outerLine(false));
    }

    /**
     * Forgets the handles the user moved: a curve gets its default handles again (see
     * {@link #makeCurve}), and a straight link becomes a curve with them.
     */
    public void resetHandles() {
        savedHandles = null;
        if (curve != null) curve.resetHandles(outerLine(true), outerLine(false));
    }

    /**
     * The outer line of one end: its road extended beyond it, the line a Ctrl-dragged handle of
     * that end slides along ({@link HandleConstraint}). Null for an end without links.
     */
    public HandleConstraint.Line outerLine(boolean atStart) {
        LinkEnd e = atStart ? start : end;
        return HandleConstraint.outerLine(position(e), linksOf(e), position(atStart ? end : start));
    }

    private static Point2D position(LinkEnd e) { return new Point2D.Double(e.getX(), e.getZ()); }

    // the nodes an end is linked to in the network: an existing node's links, or the two ends
    // of the link a new end is inserted on
    private static List<Point2D> linksOf(LinkEnd e) {
        List<Point2D> links = new ArrayList<>();
        if (!e.isNew()) {
            for (MapNode n : e.getNode().incoming) links.add(new Point2D.Double(n.x, n.z));
            for (MapNode n : e.getNode().outgoing) links.add(new Point2D.Double(n.x, n.z));
        } else if (e.getLink() != null) {
            ConnectionSplitter.Hit hit = e.getLink();
            links.add(new Point2D.Double(hit.start.x, hit.start.z));
            links.add(new Point2D.Double(hit.end.x, hit.end.z));
        }
        return links;
    }

    /**
     * Puts another end in place of the start or the end. A curve whose handles the user has not
     * moved gets its default handles for the new chord; moved handles stay where they are.
     */
    public void setEnd(boolean atStart, LinkEnd e) {
        if (atStart) start = e; else end = e;
        if (curve == null) return;
        int count = curve.getNumCurrentControlPoints();
        List<Point2D> kept = curve.isHandlesMovedByUser() ? curve.getHandlePositions() : null;
        curve = null;
        savedHandles = kept;
        makeCurve(count);
    }

    public void makeStraight() {
        if (curve == null) return;
        savedHandles = curve.getHandlePositions();
        curve = null;
    }

    public void setControlPoints(int count) {
        if (curve != null) curve.setNumCurrentControlPoints(count);
    }

    /** Swaps the start and the end; a curve keeps its shape. */
    public void reverse() {
        LinkEnd s = start;
        start = end;
        end = s;
        if (curve != null) curve.swapCurveDirection();
        savedHandles = null;
    }

    // the node the curve is drawn from: the existing node, or a stand-in at a new end's place
    private static MapNode anchor(LinkEnd e) {
        return e.isNew() ? new MapNode(-1, e.getX(), -1, e.getZ(), MapNode.NODE_FLAG_REGULAR, false) : e.getNode();
    }

    /**
     * The intermediate node positions: along the chord at equal distances no longer than the
     * spacing; along the curve no further apart than the spacing and closer where it bends
     * ({@link AdaptiveSpacing}).
     */
    public List<Point2D> intermediates(double spacing) {
        if (curve == null && noIntermediates) return new ArrayList<>();
        if (curve == null) return chord(start.getX(), start.getZ(), end.getX(), end.getZ(), spacing);
        curve.refreshPreview();
        List<Point2D> points = new ArrayList<>();
        for (MapNode n : curve.getCurvePreviewNodesList()) points.add(new Point2D.Double(n.x, n.z));
        return points;
    }

    /** The intermediate positions of a straight chord, see {@link #intermediates(double)}. */
    public static List<Point2D> chord(double sx, double sz, double ex, double ez, double spacing) {
        return AdaptiveSpacing.intermediates(t -> new Point2D.Double(sx + t * (ex - sx), sz + t * (ez - sz)), spacing, 1);
    }
}
