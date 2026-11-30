package AutoDriveEditor.GUI.Buttons.Toolbar.Alignment;

import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.ToDoubleBiFunction;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.setStale;

/**
 * Puts nodes on the terrain: each takes the heightmap's height at its position. Unlike the
 * Checks panel fix, every given node moves, bridges included: the user picked them.
 */
public final class GroundHeight {

    private GroundHeight() {}

    public static final class Change {
        final MapNode node;
        final double oldY;
        final double newY;

        Change(MapNode node, double oldY, double newY) {
            this.node = node;
            this.oldY = oldY;
            this.newY = newY;
        }
    }

    /**
     * Sets each node's height from the lookup, which returns a negative or non-finite value
     * where there is no heightmap.
     * @return the nodes that moved, with their old and new heights
     */
    public static List<Change> apply(Collection<MapNode> nodes, ToDoubleBiFunction<Double, Double> lookup) {
        List<Change> changes = new ArrayList<>();
        for (MapNode node : nodes) {
            double ground = lookup.applyAsDouble(node.x, node.z);
            if (!Double.isFinite(ground) || ground < 0 || ground == node.y) continue;
            changes.add(new Change(node, node.y, ground));
            node.y = ground;
        }
        return changes;
    }

    /** One undo step for one use of the tool. */
    public static class Changer implements ChangeManager.Changeable {
        private final List<Change> changes;
        private final boolean wasStale;

        public Changer(List<Change> changes, boolean wasStale) {
            this.changes = changes;
            this.wasStale = wasStale;
        }

        @Override
        public Collection<MapNode> getChangedNodes() {
            List<MapNode> nodes = new ArrayList<>();
            for (Change c : changes) nodes.add(c.node);
            return nodes;
        }

        void applyOldHeights() { for (Change c : changes) c.node.y = c.oldY; }

        void applyNewHeights() { for (Change c : changes) c.node.y = c.newY; }

        @Override
        public void undo() {
            applyOldHeights();
            setStale(wasStale);
            getMapPanel().repaint();
        }

        @Override
        public void redo() {
            applyNewHeights();
            setStale(true);
            getMapPanel().repaint();
        }
    }
}
