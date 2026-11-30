package AutoDriveEditor.Managers;

import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * Merges the selected nodes into one: the only destination among them if there is one, else the
 * first selected; it keeps its position and every link to or from the others (see
 * {@link OverlapMerge}). Two destinations or more are refused, so no destination is lost.
 */
public final class SelectionMerge {

    /** The planned merge, or why it is refused (a locale key). */
    public static final class Plan {
        public final OverlapMerge merge;
        public final MapNode keeper;
        public final String refusalKey;

        private Plan(OverlapMerge merge, MapNode keeper, String refusalKey) {
            this.merge = merge;
            this.keeper = keeper;
            this.refusalKey = refusalKey;
        }
    }

    private SelectionMerge() {}

    public static boolean canMerge(List<MapNode> selection) {
        return selection.size() >= 2;
    }

    public static Plan plan(LinkedList<MapNode> network, List<MapNode> selection) {
        if (!canMerge(selection)) return new Plan(null, null, "toolbar_nodes_merge_too_few");
        List<MapNode> destinations = new ArrayList<>();
        for (MapNode n : selection) if (n.hasMapMarker()) destinations.add(n);
        if (destinations.size() > 1) return new Plan(null, null, "toolbar_nodes_merge_two_destinations");
        MapNode keeper = destinations.isEmpty() ? selection.get(0) : destinations.get(0);
        return new Plan(OverlapMerge.into(network, selection, keeper), keeper, null);
    }
}
