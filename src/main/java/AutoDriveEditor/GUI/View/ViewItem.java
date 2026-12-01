package AutoDriveEditor.GUI.View;

/** The show/hide items of the View menu, in menu order. */
public enum ViewItem {
    TOOL_PANEL("menu_view_tool_panel"),
    HELP_PANEL("menu_view_help_panel"),
    LEGEND_PANEL("menu_view_legend_panel"),
    CHECKS_PANEL("menu_view_checks_panel"),
    CHECK_BADGES("menu_view_check_badges"),
    SPEED_VIEW("menu_view_speed_view"),
    ACTION_BAR("menu_view_action_bar"),
    TOOL_BAR("menu_view_tool_bar"),
    TEXT_PANEL("menu_view_text_panel"),
    UNDO_REDO("menu_view_undo_redo"),
    COPY_PASTE("menu_view_copy_paste");

    public final String localeKey;

    ViewItem(String localeKey) { this.localeKey = localeKey; }
}
