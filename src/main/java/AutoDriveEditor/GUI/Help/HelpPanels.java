package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.GUI.View.DockablePanel;
import AutoDriveEditor.GUI.View.ViewItem;

import static AutoDriveEditor.XMLConfig.EditorXML.helpPanelState;
import static AutoDriveEditor.XMLConfig.EditorXML.legendPanelState;

/** Creates the Help and Legend panels and puts them back where they were when the editor closed. */
public final class HelpPanels {

    private static DockablePanel help, legend;

    private HelpPanels() {}

    /** Call once the editor window is showing. */
    public static void install() {
        GuidePanel guide = new GuidePanel();
        help = new DockablePanel(ViewItem.HELP_PANEL, "panel_help_title", helpPanelState, true, guide, guide.createShortcutsToggle());
        legend = new DockablePanel(ViewItem.LEGEND_PANEL, "panel_legend_title", legendPanelState, false, new LegendPanel());
        DockablePanel.restoreAll();
    }
}
