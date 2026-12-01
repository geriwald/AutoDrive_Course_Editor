package AutoDriveEditor.GameControls;

import java.util.ArrayList;
import java.util.List;

/** In-memory {@link GameGraph}: nodes that move, and a count of the moves. */
class FakeGraph implements GameGraph<FakeGraph.Node> {

    static class Node {
        double x, z;

        Node(double x, double z) {
            this.x = x;
            this.z = z;
        }
    }

    final List<Node> nodes = new ArrayList<>();
    int finishedMoves;
    boolean lastKeepHeight;

    Node add(double x, double z) {
        Node n = new Node(x, z);
        nodes.add(n);
        return n;
    }

    @Override public boolean exists(Node node) { return nodes.contains(node); }
    @Override public void startMove(Node node) {}

    @Override
    public void moveNode(Node node, double worldX, double worldZ, boolean keepHeight) {
        node.x = worldX;
        node.z = worldZ;
        lastKeepHeight = keepHeight;
    }

    @Override public void finishMove(Node node) { finishedMoves++; }
}
