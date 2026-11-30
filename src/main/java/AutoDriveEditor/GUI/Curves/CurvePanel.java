package AutoDriveEditor.GUI.Curves;

import AutoDriveEditor.Classes.Curves.ArcSpline;
import AutoDriveEditor.Classes.Interfaces.CurveInterface;
import AutoDriveEditor.GUI.Checks.CurveTurns;
import AutoDriveEditor.Classes.UI_Components.PopoutJPanel;
import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.Curves.CurvePanelRules.KeyAction;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.View.DockablePanel;
import AutoDriveEditor.Managers.CurveManager;
import AutoDriveEditor.Managers.PopupManager;
import AutoDriveEditor.RoadNetwork.Connection;
import net.miginfocom.swing.MigLayout;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static AutoDriveEditor.AutoDriveEditor.curveManager;
import static AutoDriveEditor.AutoDriveEditor.gameControlsManager;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.Util_Classes.GUIUtils.makeRadioButton;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogCurveInfoMenu.bDebugLogCurveInfo;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogGUIInfoMenu.bDebugLogGUIInfo;
import static AutoDriveEditor.GUI.TextPanel.showInTextArea;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_SUBPRIO;
import static AutoDriveEditor.XMLConfig.EditorXML.*;
import static javax.swing.JLayeredPane.POPUP_LAYER;

/**
 * The options of the curve being edited, docked at the bottom of the map. One column, in the
 * style of the Action Bar dropdowns: thin frame, bold titles with an accent rule, flat buttons.
 * Enter applies the curve and Esc cancels it while the panel is shown (see {@link CurvePanelRules}).
 */
public class CurvePanel extends JPanel implements ActionListener, ItemListener {

    // CurvePanel ActionCommands

    public static final String BUTTON_COMMIT_CURVE = "Confirm Curve";
    public static final String BUTTON_CANCEL_CURVE = "Cancel Curve";
    public static final String RADIOBUTTON_PATHTYPE_REGULAR = "Regular";
    public static final String RADIOBUTTON_PATHTYPE_SUBPRIO = "SubPrio";

    public static final String RADIOBUTTON_CONNECTION_NORMAL = "Normal";
    public static final String RADIOBUTTON_CONNECTION_REVERSE = "Reverse";
    public static final String RADIOBUTTON_CONNECTION_DUAL = "Dual";

    // CurvePanel GUI elements
    public static PopoutJPanel curveOptionsPanel;

    public static JRadioButton nodePriorityRegular;
    public static JRadioButton nodePrioritySubPrio;

    public static JRadioButton curvePathNormal;
    public static JRadioButton curvePathReverse;
    public static JRadioButton curvePathDual;

    private final JLabel moveGrip;
    private final JLabel panelTitle;
    private final JButton floatButton;
    private final JLabel controlPointsTitle;
    private final JSeparator controlPointsRule;
    private final JPanel controlPointsRow;
    private final ButtonGroup controlPointsGroup = new ButtonGroup();
    private List<Integer> controlPointChoices = Collections.emptyList();
    private final JLabel spacingHint;
    private final JLabel slowestLabel;

    public CurvePanel() {

        curveOptionsPanel = PopupManager.makePopupPanel(null, "", "insets 0, gap 2, wrap 1, fillx, hidemode 3", PopoutJPanel.Justification.CENTER, false);
        curveOptionsPanel.setSticky(true);
        curveOptionsPanel.setAnimationSpeed(8);
        curveOptionsPanel.setAnchorComponent(getMapPanel());
        // stay inside the map, at its bottom, above the screen edge and the taskbar
        curveOptionsPanel.setDockedAtAnchorBottom(true);
        curveOptionsPanel.setAnchorPositionY(-25);
        getMapPanel().add(curveOptionsPanel, POPUP_LAYER);

        // header: move grip (while floating), the curve kind, and Float / Dock, like the Help panel
        JPanel header = new JPanel(new MigLayout("insets 0 0 2 0, gap 4, hidemode 3, aligny center"));
        header.setOpaque(false);
        moveGrip = new JLabel(new DockablePanel.Grip(false));
        moveGrip.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        header.add(moveGrip);
        panelTitle = new JLabel(getLocaleString("panel_curve_title_bezier"));
        panelTitle.setFont(panelTitle.getFont().deriveFont(Font.BOLD, panelTitle.getFont().getSize2D() + 1f));
        header.add(panelTitle, "pushx, growx");
        floatButton = new JButton();
        floatButton.putClientProperty("JButton.buttonType", "toolBarButton");
        floatButton.setMargin(new Insets(0, 5, 0, 5));
        floatButton.setFocusable(false);
        floatButton.addActionListener(e -> setFloating(!curvePanelState.floating));
        header.add(floatButton);
        // the floating state read from the config decides the header before it is first laid out
        if (!curvePanelState.hasBounds()) curvePanelState.floating = false;
        updateHeader();
        PanelMover mover = new PanelMover();
        for (Component c : new Component[]{header, panelTitle, moveGrip}) {
            c.addMouseListener(mover);
            c.addMouseMotionListener(mover);
        }
        curveOptionsPanel.add(header, "growx");
        JSeparator headerRule = new JSeparator();
        Color accent = UIManager.getColor("Component.accentColor");
        if (accent != null) headerRule.setForeground(accent);
        curveOptionsPanel.add(headerRule, "growx");

        addSectionTitle(new JLabel(getLocaleString("panel_curve_label_node_priority")), new JSeparator());
        ButtonGroup nodePriorityGroup = new ButtonGroup();
        nodePriorityRegular = makeRadioButton(null, RADIOBUTTON_PATHTYPE_REGULAR, "panel_curve_radio_regular_tooltip", null, true, false, null, nodePriorityGroup, false, this);
        addRadioRow(nodePriorityRegular, new DotIcon(colourNodeRegular), "panel_curve_radio_regular");
        nodePrioritySubPrio = makeRadioButton(null, RADIOBUTTON_PATHTYPE_SUBPRIO, "panel_curve_radio_subprio_tooltip", null, false, false, null, nodePriorityGroup, false, this);
        addRadioRow(nodePrioritySubPrio, new DotIcon(colourNodeSubprio), "panel_curve_radio_subprio");

        addSectionTitle(new JLabel(getLocaleString("panel_curve_label_connection_type")), new JSeparator());
        ButtonGroup connectionTypeGroup = new ButtonGroup();
        curvePathNormal = makeRadioButton(null, RADIOBUTTON_CONNECTION_NORMAL, "panel_curve_radio_normal_tooltip", null, false, false, null, connectionTypeGroup, false, this);
        addRadioRow(curvePathNormal, getSVGIcon(CURVEPANEL_CONNECTION_REGULAR_ICON), "panel_curve_radio_normal");
        curvePathReverse = makeRadioButton(null, RADIOBUTTON_CONNECTION_REVERSE, "panel_curve_radio_reverse_tooltip", null, false, false, null, connectionTypeGroup, false, this);
        addRadioRow(curvePathReverse, getSVGIcon(CURVEPANEL_CONNECTION_REVERSE_ICON), "panel_curve_radio_reverse");
        curvePathDual = makeRadioButton(null, RADIOBUTTON_CONNECTION_DUAL, "panel_curve_radio_dual_tooltip", null, false, false, null, connectionTypeGroup, false, this);
        addRadioRow(curvePathDual, getSVGIcon(CURVEPANEL_CONNECTION_DUAL_ICON), "panel_curve_radio_dual");

        addSectionTitle(new JLabel(getLocaleString("panel_curve_title")), new JSeparator());
        JButton flipDirectionButton = new JButton(getLocaleString("panel_curve_swap_label"), getSVGIcon(BUTTON_FLIP_CONNECTION_ICON));
        flipDirectionButton.putClientProperty("JButton.buttonType", "toolBarButton");
        flipDirectionButton.setToolTipText(getLocaleString("panel_curve_swap"));
        flipDirectionButton.setHorizontalAlignment(SwingConstants.LEADING);
        flipDirectionButton.setFocusable(false);
        flipDirectionButton.addActionListener(e -> curveManager.swapCurveDirection());
        curveOptionsPanel.add(flipDirectionButton, "growx");

        // the control point count: one radio per allowed count, hidden when the count is fixed
        controlPointsTitle = new JLabel(getLocaleString("panel_curve_label_control_points"));
        controlPointsRule = new JSeparator();
        addSectionTitle(controlPointsTitle, controlPointsRule);
        controlPointsRow = new JPanel(new MigLayout("insets 0 2 0 0, gap 6"));
        controlPointsRow.setOpaque(false);
        curveOptionsPanel.add(controlPointsRow);

        // where AutoDrive will slow down most on this curve, updated while it is edited
        slowestLabel = new JLabel();
        slowestLabel.setIconTextGap(6);
        curveOptionsPanel.add(slowestLabel, "gaptop 6");

        // a muted reminder of the spacing gesture, with the live value
        JPanel hintRow = new JPanel(new MigLayout("insets 6 2 0 0, gap 3, aligny center"));
        hintRow.setOpaque(false);
        hintRow.add(new LegendSymbols.KeyCaps(Collections.singletonList("Ctrl")).compact().withoutPlus());
        hintRow.add(new JLabel(LegendSymbols.mouse(GestureRow.Mouse.WHEEL)));
        spacingHint = new JLabel();
        spacingHint.setForeground(UIManager.getColor("Label.disabledForeground"));
        spacingHint.setFont(spacingHint.getFont().deriveFont(spacingHint.getFont().getSize2D() - 1f));
        hintRow.add(spacingHint);
        curveOptionsPanel.add(hintRow);
        refreshSpacingHint();

        JPanel buttonRow = new JPanel(new MigLayout("insets 8 0 0 0, gap 6", "push[][]"));
        buttonRow.setOpaque(false);
        JButton cancelCurve = new JButton(getLocaleString("panel_curve_cancel_label"));
        cancelCurve.putClientProperty("JButton.buttonType", "toolBarButton");
        cancelCurve.setToolTipText(getLocaleString("panel_curve_cancel") + " (Esc)");
        cancelCurve.setFocusable(false);
        cancelCurve.setActionCommand(BUTTON_CANCEL_CURVE);
        cancelCurve.addActionListener(this);
        buttonRow.add(cancelCurve);
        JButton commitCurve = new JButton(getLocaleString("panel_curve_apply_label"));
        // the default action, in the accent colour
        commitCurve.putClientProperty("FlatLaf.style", "background: $Component.accentColor; foreground: #fff; borderColor: $Component.accentColor; focusedBorderColor: $Component.accentColor; font: bold");
        commitCurve.setToolTipText(getLocaleString("panel_curve_confirm") + " (Enter)");
        commitCurve.setFocusable(false);
        commitCurve.setActionCommand(BUTTON_COMMIT_CURVE);
        commitCurve.addActionListener(this);
        buttonRow.add(commitCurve);
        curveOptionsPanel.add(buttonRow, "growx");

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this::curveKey);

        // back where it was left floating, else docked at the bottom of the map
        if (curvePanelState.floating) curveOptionsPanel.setFloatingLocation(new Point(curvePanelState.x, curvePanelState.y));
    }

    private void updateHeader() {
        floatButton.setText(getLocaleString(curvePanelState.floating ? "panel_dock" : "panel_float"));
        floatButton.setToolTipText(getLocaleString(curvePanelState.floating ? "panel_curve_dock_tooltip" : "panel_float_tooltip"));
        moveGrip.setVisible(curvePanelState.floating);
        floatButton.revalidate();
    }

    /** Floats the panel where it is now, or docks it back at the bottom of the map. */
    private void setFloating(boolean floating) {
        curvePanelState.floating = floating;
        if (floating) {
            Point at = curveOptionsPanel.getScreenLocation();
            if (at == null) at = new Point(curvePanelState.x, curvePanelState.y);
            curveOptionsPanel.setFloatingLocation(at);
            rememberPlace();
        } else {
            curveOptionsPanel.setFloatingLocation(null);
        }
        updateHeader();
        curveOptionsPanel.reposition();
    }

    private void rememberPlace() {
        Point at = curveOptionsPanel.getScreenLocation();
        if (at == null) return;
        Dimension size = curveOptionsPanel.getSize();
        curvePanelState.setBounds(at.x, at.y, size.width, size.height);
    }

    /** Moves the floating panel while its header or grip is dragged, and remembers where it was left. */
    private class PanelMover extends MouseAdapter {
        private Point pressScreen;
        private Point pressPanel;

        @Override
        public void mousePressed(MouseEvent e) {
            if (!curvePanelState.floating) return;
            pressScreen = e.getLocationOnScreen();
            pressPanel = curveOptionsPanel.getScreenLocation();
        }

        @Override
        public void mouseDragged(MouseEvent e) {
            if (pressScreen == null || pressPanel == null) return;
            curveOptionsPanel.dragFloatingTo(new Point(pressPanel.x + e.getXOnScreen() - pressScreen.x, pressPanel.y + e.getYOnScreen() - pressScreen.y));
        }

        @Override
        public void mouseReleased(MouseEvent e) {
            if (pressScreen != null) rememberPlace();
            pressScreen = null;
        }
    }

    /** A bold title on the left with an accent rule under it, like the dropdown headers. */
    private static void addSectionTitle(JLabel title, JSeparator rule) {
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        curveOptionsPanel.add(title, "gaptop 6");
        Color accent = UIManager.getColor("Component.accentColor");
        if (accent != null) rule.setForeground(accent);
        curveOptionsPanel.add(rule, "growx");
    }

    /** A radio button followed by an icon and its text; a click on the text selects the radio. */
    private static void addRadioRow(JRadioButton radio, Icon icon, String textKey) {
        JPanel row = new JPanel(new MigLayout("insets 0, gap 2, aligny center"));
        row.setOpaque(false);
        row.add(radio);
        JLabel label = new JLabel(getLocaleString(textKey), icon, SwingConstants.LEADING);
        label.setIconTextGap(6);
        label.setToolTipText(radio.getToolTipText());
        label.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { if (radio.isEnabled()) radio.doClick(); }
        });
        row.add(label);
        curveOptionsPanel.add(row);
    }

    /** Enter applies and Esc cancels the curve while the panel is shown. */
    private boolean curveKey(KeyEvent e) {
        if (e.getID() != KeyEvent.KEY_PRESSED) return false;
        if (curveOptionsPanel == null || !curveOptionsPanel.isVisible() || curveManager.getCurrentCurve() == null) return false;
        if (!inEditorWindow(e.getComponent())) return false;
        boolean chainPending = gameControlsManager != null && gameControlsManager.hasPendingNode();
        KeyAction action = CurvePanelRules.keyAction(e.getKeyCode(), true, chainPending, e.getComponent() instanceof JTextComponent);
        if (action == KeyAction.APPLY) {
            applyCurve();
            return true;
        }
        if (action == KeyAction.CANCEL) {
            cancelCurve();
            return true;
        }
        return false;
    }

    // the editor window, or the curve panel's own popup window above it
    private static boolean inEditorWindow(Component c) {
        if (c == null) return false;
        Window mapWindow = SwingUtilities.getWindowAncestor(getMapPanel());
        Window window = c instanceof Window ? (Window) c : SwingUtilities.getWindowAncestor(c);
        return window != null && (window == mapWindow || window.getOwner() == mapWindow);
    }

    private void applyCurve() {
        curveManager.commitActiveCurve();
        showInTextArea(getLocaleString("toolbar_curves_complete"), true, false);
    }

    private void cancelCurve() {
        curveManager.cancelActiveCurve();
        showInTextArea(getLocaleString("toolbar_curves_canceled"), true, false);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (bDebugLogCurveInfo) LOG.info("CurvePanelListener ActionCommand: {}", e.getActionCommand());
        try {
            switch (e.getActionCommand()) {
                case BUTTON_COMMIT_CURVE:
                    applyCurve();
                    break;
                case BUTTON_CANCEL_CURVE:
                    cancelCurve();
                    break;
            }
        } catch (Exception ignored) {}

    }

    @Override
    public void itemStateChanged(ItemEvent e) {
        AbstractButton actionButton = (AbstractButton) e.getItem();
        if (bDebugLogCurveInfo) LOG.info("CurvePanel ItemStateChange: {}", actionButton.getActionCommand());
        switch (actionButton.getActionCommand()) {
            case RADIOBUTTON_PATHTYPE_REGULAR:
                curveManager.setNodePriority(NODE_FLAG_REGULAR);
                break;
            case RADIOBUTTON_PATHTYPE_SUBPRIO:
                curveManager.setNodePriority(NODE_FLAG_SUBPRIO);
                break;
            case RADIOBUTTON_CONNECTION_NORMAL:
                curveManager.setCurveType(Connection.ConnectionType.REGULAR);
                break;
            case RADIOBUTTON_CONNECTION_REVERSE:
                curveManager.setCurveType(Connection.ConnectionType.REVERSE);
                break;
            case RADIOBUTTON_CONNECTION_DUAL:
                curveManager.setCurveType(Connection.ConnectionType.DUAL);
                break;
        }
        getMapPanel().repaint();
    }

    /** Shows the slowest corner of the curve: AutoDrive's speed there and the turn that causes it. */
    public void refreshSlowest(CurveInterface curve) {
        double[] turns = curve.getTurnDegrees();
        int slowest = CurveTurns.slowestIndex(turns);
        if (slowest < 0) {
            slowestLabel.setText(getLocaleString("panel_curve_slowest_none"));
            slowestLabel.setIcon(null);
            return;
        }
        double speed = CurveTurns.speeds(new double[]{turns[slowest]})[0];
        slowestLabel.setText(String.format(Locale.ROOT, getLocaleString("panel_curve_slowest"), speed, turns[slowest]));
        CurveTurns.Band band = CurveTurns.band(speed);
        slowestLabel.setIcon(new RingIcon(band == CurveTurns.Band.CRAWL ? new Color(230, 30, 30) : band == CurveTurns.Band.SLOW ? new Color(255, 140, 0) : new Color(255, 214, 0)));
    }

    /** Shows the current line node spacing in the hint line. */
    public void refreshSpacingHint() {
        spacingHint.setText(String.format(getLocaleString("panel_curve_spacing_hint"), NodeSpacing.format(linearLineNodeDistance)));
    }

    /** One radio per allowed control point count; the row and its title hide when the count is fixed. */
    private void showControlPointChoices(int numControlPoints, int min, int max) {
        List<Integer> choices = CurvePanelRules.controlPointChoices(min, max);
        if (!choices.equals(controlPointChoices)) {
            controlPointChoices = choices;
            controlPointsRow.removeAll();
            for (AbstractButton b : Collections.list(controlPointsGroup.getElements())) controlPointsGroup.remove(b);
            for (int n : choices) {
                JRadioButton radio = new JRadioButton(String.valueOf(n));
                radio.setOpaque(false);
                radio.setToolTipText(getLocaleString("panel_curve_label_control_points") + ": " + n);
                radio.addActionListener(e -> {
                    curveManager.setNumControlPoints(n);
                    getMapPanel().repaint();
                });
                controlPointsGroup.add(radio);
                controlPointsRow.add(radio);
            }
        }
        boolean shown = !choices.isEmpty();
        controlPointsTitle.setVisible(shown);
        controlPointsRule.setVisible(shown);
        controlPointsRow.setVisible(shown);
        if (shown) {
            int selected = CurvePanelRules.selectedChoice(numControlPoints, min, max);
            ((AbstractButton) controlPointsRow.getComponent(choices.indexOf(selected))).setSelected(true);
        }
    }

    public void showCurvePanel() {
        if (bDebugLogGUIInfo) LOG.info("Showing CurvePanel");
        curveOptionsPanel.setVisible(true);
        curveOptionsPanel.playOpeningAnimation();
        getMapPanel().repaint();
    }

    public void hideCurvePanel() {
        if (bDebugLogGUIInfo) LOG.info("Hiding CurvePanel");
        curveOptionsPanel.setVisible(false);
        curveOptionsPanel.playClosingAnimation();
        getMapPanel().repaint();
    }

    public void updateCurvePanel(CurveManager.CurveInfo curveInfo) {
        if (bDebugLogGUIInfo) LOG.info("Updating CurvePanel with CurveInfo: {}", curveInfo);
        updateCurvePanel(curveInfo.getCurve());
    }

    public void updateCurvePanel(CurveInterface curve) {
        if (bDebugLogGUIInfo) LOG.info("Updating CurvePanel for Curve: {}", curve);
        panelTitle.setText(getLocaleString(curve instanceof ArcSpline ? "panel_curve_title_arc" : "panel_curve_title_bezier"));
        refreshSlowest(curve);
        updateCurvePanel(curve.getNumCurrentControlPoints(), curve.getMinControlPoints(), curve.getMaxControlPoints(), curve.getCurveType(), curve.getCurvePriority());
    }

    public void updateCurvePanel(int numControlPoints, int numMinControlPoints, int numMaxControlPoints, Connection.ConnectionType connectionType, int nodePriority) {
        if (bDebugLogGUIInfo) LOG.info("ControlPoints: {} ( Min {} , Max {} ), MICurveType: {}, NodePriority: {}", numControlPoints, numMinControlPoints, numMaxControlPoints, connectionType, nodePriority);
        showControlPointChoices(numControlPoints, numMinControlPoints, numMaxControlPoints);
        refreshSpacingHint();

        switch (connectionType) {
            case REGULAR:
                curvePathNormal.setSelected(true);
                break;
            case REVERSE:
                curvePathReverse.setSelected(true);
                break;
            case DUAL:
                curvePathDual.setSelected(true);
                break;
        }
        switch (nodePriority) {
            case NODE_FLAG_REGULAR:
                nodePriorityRegular.setSelected(true);
                break;
            case NODE_FLAG_SUBPRIO:
                nodePrioritySubPrio.setSelected(true);
                break;
        }
        curveOptionsPanel.revalidate();
        getMapPanel().repaint();
    }

    public boolean isCurvePanelVisible() { return curveOptionsPanel.isVisible(); }

    /** The speed ring drawn on the map, for the slowest line. */
    private static final class RingIcon implements Icon {
        private final Color colour;

        RingIcon(Color colour) { this.colour = colour; }

        @Override public int getIconWidth() { return 12; }
        @Override public int getIconHeight() { return 12; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setStroke(new BasicStroke(2f));
            g2.setColor(colour);
            g2.drawOval(x + 1, y + 1, 10, 10);
            g2.dispose();
        }
    }

    /** The node colour as a small dot, for the priority choices. */
    private static final class DotIcon implements Icon {
        private final Color colour;

        DotIcon(Color colour) { this.colour = colour; }

        @Override public int getIconWidth() { return 12; }
        @Override public int getIconHeight() { return 12; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(colour);
            g2.fillOval(x + 1, y + 1, 10, 10);
            g2.setColor(colour.darker().darker());
            g2.drawOval(x + 1, y + 1, 10, 10);
            g2.dispose();
        }
    }
}
