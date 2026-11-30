package AutoDriveEditor.GUI.Checks;

/** What a check says about one node: a locale key and its format arguments. */
public final class NodeNote {

    public final String key;
    public final Object[] args;

    public NodeNote(String key, Object... args) {
        this.key = key;
        this.args = args;
    }
}
