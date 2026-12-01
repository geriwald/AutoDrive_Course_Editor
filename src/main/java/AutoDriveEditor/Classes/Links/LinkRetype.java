package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;

/**
 * Gives an existing link a type (spec 4.3). A link with a direction keeps it; a two-way link,
 * or two reverse links facing each other, point to the end nearer the click.
 */
public final class LinkRetype {

    private LinkRetype() {}

    /** @return true when the link changed */
    public static boolean apply(MapNode a, MapNode b, LinkType type, double clickX, double clickZ) {
        MapNode[] oriented = LinkKinds.oriented(a, b);
        LinkType now = oriented == null ? null : LinkKinds.kindOf(oriented[0], oriented[1]);
        if (now == type) return false;
        MapNode from, to;
        if (oriented != null && now != LinkType.TWO_WAY) {
            from = oriented[0];
            to = oriented[1];
        } else {
            boolean nearerB = Math.hypot(b.x - clickX, b.z - clickZ) <= Math.hypot(a.x - clickX, a.z - clickZ);
            from = nearerB ? a : b;
            to = nearerB ? b : a;
        }
        LinkKinds.set(from, to, type);
        return true;
    }
}
