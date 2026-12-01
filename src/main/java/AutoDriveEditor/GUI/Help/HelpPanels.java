package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.GUI.Checks.ChecksPanel;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.GUI.View.DockablePanel;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;

import static AutoDriveEditor.XMLConfig.EditorXML.checksPanelState;
import static AutoDriveEditor.XMLConfig.EditorXML.helpPanelState;
import static AutoDriveEditor.XMLConfig.EditorXML.legendPanelState;
import static AutoDriveEditor.XMLConfig.EditorXML.toolPanelState;

import java.util.Arrays;
import java.util.List;

/** Creates the Tool, Help, Legend and Checks panels and puts them back where they were when the editor closed. */
public final class HelpPanels {

    /** Creation order, which is the docking order from the top of the right column. */
    public static final List<ViewItem> DOCK_ORDER = Arrays.asList(ViewItem.TOOL_PANEL, ViewItem.HELP_PANEL, ViewItem.LEGEND_PANEL, ViewItem.CHECKS_PANEL);

    private static DockablePanel tool, help, legend, checks;
    private static GuidePanel guide;

    private HelpPanels() {}

    /** Call once the editor window is showing. */
    /** @return true when the docked panel takes the height the others leave; the Tool and Legend panels keep their own */
    public static boolean fillsDock(ViewItem item) {
        return item == ViewItem.HELP_PANEL || item == ViewItem.CHECKS_PANEL;
    }

    /** Opens the Help panel if it is hidden and highlights the Controls row of this gesture. */
    public static void showControl(String meaningKey) {
        if (guide == null) return;
        if (!ViewState.isShown(ViewItem.HELP_PANEL)) ViewState.setShown(ViewItem.HELP_PANEL, true);
        guide.showControl(meaningKey);
    }

    public static void install() {
        tool = new DockablePanel(ViewItem.TOOL_PANEL, "panel_tool_title", toolPanelState, fillsDock(ViewItem.TOOL_PANEL), new ToolPanel());
        guide = new GuidePanel();
        help = new DockablePanel(ViewItem.HELP_PANEL, "panel_help_title", helpPanelState, fillsDock(ViewItem.HELP_PANEL), guide, guide.createShortcutsToggle());
        legend = new DockablePanel(ViewItem.LEGEND_PANEL, "panel_legend_title", legendPanelState, fillsDock(ViewItem.LEGEND_PANEL), new LegendPanel());
        ChecksPanel checksPanel = new ChecksPanel();
        checks = new DockablePanel(ViewItem.CHECKS_PANEL, "panel_checks_title", checksPanelState, fillsDock(ViewItem.CHECKS_PANEL), checksPanel);
        checksPanel.start();
        ViewState.setApplier(ViewItem.CHECK_BADGES, shown -> getMapPanel().repaint());
        ViewState.setApplier(ViewItem.SPEED_VIEW, shown -> getMapPanel().repaint());
        DockablePanel.restoreAll();
    }
}
