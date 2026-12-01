package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ResamplePreview;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.ShortcutManager;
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
 * selected nodes, and the Path section: Resample when the selection holds a path to resample, then,
 * while its preview is shown, the summary, the slowest corner, Cancel and Apply.
 */
public class SelectOptionsPage extends JPanel {

    private final JLabel count = new JLabel();
    private final JPanel pathSection = new JPanel(new MigLayout("wrap 1, insets 4 0 0 0, gap 0 4, hidemode 3", "[grow, fill]"));
    private final JButton resample;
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

        refresh.setRepeats(false);
        pathSection.setOpaque(false);
        JPanel head = new JPanel(new MigLayout("insets 0, gap 6 0", "[][grow, fill]", "[center]"));
        head.setOpaque(false);
        JLabel title = new JLabel(getLocaleString("toolpanel_path_label"));
        title.setFont(ToolPanel.textFont().deriveFont(Font.BOLD));
        head.add(title);
        head.add(new JSeparator());
        pathSection.add(head);

        resample = new ToolToolTip.Button(ResamplePreview.buttonText(1), null);
        ToolToolTip.install(resample, getLocaleString("toolpanel_name_Resample"), getLocaleString("help_action_Resample_what"),
                shortcutOf(ShortcutManager.ShortcutID.RESAMPLE_PATH_SHORTCUT), null);
        resample.addActionListener(e -> ResamplePreview.start());
        pathSection.add(resample, "growx 0");

        pendingSection.setOpaque(false);
        summary.setFont(ToolPanel.textFont().deriveFont(Font.BOLD));
        slowest.setForeground(UIManager.getColor("Label.disabledForeground"));
        slowest.setFont(ToolPanel.textFont());
        pendingSection.add(summary, "wmin 0");
        pendingSection.add(slowest, "wmin 0");
        JButton cancel = new ToolToolTip.Button(getLocaleString("toolpanel_pending_cancel"), null);
        ToolToolTip.install(cancel, getLocaleString("toolpanel_name_PendingCancel"), getLocaleString("help_action_ResampleCancel_what"),
                shortcutOf(ShortcutManager.ShortcutID.CANCEL_SHORTCUT), null);
        cancel.addActionListener(e -> ResamplePreview.cancel());
        JButton apply = new ToolToolTip.Button(getLocaleString("toolpanel_pending_apply"), null);
        // the primary action, filled with the accent like a default button (as the Link tool's Apply)
        apply.putClientProperty("FlatLaf.style", "background: $Component.accentColor; foreground: #fff; "
                + "borderColor: $Component.accentColor; focusedBorderColor: $Component.focusColor; hoverBackground: darken($Component.accentColor,6%); "
                + "pressedBackground: darken($Component.accentColor,12%)");
        ToolToolTip.install(apply, getLocaleString("toolpanel_name_PendingApply"), getLocaleString("help_action_ResampleApply_what"),
                shortcutOf(ShortcutManager.ShortcutID.APPLY_CURVE_SHORTCUT), null);
        apply.addActionListener(e -> ResamplePreview.apply());
        for (JButton b : new JButton[]{resample, cancel, apply}) {
            b.setRequestFocusEnabled(false);
            b.setFont(ToolPanel.textFont());
        }
        apply.setFont(ToolPanel.textFont().deriveFont(Font.BOLD));
        JPanel actions = new JPanel(new MigLayout("insets 0, gap 6 0", "push[][]"));
        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(apply);
        pendingSection.add(actions);
        pathSection.add(pendingSection);
        add(pathSection, "gaptop 2");
        putClientProperty("resampleButton", resample);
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
        if (RoadMap.networkNodesList != null && MultiSelectManager.multiSelectList.size() > 0) {
            paths = ResamplePreview.planFor(new ArrayList<>(MultiSelectManager.multiSelectList)).paths;
        }
        resample.setText(ResamplePreview.buttonText(Math.max(1, paths)));
        resample.setEnabled(paths > 0);
        // disabled, the tooltip says what the selection lacks
        ToolToolTip.install(resample, getLocaleString("toolpanel_name_Resample"),
                getLocaleString(paths > 0 ? "help_action_Resample_what" : "toolpanel_resample_none_tip"),
                shortcutOf(ShortcutManager.ShortcutID.RESAMPLE_PATH_SHORTCUT), null);
        pathSection.setVisible(!MultiSelectManager.multiSelectList.isEmpty());
        pendingSection.setVisible(false);
        resample.setVisible(true);
        revalidate();
        repaint();
    }

    // while the preview is shown: its summary, the slowest corner, Cancel and Apply
    private void showPreview() {
        ResamplePlan plan = ResamplePreview.plan();
        if (plan == null) {
            refreshNow();
            return;
        }
        pathSection.setVisible(true);
        resample.setVisible(false);
        pendingSection.setVisible(true);
        summary.setText(ResamplePreview.summary(plan));
        slowest.setText(ResamplePreview.slowestText(plan));
        revalidate();
        repaint();
    }

    private static String shortcutOf(ShortcutManager.ShortcutID id) {
        AutoDriveEditor.Classes.KeyBinds.Shortcut s = ShortcutManager.getUserShortcutByID(id);
        return s == null || s.getKeyCode() == 0 ? "" : s.getShortcutString();
    }
}
