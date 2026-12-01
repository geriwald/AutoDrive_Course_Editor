package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Help.LegendColours;
import AutoDriveEditor.GUI.Help.LegendModel;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import java.awt.*;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;

/**
 * The Link tool's page of the Tool panel: link type (with its legend symbol), node type of the new
 * nodes, node spacing, and the pending paths with Apply and Cancel.
 */
public class LinkOptionsPage extends JPanel {

    private final Map<LinkType, JRadioButton> typeButtons = new EnumMap<>(LinkType.class);
    private final JRadioButton straight = new JRadioButton(getLocaleString("toolpanel_shape_straight"));
    private final JRadioButton curve = new JRadioButton(getLocaleString("toolpanel_shape_curve"));
    private final JPanel curveSection = new JPanel(new MigLayout("insets 0, gap 6 0"));
    private final JRadioButton[] controlPointButtons = new JRadioButton[4];
    private final JLabel slowest = new JLabel();
    private final JPanel pendingSection = new JPanel(new MigLayout("insets 6 0 0 0, gap 6 4", "[grow, fill][][]"));
    private final JLabel pendingLabel = new JLabel();

    public LinkOptionsPage() {
        super(new MigLayout("wrap 1, insets 0, gap 0 6, hidemode 3", "[grow, fill]"));
        setOpaque(false);

        JPanel shape = new JPanel(new MigLayout("insets 0, gap 8 0"));
        shape.setOpaque(false);
        shape.add(new JLabel(getLocaleString("toolpanel_shape_label")));
        ButtonGroup shapes = new ButtonGroup();
        for (JRadioButton b : new JRadioButton[]{straight, curve}) {
            b.setOpaque(false);
            b.setFocusable(false);
            shapes.add(b);
            shape.add(b);
        }
        straight.addActionListener(e -> ToolSettings.setShape(ToolSettings.Shape.STRAIGHT));
        curve.addActionListener(e -> ToolSettings.setShape(ToolSettings.Shape.CURVE));
        add(shape);

        curveSection.setOpaque(false);
        curveSection.add(new JLabel(getLocaleString("panel_curve_label_control_points")));
        ButtonGroup counts = new ButtonGroup();
        for (int i = 0; i < 4; i++) {
            int count = i + 1;
            JRadioButton b = new JRadioButton(String.valueOf(count));
            b.setOpaque(false);
            b.setFocusable(false);
            b.addActionListener(e -> LinkButton.setControlPoints(count));
            counts.add(b);
            controlPointButtons[i] = b;
            curveSection.add(b);
        }
        add(curveSection);
        putClientProperty("curveSection", curveSection);

        add(new JLabel(getLocaleString("toolpanel_link_type_label")), "gaptop 4");
        JPanel types = new JPanel(new MigLayout("wrap 2, insets 0 8 0 0, gap 8 2", "[][]"));
        types.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        List<LegendModel.ConnectionRow> rows = LegendModel.connectionRows(LegendColours.fromEditorSettings());
        LinkType[] order = {LinkType.ONE_WAY, LinkType.TWO_WAY, LinkType.REVERSE, LinkType.REVERSE_PLUS_ONE_WAY};
        for (int i = 0; i < order.length; i++) {
            LinkType type = order[i];
            JRadioButton radio = new JRadioButton(getLocaleString("toolpanel_link_type_" + type.name().toLowerCase(Locale.ROOT)));
            radio.setOpaque(false);
            radio.setFocusable(false);
            radio.addActionListener(e -> ToolSettings.setLinkType(type));
            group.add(radio);
            typeButtons.put(type, radio);
            types.add(radio);
            types.add(new JLabel(LegendSymbols.connection(rows.get(i).main)));
        }
        add(types);

        add(new NodeTypeChooser("toolpanel_new_nodes_label"), "gaptop 4");
        add(new SpacingSlider(), "gaptop 4");


        pendingSection.setOpaque(false);
        pendingSection.add(pendingLabel, "span, wrap");
        // the same word and icon as the Flip tool
        JButton reverse = new ToolToolTip.Button(getLocaleString("toolpanel_pending_reverse"),
                AutoDriveEditor.Managers.IconManager.getSVGIcon(AutoDriveEditor.Managers.IconManager.BUTTON_FLIP_CONNECTION_ICON, 16, 16));
        reverse.setFocusable(false);
        // one description per action, the same as the Help's where it has one
        ToolToolTip.install(reverse, getLocaleString("toolpanel_name_PendingFlip"), getLocaleString("help_action_PendingFlip_what"), "", null);
        reverse.addActionListener(e -> LinkButton.reversePending());
        pendingSection.add(reverse, "span, split 1, wrap");
        putClientProperty("reverseButton", reverse);
        pendingSection.add(slowest, "span, wrap");
        JButton cancel = new ToolToolTip.Button(getLocaleString("toolpanel_pending_cancel"), null);
        cancel.setFocusable(false);
        ToolToolTip.install(cancel, getLocaleString("toolpanel_name_PendingCancel"), getLocaleString("help_action_PendingCancel_what"),
                shortcutOf(AutoDriveEditor.Managers.ShortcutManager.ShortcutID.CANCEL_SHORTCUT), null);
        cancel.addActionListener(e -> LinkButton.cancelPending());
        JButton apply = new ToolToolTip.Button(getLocaleString("toolpanel_pending_apply"), null);
        apply.setFocusable(false);
        ToolToolTip.install(apply, getLocaleString("toolpanel_name_PendingApply"), getLocaleString("controls_link_enter"),
                shortcutOf(AutoDriveEditor.Managers.ShortcutManager.ShortcutID.APPLY_CURVE_SHORTCUT), null);
        apply.addActionListener(e -> LinkButton.applyPending());
        pendingSection.add(cancel, "skip 1");
        pendingSection.add(apply);
        add(pendingSection, "gaptop 4");
        // a right click that keeps the pending paths flashes this section
        Runnable flash = this::flashPending;
        LinkButton.addPendingFlashListener(flash);
        addHierarchyListener(e -> {
            LinkButton.removePendingFlashListener(flash);
            if (getParent() != null) LinkButton.addPendingFlashListener(flash);
        });
        putClientProperty("pendingLabel", pendingLabel);

        Runnable follow = this::showState;
        ToolSettings.addListener(follow);
        LinkButton.addPendingListener(follow);
        addHierarchyListener(e -> {
            ToolSettings.removeListener(follow);
            LinkButton.removePendingListener(follow);
            if (getParent() != null) {
                ToolSettings.addListener(follow);
                LinkButton.addPendingListener(follow);
            }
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
        JRadioButton type = typeButtons.get(ToolSettings.getLinkType());
        if (type != null) type.setSelected(true);
        boolean curved = ToolSettings.getShape() == ToolSettings.Shape.CURVE;
        (curved ? curve : straight).setSelected(true);
        curveSection.setVisible(curved);
        int points = Math.max(1, Math.min(4, EditorXML.curveControlPointDefault));
        controlPointButtons[points - 1].setSelected(true);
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
