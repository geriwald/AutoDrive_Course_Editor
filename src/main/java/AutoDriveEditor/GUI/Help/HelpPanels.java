package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.GUI.Checks.ChecksPanel;
import AutoDriveEditor.GUI.View.DockablePanel;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;

import static AutoDriveEditor.XMLConfig.EditorXML.checksPanelState;
import static AutoDriveEditor.XMLConfig.EditorXML.helpPanelState;
import static AutoDriveEditor.XMLConfig.EditorXML.legendPanelState;

/** Creates the Help, Legend and Checks panels and puts them back where they were when the editor closed. */
public final class HelpPanels {

    private static DockablePanel help, legend, checks;

    private HelpPanels() {}

    /** Call once the editor window is showing. */
    public static void install() {
        GuidePanel guide = new GuidePanel();
        help = new DockablePanel(ViewItem.HELP_PANEL, "panel_help_title", helpPanelState, true, guide, guide.createShortcutsToggle());
        legend = new DockablePanel(ViewItem.LEGEND_PANEL, "panel_legend_title", legendPanelState, false, new LegendPanel());
        ChecksPanel checksPanel = new ChecksPanel();
        checks = new DockablePanel(ViewItem.CHECKS_PANEL, "panel_checks_title", checksPanelState, true, checksPanel);
        checksPanel.start();
        ViewState.setApplier(ViewItem.CHECK_BADGES, shown -> getMapPanel().repaint());
        DockablePanel.restoreAll();
    }
}
