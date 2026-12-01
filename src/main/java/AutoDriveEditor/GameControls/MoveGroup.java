package AutoDriveEditor.GameControls;

import java.util.ArrayList;
import java.util.List;

/** The right drag move of nodes: which nodes move, and the rules that constrain where they go. */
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

    /** Ctrl held: the move keeps only the axis along which the pointer went further from the start. */
    public static double[] lockAxis(double startX, double startZ, double x, double z) {
        return Math.abs(x - startX) >= Math.abs(z - startZ) ? new double[]{x, startZ} : new double[]{startX, z};
    }

    /** The nearest grid point. */
    public static double[] gridSnap(double x, double z, double gridX, double gridZ) {
        return new double[]{Math.round(x / gridX) * gridX, Math.round(z / gridZ) * gridZ};
    }

    /**
     * Shortens a move so that every node of the group stays within the map, from -half to +half on
     * each axis: the node nearest the edge stops there and the others keep their distance.
     *
     * @param starts the {x, z} of every node when the move started
     */
    public static double[] clampOffset(double[][] starts, double dx, double dz, double halfX, double halfZ) {
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (double[] p : starts) {
            minX = Math.min(minX, p[0]);
            maxX = Math.max(maxX, p[0]);
            minZ = Math.min(minZ, p[1]);
            maxZ = Math.max(maxZ, p[1]);
        }
        double cx = Math.max(-halfX - minX, Math.min(halfX - maxX, dx));
        double cz = Math.max(-halfZ - minZ, Math.min(halfZ - maxZ, dz));
        return new double[]{cx, cz};
    }
}
