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
                "FlipDirectionButton", "CycleConnectionTypeButton", "RotateButton", "DeleteNodeButton", "BezierCurveButton", "AddMarkerButton",
                "EditMarkerButton", "DeleteMarkerButton", "HorizontalAlignButton", "VerticalAlignButton",
                "DepthAlignButton", "EditLocationButton", "MultiSelectButton", "LineAlignButton", "DistributeEvenlyButton"}) {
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

    /** @return the in-game gestures that do the same job as the tool; empty when there are none */
    public static List<GestureRow> gameRows(String buttonId) {
        return GAME_ROWS.getOrDefault(buttonId, Collections.emptyList());
    }

    private static final Map<String, List<GestureRow>> GAME_ROWS = new HashMap<>();
    static {
        String ctrl = GameControlRows.L_CTRL, alt = GameControlRows.L_ALT, shift = GameControlRows.L_SHIFT, rShift = GameControlRows.R_SHIFT;
        GAME_ROWS.put("MoveNodeButton", Arrays.asList(
                new GestureRow(GestureRow.Mouse.RIGHT_DRAG, "help_game_right_drag_node"),
                new GestureRow(GestureRow.Mouse.RIGHT_DRAG, "help_game_shift_drag_node", shift)));
        GAME_ROWS.put("NormalConnectionButton", Collections.singletonList(
                new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_game_tool_connect_oneway")));
        GAME_ROWS.put("DualConnectionButton", Collections.singletonList(
                new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_game_tool_connect_keys", ctrl, alt)));
        GAME_ROWS.put("ReverseConnectionButton", Collections.singletonList(
                new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_game_tool_connect_keys", rShift)));
        GAME_ROWS.put("AddPrimaryNodeButton", Collections.singletonList(
                new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_game_tool_add_node", ctrl)));
        GAME_ROWS.put("AddSecondaryNodeButton", Collections.singletonList(
                new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_game_tool_add_subprio", ctrl, shift)));
        GAME_ROWS.put("MultiSelectButton", Arrays.asList(
                new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_game_tool_select", shift),
                new GestureRow(GestureRow.Mouse.LEFT_DRAG, "help_game_shift_drag_select", shift)));
        GAME_ROWS.put("FlipDirectionButton", Collections.singletonList(
                new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_game_tool_flip", ctrl)));
        // the game cycles a whole section between junctions, the closest gesture to the Cycle tool
        GAME_ROWS.put("CycleConnectionTypeButton", GAME_ROWS.get("FlipDirectionButton"));
        GAME_ROWS.put("DeleteNodeButton", Arrays.asList(
                new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_game_tool_delete", alt),
                new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_game_section_delete", shift, ctrl, alt)));
        GAME_ROWS.put("AddMarkerButton", Collections.singletonList(
                new GestureRow(GestureRow.Mouse.RIGHT_CLICK, "help_game_destination_edit", ctrl)));
        GAME_ROWS.put("EditMarkerButton", Collections.singletonList(
                new GestureRow(GestureRow.Mouse.RIGHT_CLICK, "help_game_destination_edit", ctrl)));
        GAME_ROWS.put("DeleteMarkerButton", Collections.singletonList(
                new GestureRow(GestureRow.Mouse.RIGHT_CLICK, "help_game_destination_delete", alt)));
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
