package AutoDriveEditor.RoadNetwork;

import java.util.List;

/**
 * The single writer of link types. AutoDrive stores a link from A to B as B in out[A]; B's
 * incoming list holds A for a link driven forward and not for a reverse one. Each type is
 * exactly four list memberships between the two nodes:
 * <pre>
 *                        from.out  to.in  to.out  from.in
 *   ONE_WAY                 x        x
 *   TWO_WAY                 x        x      x        x
 *   REVERSE                 x
 *   REVERSE_PLUS_ONE_WAY    x        x      x            (forward from -> to, reverse to -> from)
 * </pre>
 * Entries already present keep their place in the lists.
 */
public final class LinkKinds {

    private LinkKinds() {}

    /**
     * The type of the link read from its forward end: null when there is no link, when the
     * forward end is the other node, or for a combination no tool writes (two facing reverses).
     */
    public static LinkType kindOf(MapNode from, MapNode to) {
        if (RoadMap.isDual(from, to)) return LinkType.TWO_WAY;
        if (RoadMap.isRegular(from, to)) return LinkType.ONE_WAY;
        if (RoadMap.isReverse(from, to)) return LinkType.REVERSE;
        if (RoadMap.isCrossedRegular(from, to)) return LinkType.REVERSE_PLUS_ONE_WAY;
        return null;
    }

    /** The two nodes in their forward order, whichever order they are given in; null when they have no kind. */
    public static MapNode[] oriented(MapNode a, MapNode b) {
        if (kindOf(a, b) != null) return new MapNode[]{a, b};
        if (kindOf(b, a) != null) return new MapNode[]{b, a};
        return null;
    }

    /** Makes the link between the two nodes the given type, from -> to being its forward direction. */
    public static void set(MapNode from, MapNode to, LinkType type) {
        set(from.outgoing, to, true);
        set(to.incoming, from, type != LinkType.REVERSE);
        set(to.outgoing, from, type == LinkType.TWO_WAY || type == LinkType.REVERSE_PLUS_ONE_WAY);
        set(from.incoming, to, type == LinkType.TWO_WAY);
    }

    private static void set(List<MapNode> list, MapNode node, boolean present) {
        if (present && !list.contains(node)) list.add(node);
        if (!present) list.remove(node);
    }
}
