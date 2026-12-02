package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SelectionTools;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SmartTools;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.LaneMergePlan;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Select tool's page: the selection shape cards (key UseRectangularSelection), the number of
 * selected nodes, the Speed row, the Tools row (Align, Spread, Fix height, and Align H, V, Z with
 * the legacy alignment tools; {@link SelectionTools}) and the Smart tools row (Resample and Merge to
 * two-way): one action card per tool, greyed out with the reason in its tooltip when the selection
 * does not suit it. Every card acts on the selection at once, as one undo step.
 */
public class SelectOptionsPage extends JPanel {

    private final JLabel count = new JLabel();
    private final SpeedRow speedRow = new SpeedRow();
    private final JPanel pathSection = new JPanel(new MigLayout("wrap 1, insets 0, gap 0 6, hidemode 3", "[grow, fill]"));
    private final ActionCard resample, merge;
    private final java.util.Map<SelectionTools.Tool, ActionCard> toolCards = new java.util.EnumMap<>(SelectionTools.Tool.class);
    private final OptionRow toolsRow;
    private final OptionRow pathRow;
    // the selection changes once per node during an area drag: the Resample button waits for the end
    private final Timer refresh = new Timer(200, e -> refreshNow());

    public SelectOptionsPage(Runnable shapeChanged) {
        super(new MigLayout("wrap 1, insets 0, gap 0 6, hidemode 3", "[grow, fill]"));
        setOpaque(false);
        add(new OptionRow("toolpanel_selection_shape", () -> MultiSelectManager.useRectangularSelection ? 0 : 1,
                new OptionCard(getLocaleString("toolbar_nodes_select_rectangular"), CardGlyphs.RECTANGLE,
                        () -> setRectangle(true, shapeChanged)).describe("help_option_selection_rectangular_what"),
                new OptionCard(getLocaleString("toolbar_nodes_select_freeform"), CardGlyphs.FREEFORM,
                        () -> setRectangle(false, shapeChanged)).describe("help_option_selection_freeform_what")));
        count.setForeground(UIManager.getColor("Label.disabledForeground"));
        count.setFont(ToolPanel.textFont());
        add(count, "gapleft " + (OptionRow.labelWidth() + 6));
        putClientProperty("selectionCount", count);
        // from two selected nodes: the slowest corner among them, from the checks' background pass
        add(speedRow);

        refresh.setRepeats(false);
        pathSection.setOpaque(false);
        // the actions on the selection, once toolbar tools: one card each, with the toolbar icon
        JPanel toolsCell = new JPanel(new MigLayout("wrap 3, insets 0, gap 4 4, hidemode 3",
                "[grow, fill, sizegroup tool][grow, fill, sizegroup tool][grow, fill, sizegroup tool]"));
        toolsCell.setOpaque(false);
        for (SelectionTools.Tool tool : SelectionTools.Tool.values()) {
            ActionCard card = new ActionCard(getLocaleString(tool.labelKey()), CardGlyphs.icon(tool.iconName), () -> SelectionTools.run(tool));
            toolCards.put(tool, card);
            toolsCell.add(card);
        }
        toolsRow = new OptionRow("toolpanel_tools_label", () -> -1, toolsCell);
        pathSection.add(toolsRow);
        // one action card per smart tool, as the option cards; the count and any refusal go in its tooltip
        resample = new ActionCard(getLocaleString("toolpanel_card_resample"), CardGlyphs.RESAMPLE, SmartTools::resample);
        merge = new ActionCard(getLocaleString("toolpanel_card_merge_lanes"), CardGlyphs.MERGE_LANES, SmartTools::mergeLanes);
        JPanel resampleCell = new JPanel(new GridLayout(1, 2, 4, 0));
        resampleCell.setOpaque(false);
        resampleCell.add(resample);
        resampleCell.add(merge);
        int lines = Math.max(resample.textLines(), merge.textLines());
        resample.setRowLines(lines);
        merge.setRowLines(lines);
        pathRow = new OptionRow("toolpanel_smart_tools_label", () -> -1, resampleCell);
        pathSection.add(pathRow);
        add(pathSection, "gaptop 2");
        putClientProperty("resampleButton", resample);
        putClientProperty("mergeButton", merge);
        putClientProperty("refresh", (Runnable) this::refreshNow);

        Runnable onSelection = () -> {
            showCount();
            refresh.restart();
        };
        MultiSelectManager.onSelectionChanged(onSelection);
        Runnable tools = this::refreshNow;
        SelectionTools.addListener(tools);
        addHierarchyListener(e -> {
            SelectionTools.removeListener(tools);
            if (getParent() != null) SelectionTools.addListener(tools);
        });
        showCount();
        refreshNow();
    }

    private static void setRectangle(boolean on, Runnable shapeChanged) {
        MultiSelectManager.setUseRectangularSelection(on);
        EditorXML.bUseRectangularSelection = on;
        MapRefresh.request();
        shapeChanged.run();
    }

    private void showCount() {
        int n = MultiSelectManager.multiSelectList.size();
        count.setText(getLocaleString(n == 1 ? "toolpanel_selected_one" : "toolpanel_selected_many").replace("{n}", String.valueOf(n)));
    }

    // the Smart tools cards, from the selection as it is now
    private void refreshNow() {
        refresh.stop();
        int paths = 0;
        LaneMergePlan lanes = null;
        if (RoadMap.networkNodesList != null && MultiSelectManager.multiSelectList.size() > 0) {
            paths = SmartTools.planFor(new ArrayList<>(MultiSelectManager.multiSelectList)).paths;
            lanes = SmartTools.mergePlanFor(new ArrayList<>(MultiSelectManager.multiSelectList));
        }
        boolean canMerge = lanes != null && !lanes.isRefused();
        merge.setEnabled(canMerge);
        // disabled, the tooltip gives the refusal with its measured values
        ToolToolTip.install(merge, getLocaleString("toolpanel_name_MergeLanes"),
                canMerge || lanes == null ? getLocaleString("help_action_MergeLanes_what") : SmartTools.refusalText(lanes),
                shortcutOf(ShortcutManager.ShortcutID.MERGE_LANES_SHORTCUT), null);
        resample.setEnabled(paths > 0);
        // the tooltip names the count ("Resample (2 paths)"); disabled, it says what the selection lacks
        ToolToolTip.install(resample, SmartTools.buttonText(Math.max(1, paths)),
                getLocaleString(paths > 0 ? "help_action_Resample_what" : "toolpanel_resample_none_tip"),
                shortcutOf(ShortcutManager.ShortcutID.RESAMPLE_PATH_SHORTCUT), null);
        showTools();
        pathSection.setVisible(!MultiSelectManager.multiSelectList.isEmpty());
        showSpeed();
        revalidate();
        repaint();
    }

    // each Tools card: its label, shown with the legacy setting, enabled by the selection, lit while it waits
    private void showTools() {
        for (java.util.Map.Entry<SelectionTools.Tool, ActionCard> e : toolCards.entrySet()) {
            SelectionTools.Tool tool = e.getKey();
            ActionCard card = e.getValue();
            card.setText(getLocaleString(tool.labelKey()));
            card.setVisible(!tool.isLegacy() || EditorXML.bLegacyAlignmentTools);
            String refusal = SelectionTools.refusal(tool);
            card.setEnabled(refusal == null);
            card.setSelected(SelectionTools.armed() == tool);
            ToolToolTip.install(card, getLocaleString("toolpanel_name_" + tool.id),
                    getLocaleString(refusal == null ? "help_action_" + tool.id + "_what" : refusal),
                    tool.shortcut == null ? "" : shortcutOf(tool.shortcut), null);
        }
    }

    private void showSpeed() {
        java.util.List<AutoDriveEditor.RoadNetwork.MapNode> selected = MultiSelectManager.multiSelectList;
        speedRow.setVisible(selected.size() >= 2);
        if (selected.size() >= 2) speedRow.setSpeed(SpeedRow.slowestOf(selected, AutoDriveEditor.GUI.Checks.ChecksRunner::speedOf));
    }

    private static String shortcutOf(ShortcutManager.ShortcutID id) {
        AutoDriveEditor.Classes.KeyBinds.Shortcut s = ShortcutManager.getUserShortcutByID(id);
        return s == null || s.getKeyCode() == 0 ? "" : s.getShortcutString();
    }
}
