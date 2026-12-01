package AutoDriveEditor.Classes.Links;

import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.RoadNetwork.MapNode;

import java.util.*;

import static AutoDriveEditor.GUI.MapPanel.isStale;
import static AutoDriveEditor.GUI.MapPanel.setStale;

/**
 * One Deform release as one undo step (spec 2026-12-01-path-deform-tool, 3.8): the press and
 * release positions of every moved node, then, when the span was resampled, its
 * {@link NetworkEdit}. Undo reverses the resample (the same old node objects come back) and puts
 * the press positions back; redo replays both.
 */
public final class DeformEdit implements ChangeManager.Changeable {

    private final Map<MapNode, double[]> before, after;
    private final NetworkEdit resample;
    private final List<MapNode> ends;
    private final boolean wasStale;

    DeformEdit(Map<MapNode, double[]> before, Map<MapNode, double[]> after, NetworkEdit resample, List<MapNode> ends, boolean wasStale) {
        this.before = before;
        this.after = after;
        this.resample = resample;
        this.ends = new ArrayList<>(ends);
        this.wasStale = wasStale;
    }

    /** The resample of the release, or null when the moved nodes were kept. */
    public NetworkEdit getResample() { return resample; }

    public Collection<MapNode> getMovedNodes() { return Collections.unmodifiableSet(before.keySet()); }

    @Override
    public void undo() {
        if (resample != null) resample.undo();
        set(before);
        setStaleSafe(wasStale);
    }

    @Override
    public void redo() {
        set(after);
        if (resample != null) resample.redo();
        setStaleSafe(true);
    }

    private static void set(Map<MapNode, double[]> positions) {
        for (Map.Entry<MapNode, double[]> e : positions.entrySet()) {
            MapNode n = e.getKey();
            n.x = e.getValue()[0];
            n.y = e.getValue()[1];
            n.z = e.getValue()[2];
        }
    }

    /** The moved nodes, the first fixed node of each side, and what the resample changed. */
    @Override
    public Collection<MapNode> getChangedNodes() {
        Set<MapNode> nodes = new LinkedHashSet<>(before.keySet());
        nodes.addAll(ends);
        if (resample != null) nodes.addAll(resample.getChangedNodes());
        return nodes;
    }

    static boolean isStaleSafe() {
        try {
            return isStale();
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    static void setStaleSafe(boolean stale) {
        try {
            setStale(stale);
        } catch (RuntimeException | LinkageError ignored) {
            // no editor window (tests)
        }
    }
}
