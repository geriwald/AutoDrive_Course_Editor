package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.Locale;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Link tool's own options, under the Node type and Link type rows of the Tool panel: the
 * shape (Straight / Curve cards), the control points of a curve (number cards), the node spacing,
 * and the pending paths with Flip direction, Reset curve, Cancel and Apply (Apply is the primary button).
 */
public class LinkOptionsPage extends JPanel {

    private final OptionRow shapeRow;
    private final OptionRow curveSection;
    private final JLabel slowest = new JLabel();
    private final JPanel pendingSection = new JPanel(new MigLayout("wrap 1, insets 4 0 0 0, gap 0 4, hidemode 3", "[grow, fill]"));
    private final JLabel pendingLabel = new JLabel();
    private final JButton reset;

    public LinkOptionsPage() {
        super(new MigLayout("wrap 1, insets 0, gap 0 6, hidemode 3", "[grow, fill]"));
        setOpaque(false);

        shapeRow = new OptionRow("toolpanel_shape_label", () -> ToolSettings.getShape().ordinal(),
                new OptionCard(getLocaleString("toolpanel_shape_straight"), CardGlyphs.STRAIGHT,
                        () -> ToolSettings.setShape(ToolSettings.Shape.STRAIGHT)).describe("help_option_shape_straight_what"),
                new OptionCard(getLocaleString("toolpanel_shape_curve"), CardGlyphs.CURVE,
                        () -> ToolSettings.setShape(ToolSettings.Shape.CURVE)).describe("help_option_shape_curve_what"));
        add(shapeRow);

        OptionCard[] counts = new OptionCard[4];
        for (int i = 0; i < counts.length; i++) {
            int count = i + 1;
            counts[i] = new OptionCard(String.valueOf(count), null, () -> LinkButton.setControlPoints(count))
                    .describe("help_option_control_points_what");
        }
        curveSection = new OptionRow("panel_curve_label_control_points",
                () -> Math.max(1, Math.min(4, EditorXML.curveControlPointDefault)) - 1, counts);
        add(curveSection);
        putClientProperty("curveSection", curveSection);


        pendingSection.setOpaque(false);
        JPanel head = new JPanel(new MigLayout("insets 0, gap 6 0", "[][grow, fill]", "[center]"));
        head.setOpaque(false);
        pendingLabel.setFont(ToolPanel.textFont().deriveFont(Font.BOLD));
        head.add(pendingLabel);
        head.add(new JSeparator());
        pendingSection.add(head);
        // the same word and icon as the Flip tool
        JButton reverse = new ToolToolTip.Button(getLocaleString("toolpanel_pending_reverse"),
                AutoDriveEditor.Managers.IconManager.getSVGIcon(AutoDriveEditor.Managers.IconManager.BUTTON_FLIP_CONNECTION_ICON, 16, 16));
        // one description per action, the same as the Help's where it has one
        ToolToolTip.install(reverse, getLocaleString("toolpanel_name_PendingFlip"), getLocaleString("help_action_PendingFlip_what"), "", null);
        reverse.addActionListener(e -> LinkButton.reversePending());
        putClientProperty("reverseButton", reverse);
        reset = new ToolToolTip.Button(getLocaleString("toolpanel_pending_reset"),
                AutoDriveEditor.Managers.IconManager.getSVGIcon(AutoDriveEditor.Managers.IconManager.RESET_ICON, 16, 16));
        ToolToolTip.install(reset, getLocaleString("toolpanel_name_PendingReset"), getLocaleString("help_action_PendingReset_what"), "", null);
        reset.addActionListener(e -> LinkButton.resetPending());
        putClientProperty("resetButton", reset);
        JPanel flipRow = new JPanel(new MigLayout("insets 0, gap 6 0, hidemode 3", "[][][grow]", "[center]"));
        flipRow.setOpaque(false);
        flipRow.add(reverse);
        flipRow.add(reset);
        slowest.setForeground(UIManager.getColor("Label.disabledForeground"));
        slowest.setFont(ToolPanel.textFont());
        flipRow.add(slowest, "gapleft 4, wmin 0");
        pendingSection.add(flipRow);
        JButton cancel = new ToolToolTip.Button(getLocaleString("toolpanel_pending_cancel"), null);
        ToolToolTip.install(cancel, getLocaleString("toolpanel_name_PendingCancel"), getLocaleString("help_action_PendingCancel_what"),
                shortcutOf(AutoDriveEditor.Managers.ShortcutManager.ShortcutID.CANCEL_SHORTCUT), null);
        cancel.addActionListener(e -> LinkButton.cancelPending());
        JButton apply = new ToolToolTip.Button(getLocaleString("toolpanel_pending_apply"), null);
        // the primary action, filled with the accent like a default button
        apply.putClientProperty("FlatLaf.style", "background: $Component.accentColor; foreground: #fff; "
                + "borderColor: $Component.accentColor; focusedBorderColor: $Component.focusColor; hoverBackground: darken($Component.accentColor,6%); "
                + "pressedBackground: darken($Component.accentColor,12%)");
        ToolToolTip.install(apply, getLocaleString("toolpanel_name_PendingApply"), getLocaleString("controls_link_enter"),
                shortcutOf(AutoDriveEditor.Managers.ShortcutManager.ShortcutID.APPLY_CURVE_SHORTCUT), null);
        apply.addActionListener(e -> LinkButton.applyPending());
        for (JButton b : new JButton[]{reverse, reset, cancel, apply}) {
            b.setRequestFocusEnabled(false);
            b.setFont(ToolPanel.textFont());
        }
        apply.setFont(ToolPanel.textFont().deriveFont(Font.BOLD));
        putClientProperty("cancelButton", cancel);
        putClientProperty("applyButton", apply);
        JPanel actions = new JPanel(new MigLayout("insets 0, gap 6 0", "push[][]"));
        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(apply);
        pendingSection.add(actions);
        add(pendingSection, "gaptop 2");
        // a right click that keeps the pending paths flashes this section
        Runnable flash = this::flashPending;
        LinkButton.addPendingFlashListener(flash);
        addHierarchyListener(e -> {
            LinkButton.removePendingFlashListener(flash);
            if (getParent() != null) LinkButton.addPendingFlashListener(flash);
        });
        putClientProperty("pendingLabel", pendingLabel);

        Runnable follow = this::showState;
        ToolPanelListeners.followToolSettings(this, follow);
        LinkButton.addPendingListener(follow);
        addHierarchyListener(e -> {
            LinkButton.removePendingListener(follow);
            if (getParent() != null) LinkButton.addPendingListener(follow);
        });
        showState();
    }

    // the slowest corner over every pending curve, as AutoDrive will drive it
    private void showSlowest() {
        double speed = Double.MAX_VALUE, turn = 0;
        for (AutoDriveEditor.Classes.Links.PendingPath link : LinkButton.pendingPaths()) {
            if (!link.isCurve()) continue;
            link.getCurve().refreshPreview();
            double[] turns = link.getCurve().getTurnDegrees();
            int i = AutoDriveEditor.GUI.Checks.CurveTurns.slowestIndex(turns);
            if (i < 0) continue;
            double s = AutoDriveEditor.GUI.Checks.CurveTurns.speeds(new double[]{turns[i]})[0];
            if (s < speed) {
                speed = s;
                turn = turns[i];
            }
        }
        slowest.setVisible(curveSectionVisible());
        slowest.setText(speed == Double.MAX_VALUE ? getLocaleString("panel_curve_slowest_none")
                : String.format(Locale.ROOT, getLocaleString("panel_curve_slowest"), speed, turn));
    }

    private boolean curveSectionVisible() { return ToolSettings.getShape() == ToolSettings.Shape.CURVE; }

    private void showState() {
        shapeRow.sync();
        curveSection.sync();
        curveSection.setVisible(curveSectionVisible());
        reset.setVisible(curveSectionVisible());
        showSlowest();
        int n = LinkButton.pendingCount();
        pendingLabel.setText(getLocaleString(n == 1 ? "toolpanel_pending_one" : "toolpanel_pending_many").replace("{n}", String.valueOf(n)));
        pendingSection.setVisible(n > 0);
        revalidate();
        repaint();
    }

    private static String shortcutOf(AutoDriveEditor.Managers.ShortcutManager.ShortcutID id) {
        AutoDriveEditor.Classes.KeyBinds.Shortcut s = AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID(id);
        return s == null ? "" : s.getShortcutString();
    }

    // the Pending section lights up in the accent colour for a moment
    private void flashPending() {
        Color accent = UIManager.getColor("Component.accentColor");
        Color bg = UIManager.getColor("Panel.background");
        if (accent == null || bg == null) return;
        pendingSection.setOpaque(true);
        pendingSection.setBackground(new Color((accent.getRed() + 2 * bg.getRed()) / 3, (accent.getGreen() + 2 * bg.getGreen()) / 3,
                (accent.getBlue() + 2 * bg.getBlue()) / 3));
        pendingSection.repaint();
        Timer off = new Timer(700, e -> {
            pendingSection.setOpaque(false);
            pendingSection.repaint();
        });
        off.setRepeats(false);
        off.start();
    }
}
