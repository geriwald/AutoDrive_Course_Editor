package AutoDriveEditor.GUI.Labels;

import AutoDriveEditor.GUI.Checks.NetworkChecks;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.util.Collections;

/** What the link hover box tells about the link between two nodes, read from their link lists. */
final class LinkFacts {

    /** null when the two lists do not make one of the four link types */
    final LinkType type;
    /** the ends in the way the link is driven: the one-way direction of a Reverse + one-way pair */
    final MapNode from, to;
    /** leads into a secondary node (a two-way link: into either) */
    final boolean secondary;
    /** in metres, heights included, like the long links check */
    final double length;
    /** the corner speed at the slower end, for the ways the link is driven forwards; infinite when no turn slows it */
    final double slowestEndKmh;
    /** a half of it is a reverse link, driven backwards */
    final boolean reversing;
    /** a direction stored twice in a list */
    final boolean repeated;
    /** an incoming entry of one end without its link */
    final boolean orphan;

    private LinkFacts(LinkType type, MapNode from, MapNode to, boolean secondary, double length, double slowestEndKmh,
                      boolean reversing, boolean repeated, boolean orphan) {
        this.type = type;
        this.from = from;
        this.to = to;
        this.secondary = secondary;
        this.length = length;
        this.slowestEndKmh = slowestEndKmh;
        this.reversing = reversing;
        this.repeated = repeated;
        this.orphan = orphan;
    }

    String typeKey() {
        if (type == null) return "hover_link_other";
        switch (type) {
            case ONE_WAY: return "hover_link_one_way";
            case TWO_WAY: return "hover_link_two_way";
            case REVERSE: return "hover_link_reverse";
            default: return "hover_link_reverse_one_way";
        }
    }

    static LinkFacts of(MapNode a, MapNode b) {
        // the half that leads the way: the one-way of a pair, the stored direction of a reverse link
        MapNode from = a, to = b;
        LinkType type = null;
        if (RoadMap.isDual(a, b)) type = LinkType.TWO_WAY;
        else if (RoadMap.isCrossedRegular(a, b)) type = LinkType.REVERSE_PLUS_ONE_WAY;
        else if (RoadMap.isCrossedRegular(b, a)) { type = LinkType.REVERSE_PLUS_ONE_WAY; from = b; to = a; }
        else if (RoadMap.isRegular(a, b)) type = LinkType.ONE_WAY;
        else if (RoadMap.isRegular(b, a)) { type = LinkType.ONE_WAY; from = b; to = a; }
        else if (RoadMap.isReverse(a, b)) type = LinkType.REVERSE;
        else if (RoadMap.isReverse(b, a)) { type = LinkType.REVERSE; from = b; to = a; }
        else if (!a.outgoing.contains(b) && b.outgoing.contains(a)) { from = b; to = a; }

        boolean secondary = type == LinkType.TWO_WAY ? MapNode.isSubprio(from.flag) || MapNode.isSubprio(to.flag) : MapNode.isSubprio(to.flag);
        double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);

        double slowest = Double.POSITIVE_INFINITY;
        if (type == LinkType.ONE_WAY || type == LinkType.REVERSE_PLUS_ONE_WAY || type == LinkType.TWO_WAY) slowest = slowestEnd(from, to);
        if (type == LinkType.TWO_WAY) slowest = Math.min(slowest, slowestEnd(to, from));
        boolean reversing = type == LinkType.REVERSE || type == LinkType.REVERSE_PLUS_ONE_WAY;

        boolean repeated = Collections.frequency(from.outgoing, to) > 1 || Collections.frequency(to.outgoing, from) > 1
                || Collections.frequency(to.incoming, from) > 1 || Collections.frequency(from.incoming, to) > 1;
        boolean orphan = (to.incoming.contains(from) && !from.outgoing.contains(to)) || (from.incoming.contains(to) && !to.outgoing.contains(from));
        return new LinkFacts(type, from, to, secondary, length, slowest, reversing, repeated, orphan);
    }

    /**
     * The corner speed at the slower end of s -> t driven forwards, as the speed checks measure
     * turns: at t, the gentlest way on; at s, the gentlest way in; reverse links left out.
     */
    static double slowestEnd(MapNode s, MapNode t) {
        double ax = t.x - s.x, az = t.z - s.z;
        if (ax == 0 && az == 0) return Double.POSITIVE_INFINITY;
        double on = Double.POSITIVE_INFINITY;
        for (MapNode c : t.outgoing) {
            if (c == s || c == t || !c.incoming.contains(t)) continue;
            on = Math.min(on, angle(ax, az, c.x - t.x, c.z - t.z));
        }
        double in = Double.POSITIVE_INFINITY;
        for (MapNode p : s.incoming) {
            if (p == t || p == s || !p.outgoing.contains(s)) continue;
            in = Math.min(in, angle(s.x - p.x, s.z - p.z, ax, az));
        }
        double speed = Double.POSITIVE_INFINITY;
        if (on < Double.POSITIVE_INFINITY) speed = Math.min(speed, NetworkChecks.cornerSpeedKmh(on));
        if (in < Double.POSITIVE_INFINITY) speed = Math.min(speed, NetworkChecks.cornerSpeedKmh(in));
        return speed;
    }

    // the turn between two directions in degrees, like AutoDrive's angleBetween() on X and Z
    private static double angle(double ax, double az, double cx, double cz) {
        if (cx == 0 && cz == 0) return Double.POSITIVE_INFINITY;
        return Math.toDegrees(Math.abs(Math.atan2(ax * cz - az * cx, ax * cx + az * cz)));
    }
}
