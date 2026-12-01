package AutoDriveEditor.GUI.Checks;

import AutoDriveEditor.Classes.Links.LinkEdit;
import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Subdivide (Checks › Long links): inserts nodes along every link longer than the limit, at the
 * node spacing, as one undo step. Every piece keeps the link's type (ConnectionSplitter splits
 * both directions), heights go evenly from one end to the other.
 */
public final class LongLinkSubdivider {

    private LongLinkSubdivider() {}

    public static LinkEdit subdivide(List<MapNode> network, double limit, double spacing) {
        List<MapNode[]> pairs = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (MapNode a : network) {
            for (MapNode b : a.outgoing) {
                if (a == b || Math.hypot(b.x - a.x, b.z - a.z) <= limit) continue;
                if (seen.add(Math.min(a.id, b.id) + ":" + Math.max(a.id, b.id))) pairs.add(new MapNode[]{a, b});
            }
        }
        LinkEdit.Builder edit = new LinkEdit.Builder();
        for (MapNode[] pair : pairs) {
            MapNode[] oriented = LinkKinds.oriented(pair[0], pair[1]);
            MapNode from = oriented != null ? oriented[0] : pair[0], to = oriented != null ? oriented[1] : pair[1];
            LinkType type = oriented != null ? LinkKinds.kindOf(from, to) : null;
            // the new nodes take the type of the node the link enters, like the link's colour
            boolean secondary = type == LinkType.TWO_WAY ? MapNode.isSubprio(from.flag) || MapNode.isSubprio(to.flag) : MapNode.isSubprio(to.flag);
            int flag = secondary ? MapNode.NODE_FLAG_SUBPRIO : MapNode.NODE_FLAG_REGULAR;
            double length = Math.hypot(to.x - from.x, to.z - from.z);
            int segments = Math.max((int) Math.round(length / spacing), (int) Math.ceil(length / limit));
            edit.touch(from).touch(to);
            MapNode current = from;
            for (int i = 1; i < segments; i++) {
                double t = (double) i / segments;
                MapNode n = edit.newNode(from.x + t * (to.x - from.x), from.y + t * (to.y - from.y), from.z + t * (to.z - from.z), flag);
                edit.touch(current);
                ConnectionSplitter.split(current, to, n);
                current = n;
            }
        }
        return edit.finish();
    }
}
