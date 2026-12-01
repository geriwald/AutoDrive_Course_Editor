package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.MapNode;

/**
 * One end of a link being drawn: an existing node, or a node to create on Apply at (x, z),
 * possibly inserted on an existing link. Two pending links that share a new end share this
 * object, so the node is created once.
 */
public final class LinkEnd {

    private final MapNode node;
    private double x, z;
    private final ConnectionSplitter.Hit onLink;
    // the node made for a new end, once Apply has created it
    MapNode created;
    // the flag a new end's node takes instead of the set's node type, or null
    private Integer flag;

    private LinkEnd(MapNode node, double x, double z, ConnectionSplitter.Hit onLink) {
        this.node = node;
        this.x = x;
        this.z = z;
        this.onLink = onLink;
    }

    public static LinkEnd at(MapNode node) { return new LinkEnd(node, node.x, node.z, null); }

    public static LinkEnd newAt(double x, double z) { return new LinkEnd(null, x, z, null); }

    /** A new node inserted on an existing link, where the hit is. */
    public static LinkEnd onLink(ConnectionSplitter.Hit hit) { return new LinkEnd(null, hit.x, hit.z, hit); }

    public boolean isNew() { return node == null; }

    /** A new end whose node takes this flag on Apply instead of the set's node type (a manoeuvre's road joints). */
    public LinkEnd withFlag(int nodeFlag) {
        flag = nodeFlag;
        return this;
    }

    /** The flag of the node Apply creates for this end. */
    public int flagOr(int setFlag) { return flag != null ? flag : setFlag; }

    /** The existing node, or null for a new end. */
    public MapNode getNode() { return node; }

    public ConnectionSplitter.Hit getLink() { return onLink; }

    public double getX() { return node != null ? node.x : x; }

    public double getZ() { return node != null ? node.z : z; }

    /** True when this end stands for that existing node. */
    public boolean is(MapNode other) { return node != null && node == other; }

    /** True when both stand for the same node: the same existing node, or the same new end. */
    public boolean sameAs(LinkEnd other) { return this == other || (node != null && node == other.node); }
}
