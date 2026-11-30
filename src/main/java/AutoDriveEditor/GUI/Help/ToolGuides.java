package AutoDriveEditor.GUI.Help;

import java.util.*;

/**
 * What each toolbar tool does and the steps to use it, one entry per button ID. The text panel
 * shows them when the tool is selected. Tools without an entry fall back to their tooltip and
 * infotext. In the steps, {select} stands for the current area-selection gesture.
 */
public final class ToolGuides {

    public static final class Guide {
        public final String buttonId;
        public final String whatKey;
        public final String stepsKey;

        Guide(String buttonId) {
            this.buttonId = buttonId;
            this.whatKey = "help_tool_" + buttonId + "_what";
            this.stepsKey = "help_tool_" + buttonId + "_steps";
        }
    }

    private static final Map<String, Guide> GUIDES = new LinkedHashMap<>();
    static {
        for (String id : new String[]{"MoveNodeButton", "NormalConnectionButton", "DualConnectionButton",
                "ReverseConnectionButton", "AddPrimaryNodeButton", "AddSecondaryNodeButton", "SwapNodePriorityButton",
                "FlipDirectionButton", "RotateButton", "DeleteNodeButton", "BezierCurveButton", "AddMarkerButton",
                "EditMarkerButton", "DeleteMarkerButton", "HorizontalAlignButton", "VerticalAlignButton",
                "DepthAlignButton", "EditLocationButton"}) {
            GUIDES.put(id, new Guide(id));
        }
    }

    private ToolGuides() {}

    /** @return the guide of a tool, or null when the tool has none */
    public static Guide forButton(String buttonId) {
        return buttonId == null ? null : GUIDES.get(buttonId);
    }

    public static Collection<Guide> all() {
        return Collections.unmodifiableCollection(GUIDES.values());
    }

    /**
     * @return the in-game gestures that do the same job as the tool; empty when there are none,
     * and always empty on builds without the game controls mode
     */
    public static List<GestureRow> gameRows(String buttonId) {
        return Collections.emptyList();
    }

    /** Splits a locale text into its lines, filling in the area-selection gesture. */
    public static List<String> lines(String text, String selectPhrase) {
        List<String> lines = new ArrayList<>();
        if (text == null) return lines;
        for (String line : text.replace("{select}", selectPhrase).split("\n")) {
            if (!line.trim().isEmpty()) lines.add(line.trim());
        }
        return lines;
    }

    /** Turns a tooltip, plain or HTML, into plain text lines, for tools without a guide. */
    public static List<String> tooltipLines(String tooltip) {
        if (tooltip == null) return new ArrayList<>();
        String plain = tooltip.replaceAll("(?i)<br\\s*/?>|<hr\\s*/?>", "\n").replaceAll("<[^>]*>?", "");
        return lines(plain, "");
    }
}
