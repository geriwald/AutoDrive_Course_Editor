package AutoDriveEditor.GameControls;

import java.util.ArrayList;
import java.util.List;

/** In-memory {@link GameGraph} that records each change as a line of text. */
class FakeGraph implements GameGraph<FakeGraph.Node> {

    static class Node {
        final String name;
        final List<Node> in = new ArrayList<>();
        final List<Node> out = new ArrayList<>();
        boolean subprio;
        double x, z;

        Node(String name) { this.name = name; }

        @Override
        public String toString() { return name; }
    }

    final List<Node> nodes = new ArrayList<>();
    final List<String> log = new ArrayList<>();
    private int created;

    Node node(String name) {
        Node n = new Node(name);
        nodes.add(n);
        return n;
    }

    /** a -> b, one way */
    void link(Node a, Node b) {
        a.out.add(b);
        b.in.add(a);
    }

    void dual(Node a, Node b) {
        link(a, b);
        link(b, a);
    }

    @Override public List<Node> outgoing(Node node) { return node.out; }
    @Override public List<Node> incoming(Node node) { return node.in; }
    @Override public boolean exists(Node node) { return nodes.contains(node); }
    @Override public boolean isSubprio(Node node) { return node.subprio; }

    @Override
    public void toggleConnection(Node start, Node end, boolean reverse, boolean dual) {
        log.add("toggle " + start + "->" + end + (reverse ? " reverse" : "") + (dual ? " dual" : ""));
        GameConnections.toggle(this, start, end, reverse, dual);
    }

    @Override
    public Node createNode(double worldX, double worldZ, boolean subprio, Node connectFrom, boolean reverse, boolean dual) {
        Node n = node("new" + (++created));
        n.subprio = subprio;
        n.x = worldX;
        n.z = worldZ;
        if (connectFrom != null) GameConnections.toggle(this, connectFrom, n, reverse, dual);
        log.add("create " + n + (subprio ? " subprio" : "")
                + (connectFrom != null ? " from " + connectFrom + (reverse ? " reverse" : "") + (dual ? " dual" : "") : ""));
        return n;
    }

    @Override
    public void deleteNodes(List<Node> toDelete) {
        log.add("delete " + toDelete);
        for (Node n : toDelete) {
            for (Node other : nodes) {
                other.in.remove(n);
                other.out.remove(n);
            }
        }
        nodes.removeAll(toDelete);
    }

    @Override
    public void toggleSubprio(Node node) {
        node.subprio = !node.subprio;
        log.add("subprio " + node + " " + node.subprio);
    }

    @Override
    public void setSubprio(List<Node> list, boolean subprio) {
        for (Node n : list) n.subprio = subprio;
        log.add("subprio " + list + " " + subprio);
    }

    @Override
    public void setSectionDirection(List<Node> section, int direction) {
        for (int i = 0; i < section.size() - 1; i++) {
            GameConnections.setDirection(this, section.get(i), section.get(i + 1), direction);
        }
        log.add("section " + section + " direction " + direction);
    }

    @Override public void addOrEditMarker(Node node) { log.add("marker " + node); }
    @Override public void deleteMarker(Node node) { log.add("delete marker " + node); }
    @Override public void startMove(Node node) { log.add("start move " + node); }

    @Override
    public void moveNode(Node node, double worldX, double worldZ, boolean keepHeight) {
        node.x = worldX;
        node.z = worldZ;
        log.add("move " + node + " to " + (int) worldX + "," + (int) worldZ + (keepHeight ? " keep height" : ""));
    }

    @Override public void finishMove(Node node) { log.add("finish move " + node); }
}
