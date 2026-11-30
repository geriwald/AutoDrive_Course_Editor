package AutoDriveEditor.GUI.Buttons.Toolbar.Nodes;

/** What the Add node key (N) does: turn the tool on, or switch its Normal / Secondary mode when it is on. */
public final class AddNodeKeyRule {

    public enum Outcome { TOOL_ON, SWITCH_MODE }

    private AddNodeKeyRule() {}

    public static Outcome decide(boolean toolActive) {
        return toolActive ? Outcome.SWITCH_MODE : Outcome.TOOL_ON;
    }
}
