package AutoDriveEditor.GUI.Speed;

import AutoDriveEditor.GUI.Checks.CurveTurns;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * The speed view on previews (pending paths, resample): the turn at each node of a path that is not
 * built yet, its end nodes included, as {@code NodeSpeeds} will measure it once the path is built
 * ({@link CurveTurns#sharpestTurns}, the same rule).
 */
public final class PreviewSpeeds {

    private PreviewSpeeds() {}

    /** The existing links at an end of the preview: where AutoDrive arrives from, where it can go on to. */
    public static final class Junction {
        final List<Point2D> arrivals = new ArrayList<>(), waysOn = new ArrayList<>();
    }

    /** The links of an existing node AutoDrive drives forwards (reverse links left out), without the nodes the preview replaces. */
    public static Junction of(MapNode node, Set<MapNode> ignore) {
        Junction j = new Junction();
        if (node == null) return j;
        for (MapNode a : node.incoming) if (!ignore.contains(a) && a.outgoing.contains(node)) j.arrivals.add(a.getWorldPosition2D());
        for (MapNode c : node.outgoing) if (!ignore.contains(c) && c.incoming.contains(node)) j.waysOn.add(c.getWorldPosition2D());
        return j;
    }

    /**
     * The links at an end once a merge is applied: those of the kept node and of the nodes merged
     * into it, and a two-way link to each point of the new path that continues beyond the end.
     */
    public static Junction merged(List<Junction> parts, List<? extends Point2D> twoWay) {
        Junction j = new Junction();
        for (Junction part : parts) {
            j.arrivals.addAll(part.arrivals);
            j.waysOn.addAll(part.waysOn);
        }
        for (Point2D q : twoWay) {
            j.arrivals.add(q);
            j.waysOn.add(q);
        }
        return j;
    }

    /** An end placed on the link between a and b: the node that splits it keeps the link's directions. */
    public static Junction split(MapNode a, MapNode b) {
        Junction j = new Junction();
        if (a.outgoing.contains(b) && b.incoming.contains(a)) {
            j.arrivals.add(a.getWorldPosition2D());
            j.waysOn.add(b.getWorldPosition2D());
        }
        if (b.outgoing.contains(a) && a.incoming.contains(b)) {
            j.arrivals.add(b.getWorldPosition2D());
            j.waysOn.add(a.getWorldPosition2D());
        }
        return j;
    }

    /**
     * @param chain the path in plan (x, z), from its forward end, its end nodes included
     * @param start the existing node at the first end, null for a new node
     * @param end   the existing node at the last end, null for a new node
     * @param ignore existing nodes the preview replaces (resample)
     * @return the turn at each node of the chain, in degrees
     */
    public static double[] turns(List<? extends Point2D> chain, MapNode start, MapNode end, LinkType type, Set<MapNode> ignore) {
        return turns(chain, of(start, ignore), of(end, ignore), type);
    }

    /** @param start the links at the first end, null for none; end likewise */
    public static double[] turns(List<? extends Point2D> chain, Junction start, Junction end, LinkType type) {
        // reverse links are driven backwards, not cornered: no corner speed, as in the speed view
        if (type == LinkType.REVERSE || chain.size() < 2) return new double[chain.size()];
        if (start == null) start = new Junction();
        if (end == null) end = new Junction();
        return CurveTurns.sharpestTurns(chain, start.arrivals, start.waysOn, end.arrivals, end.waysOn, type == LinkType.TWO_WAY);
    }

    /** The no-ignore set, for previews that replace nothing. */
    public static Set<MapNode> none() { return Collections.emptySet(); }
}
