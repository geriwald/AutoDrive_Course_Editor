package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ResamplePreview;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.LaneMergePlan;
import AutoDriveEditor.RoadNetwork.ResamplePlan;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Select tool's page: the selection shape cards (key UseRectangularSelection), the number of
 * selected nodes, and the Path section: Resample when the selection holds a path to resample, and
 * Merge into two-way beside it when the selection holds two opposite one-way lanes (disabled
 * otherwise, its tooltip saying why), then, while a preview is shown, the summary, the slowest
 * corner, Cancel and Apply.
 */
public class SelectOptionsPage extends JPanel {

    private final JLabel count = new JLabel();
    private final SpeedRow speedRow = new SpeedRow();
    private final JPanel pathSection = new JPanel(new MigLayout("wrap 1, insets 0, gap 0 6, hidemode 3", "[grow, fill]"));
    private final JButton resample, merge;
    private JButton apply;
    private final OptionRow pathRow;
    private final JPanel pendingSection = new JPanel(new MigLayout("wrap 1, insets 0, gap 0 4, hidemode 3", "[grow, fill]"));
    private final JLabel summary = new JLabel(), slowest = new JLabel();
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
        resample = new ToolToolTip.Button(ResamplePreview.buttonText(1), null);
        ToolToolTip.install(resample, getLocaleString("toolpanel_name_Resample"), getLocaleString("help_action_Resample_what"),
                shortcutOf(ShortcutManager.ShortcutID.RESAMPLE_PATH_SHORTCUT), null);
        resample.addActionListener(e -> ResamplePreview.start());
        // a row like the others: "Path" in the label column, Resample in the cards' column
        JPanel resampleCell = new JPanel(new MigLayout("insets 0, gap 0", "[]push", "[center]"));
        resampleCell.setOpaque(false);
        resampleCell.add(resample);
        merge = new ToolToolTip.Button(ResamplePreview.mergeButtonText(), null);
        ToolToolTip.install(merge, getLocaleString("toolpanel_name_MergeLanes"), getLocaleString("help_action_MergeLanes_what"),
                shortcutOf(ShortcutManager.ShortcutID.MERGE_LANES_SHORTCUT), null);
        merge.addActionListener(e -> ResamplePreview.startMerge());
        merge.setRequestFocusEnabled(false);
        merge.setFont(ToolPanel.textFont());
        resampleCell.add(merge, "gapleft 6");
        pathRow = new OptionRow("toolpanel_path_label", () -> -1, resampleCell);
        pathSection.add(pathRow);

        pendingSection.setOpaque(false);
        summary.setFont(ToolPanel.textFont().deriveFont(Font.BOLD));
        slowest.setForeground(UIManager.getColor("Label.disabledForeground"));
        slowest.setFont(ToolPanel.textFont());
        pendingSection.add(summary, "wmin 0");
        pendingSection.add(slowest, "wmin 0");
        ApplyCancel applyCancel = new ApplyCancel(null, "help_action_ResampleCancel_what", ResamplePreview::cancel,
                "help_action_ResampleApply_what", ResamplePreview::apply);
        resample.setRequestFocusEnabled(false);
        resample.setFont(ToolPanel.textFont());
        JButton cancel = applyCancel.cancel;
        apply = applyCancel.apply;
        JPanel actions = applyCancel.row;
        pendingSection.add(actions);
        pathSection.add(pendingSection);
        add(pathSection, "gaptop 2");
        putClientProperty("resampleButton", resample);
        putClientProperty("mergeButton", merge);
        putClientProperty("resampleSummary", summary);
        putClientProperty("cancelButton", cancel);
        putClientProperty("applyButton", apply);
        putClientProperty("refresh", (Runnable) this::refreshNow);

        Runnable onSelection = () -> {
            showCount();
            refresh.restart();
        };
        MultiSelectManager.onSelectionChanged(onSelection);
        Runnable follow = this::showPreview;
        ResamplePreview.addListener(follow);
        addHierarchyListener(e -> {
            ResamplePreview.removeListener(follow);
            if (getParent() != null) ResamplePreview.addListener(follow);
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

    // the Resample button, from the selection as it is now
    private void refreshNow() {
        refresh.stop();
        if (ResamplePreview.isActive()) {
            showPreview();
            return;
        }
        int paths = 0;
        LaneMergePlan lanes = null;
        if (RoadMap.networkNodesList != null && MultiSelectManager.multiSelectList.size() > 0) {
            paths = ResamplePreview.planFor(new ArrayList<>(MultiSelectManager.multiSelectList)).paths;
            lanes = ResamplePreview.mergePlanFor(new ArrayList<>(MultiSelectManager.multiSelectList));
        }
        boolean canMerge = lanes != null && !lanes.isRefused();
        merge.setEnabled(canMerge);
        // disabled, the tooltip gives the refusal with its measured values
        ToolToolTip.install(merge, getLocaleString("toolpanel_name_MergeLanes"),
                canMerge || lanes == null ? getLocaleString("help_action_MergeLanes_what") : ResamplePreview.refusalText(lanes),
                shortcutOf(ShortcutManager.ShortcutID.MERGE_LANES_SHORTCUT), null);
        resample.setText(ResamplePreview.buttonText(Math.max(1, paths)));
        resample.setEnabled(paths > 0);
        // disabled, the tooltip says what the selection lacks
        ToolToolTip.install(resample, getLocaleString("toolpanel_name_Resample"),
                getLocaleString(paths > 0 ? "help_action_Resample_what" : "toolpanel_resample_none_tip"),
                shortcutOf(ShortcutManager.ShortcutID.RESAMPLE_PATH_SHORTCUT), null);
        pathSection.setVisible(!MultiSelectManager.multiSelectList.isEmpty());
        showSpeed();
        pendingSection.setVisible(false);
        resample.setVisible(true);
        pathRow.setVisible(true);
        revalidate();
        repaint();
    }

    // while the preview is shown: its summary, the slowest corner, Cancel and Apply
    private void showPreview() {
        ResamplePlan plan = ResamplePreview.plan();
        LaneMergePlan lanes = ResamplePreview.mergePlan();
        if (plan == null && lanes == null) {
            refreshNow();
            return;
        }
        pathSection.setVisible(true);
        resample.setVisible(false);
        pathRow.setVisible(false);
        pendingSection.setVisible(true);
        if (lanes != null) {
            // a refused selection shows its reason, and there is nothing to apply
            summary.setText(lanes.isRefused() ? ResamplePreview.refusalText(lanes) : ResamplePreview.mergeSummary(lanes));
            slowest.setText(lanes.isRefused() ? "" : ResamplePreview.slowestText(lanes));
            apply.setEnabled(!lanes.isRefused());
        } else {
            summary.setText(ResamplePreview.summary(plan));
            slowest.setText(ResamplePreview.slowestText(plan));
            apply.setEnabled(true);
        }
        revalidate();
        repaint();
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
