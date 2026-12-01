package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;

import java.util.*;

import static AutoDriveEditor.GUI.MapPanel.isStale;
import static AutoDriveEditor.GUI.MapPanel.setStale;

/**
 * One undo step for an edit that creates nodes and changes links: the Link tool's Apply, a link
 * retyped by the Link tool. It keeps the link lists of every node it touched, before and after,
 * and the nodes it created, which always sit at the end of the network list.
 */
public final class LinkEdit implements ChangeManager.Changeable {

    private final List<MapNode> created;
    private final int[] createdIds;
    private final Map<MapNode, List<MapNode>[]> before;
    private final Map<MapNode, List<MapNode>[]> after;
    private final boolean wasStale;
    // a destination the edit created
    private static final class Marker {
        final MapNode node;
        final String name, group;

        Marker(MapNode node, String name, String group) {
            this.node = node;
            this.name = name;
            this.group = group;
        }
    }

    private final List<Marker> markers;

    private LinkEdit(Builder b) {
        this.markers = new ArrayList<>(b.markers);
        this.created = new ArrayList<>(b.created);
        this.createdIds = new int[created.size()];
        for (int i = 0; i < created.size(); i++) createdIds[i] = created.get(i).id;
        this.before = b.before;
        this.after = new LinkedHashMap<>();
        for (MapNode node : b.before.keySet()) after.put(node, lists(node));
        for (MapNode node : created) after.put(node, lists(node));
        this.wasStale = b.wasStale;
    }

    @SuppressWarnings("unchecked")
    private static List<MapNode>[] lists(MapNode node) {
        return new List[]{new ArrayList<>(node.incoming), new ArrayList<>(node.outgoing)};
    }

    private static void restore(Map<MapNode, List<MapNode>[]> state) {
        for (Map.Entry<MapNode, List<MapNode>[]> e : state.entrySet()) {
            e.getKey().incoming.clear();
            e.getKey().incoming.addAll(e.getValue()[0]);
            e.getKey().outgoing.clear();
            e.getKey().outgoing.addAll(e.getValue()[1]);
        }
    }

    /** True when the edit changed nothing. */
    public boolean isEmpty() {
        if (!created.isEmpty() || !markers.isEmpty()) return false;
        for (Map.Entry<MapNode, List<MapNode>[]> e : before.entrySet()) {
            List<MapNode>[] now = after.get(e.getKey());
            if (!now[0].equals(e.getValue()[0]) || !now[1].equals(e.getValue()[1])) return false;
        }
        return true;
    }

    public List<MapNode> getCreatedNodes() { return Collections.unmodifiableList(created); }

    @Override
    public void undo() {
        for (Marker m : markers) m.node.removeMapMarker();
        for (int i = created.size() - 1; i >= 0; i--) RoadMap.removeMapNode(created.get(i));
        restore(before);
        setStale(wasStale);
    }

    @Override
    public void redo() {
        for (int i = 0; i < created.size(); i++) {
            MapNode node = created.get(i);
            node.id = createdIds[i];
            RoadMap.networkNodesList.add(node);
        }
        restore(after);
        for (Marker m : markers) m.node.createMapMarker(m.name, m.group);
        setStale(true);
    }

    @Override
    public Collection<MapNode> getChangedNodes() {
        Set<MapNode> nodes = new LinkedHashSet<>(before.keySet());
        nodes.addAll(created);
        for (Marker m : markers) nodes.add(m.node);
        return nodes;
    }

    /** Records an edit: touch() every existing node before changing its links, newNode() for every node it creates. */
    public static final class Builder {
        private final List<MapNode> created = new ArrayList<>();
        private final List<Marker> markers = new ArrayList<>();
        private final Map<MapNode, List<MapNode>[]> before = new LinkedHashMap<>();
        private final boolean wasStale = isStaleSafe();

        private static boolean isStaleSafe() {
            try {
                return isStale();
            } catch (RuntimeException e) {
                return false;
            }
        }

        /** Keeps the node's links as they are now, the first time only. */
        public Builder touch(MapNode node) {
            if (!created.contains(node) && !before.containsKey(node)) before.put(node, lists(node));
            return this;
        }

        /** Adds a node at the end of the network; the caller checks it for overlaps once the edit is done. */
        public MapNode newNode(double x, double y, double z, int flag) {
            MapNode node = MapNode.createMapNode(RoadMap.networkNodesList.size() + 1, x, y, z, flag, false);
            RoadMap.networkNodesList.add(node);
            created.add(node);
            return node;
        }

        /** Gives the node a destination now; the edit's undo removes it. */
        public Builder marker(MapNode node, String name, String group) {
            node.createMapMarker(name, group);
            markers.add(new Marker(node, name, group));
            return this;
        }

        public LinkEdit finish() { return new LinkEdit(this); }
    }
}
