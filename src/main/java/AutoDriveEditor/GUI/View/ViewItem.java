package AutoDriveEditor.GUI.View;

/** The show/hide items of the View menu, in menu order. */
public enum ViewItem {
    HELP_PANEL("menu_view_help_panel"),
    LEGEND_PANEL("menu_view_legend_panel"),
    TEXT_PANEL("menu_view_text_panel"),
    UNDO_REDO("menu_view_undo_redo"),
    COPY_PASTE("menu_view_copy_paste");

    public final String localeKey;

    ViewItem(String localeKey) { this.localeKey = localeKey; }
}
