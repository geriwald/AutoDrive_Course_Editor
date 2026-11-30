package AutoDriveEditor.GameControls;

import java.util.ArrayList;
import java.util.List;

/** Which nodes a game-controls drag moves: the grabbed node, or the whole selection it belongs to. */
public final class MoveGroup {

    private MoveGroup() {}

    /**
     * @param grabbed the node under the pressed button
     * @param selection the editor's current selection
     * @return the nodes to move, the grabbed node first
     */
    public static <N> List<N> nodesToMove(N grabbed, List<N> selection) {
        List<N> nodes = new ArrayList<>();
        nodes.add(grabbed);
        if (!selection.contains(grabbed)) return nodes;
        for (N n : selection) if (n != grabbed) nodes.add(n);
        return nodes;
    }
}
