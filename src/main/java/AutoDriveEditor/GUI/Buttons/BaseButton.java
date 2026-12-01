package AutoDriveEditor.GUI.Buttons;

import AutoDriveEditor.GUI.RenderThreads.ConnectionDrawThread;
import AutoDriveEditor.GUI.ArrowHead;
import AutoDriveEditor.GUI.NodeScreenSize;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.UI_Components.ScaledIcon;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.GUI.Help.ControlText;
import AutoDriveEditor.Classes.UI_Components.SelectionBarBorder;
import AutoDriveEditor.GUI.ToolbarLabel;
import AutoDriveEditor.Managers.RenderManager.Drawable;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.MapNode;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleStringOrEnglish;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogGUIInfoMenu.bDebugLogGUIInfo;
import static AutoDriveEditor.Managers.ButtonManager.*;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_SUBPRIO;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

public abstract class BaseButton extends Drawable implements ButtonInterface, ToolTipBuilder, ActionListener, MouseListener {

    public ButtonNode buttonNode;
    protected AbstractButton button;
    // labelShown is null until the toolbar manages the button label
    private Boolean labelShown = null;
    // the tooltip as the button built it, before the shortcut cycle hint
    private String rawTooltip;
    private static BaseButton instance;

    //
    // Base class for all buttons, all options have defaults set here.
    //
    // Override these functions in your button class to change
    // the default behavior.
    //

    public String getButtonID() { return "BaseButton"; }

    public String getButtonAction() { return "BaseAction"; }

    public String getButtonPanel() { return "BasePanel"; }

    public String getInfoText() {  return ""; }

    /** The tool's page of the Tool panel, below its header; null when the tool has no options. */
    public javax.swing.JComponent createToolOptions() { return null; }

    /** True when the tool uses the Node type of the Tool panel; its row is greyed out otherwise. */
    public boolean usesNodeType() { return false; }

    /** True when the tool uses the Link type of the Tool panel; its row is greyed out otherwise. */
    public boolean usesLinkType() { return false; }

    /** The tool's state for the Tool panel's state line when the tool is selected: short, never instructions; "" for none. */
    public String stateText() { return ""; }

    /** The tool's Controls: the Help panel's table and, per state, the gestures bar of the Tool panel. */
    public AutoDriveEditor.GUI.Help.ToolControls controls() {
        return AutoDriveEditor.GUI.Help.ToolControls.simple("controls_click_tool", useMultiSelection() ? "help_mouse_left_drag_select" : null, false);
    }

    public String getHelpText() { return this.getButtonID() + " HelpText"; }

    public Boolean ignoreButtonDeselect() { return false; }

    public Boolean showHoverNodeSelect() { return true; }

    public Boolean alwaysSelectHidden() { return false; }

    public Boolean useMultiSelection() { return false; }

    public Boolean usePanelEdgeScrolling() { return false; }

    public Boolean previewNodeSelectionChange() { return true; }

    public Boolean previewNodeHiddenChange() { return false; }

    public Boolean previewNodeFlagChange() { return false; }

    public Boolean previewConnectionHiddenChange() { return false; }

    public Integer getLineDetectionInterval() { return 10; }

    public Boolean getShowHighlightSelected() { return false; }

    public Boolean addSelectedToMultiSelectList() { return true; }

    public Boolean ignoreDeselect() { return false; }

    public void onButtonCreation() {};

    // triggered when a button is selected
    public void onButtonSelect() {}

    // triggered when a button is deselected
    public void onButtonDeselect() {}

    public void onConfigChange() {}

    // override this function if you want your button to draw custom graphics
    // to the MapPanel, see the RenderManager class for more information on
    // the functions to set the render priority in your button.
    public void drawToScreen(Graphics g) {}

    //
    // Handy Dandy MouseListener functions, override these in your button class
    // to save you having to manually add listeners to your buttons.
    //

    public void mouseClicked(MouseEvent e) {}

    public void mousePressed(MouseEvent e) {}

    public void mouseReleased(MouseEvent e) {}

    public void mouseDragged(MouseEvent e) {}

    public void mouseMoved(MouseEvent e) {}

    public void mouseWheelMoved(MouseWheelEvent e) {}

    public void mouseEntered(MouseEvent e) {}

    public void mouseExited(MouseEvent e) {}

    public void onMultiSelectStart() {}

    public void onMultiSelectStop() {}

    public void onMultiSelectAdd(ArrayList<MapNode> addedNodes) {}

    public void onMultiSelectRemove(ArrayList<MapNode> removedNodes) {}

    public void onMultiSelectChange(ArrayList<MapNode> nodeList) {}

    public void onMultiSelectOneTime(ArrayList<MapNode> oneTimeList) {}

    public void onMultiSelectCleared() {}




    //
    // setNode() - WARNING: Do not override this function in any class that extends BaseButton
    // Called exclusively by the ButtonManager..

    @Override
    public void setNode(ButtonNode buttonNode) {
        this.buttonNode = buttonNode;
        updateTooltip();
        // Swing reads the tooltip after the pointer rests on the button: bring the state and
        // the tooltip up to date first, whatever changed the model (menu, shortcut, settings, config)
        if (button != null) {
            button.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) { refreshState(); }
            });
        }
    }

    /** @return the on/off state this toggle shows, from its model; null for buttons that are not on/off toggles */
    public Boolean modelState() { return null; }

    /** Sets the model behind an on/off toggle; does nothing for other buttons. */
    public void setModelState(boolean on) {}

    // the dropdown's copy of the on/off switch, null when the button has none
    private JCheckBox toggleMirror;

    public JCheckBox getToggleMirror() { return toggleMirror; }

    /**
     * The button's on/off switch again, as the first item of its dropdown: clicking either
     * changes the model, and both show it, with the tooltip and the accent bar.
     */
    protected JCheckBox createToggleMirror(String localeKey) {
        JCheckBox mirror = new JCheckBox(getLocaleString(localeKey), Boolean.TRUE.equals(modelState()));
        mirror.setOpaque(false);
        mirror.addActionListener(e -> {
            setModelState(mirror.isSelected());
            refreshState();
            if (AutoDriveEditor.AutoDriveEditor.editorSplitPane != null) AutoDriveEditor.AutoDriveEditor.getMapPanel().repaint();
        });
        // a click on the button, a shortcut: the button's state changes, the switch follows
        button.addItemListener(e -> { if (mirror.isSelected() != button.isSelected()) mirror.setSelected(button.isSelected()); });
        toggleMirror = mirror;
        return mirror;
    }

    /** Shows the model's state: the button, its icon and its tooltip. */
    public void refreshState() {
        Boolean on = modelState();
        if (on != null && toggleMirror != null) toggleMirror.setSelected(on);
        if (on != null && button != null) {
            button.setSelected(on);
            if (button.getIcon() instanceof ScaleAnimIcon) ((ScaleAnimIcon) button.getIcon()).setSelected(on);
            button.repaint();
        }
        updateTooltip();
    }

    /** An on/off tooltip line from a locale text with {current} and {next}: "Name: On (click to turn off)". */
    protected static String onOffLine(String key, boolean on) {
        String current = getLocaleString(on ? "actionbar_tooltip_common_on" : "actionbar_tooltip_common_off");
        String next = getLocaleString(on ? "actionbar_tooltip_common_off" : "actionbar_tooltip_common_on").toLowerCase();
        return getLocaleString(key).replace("{current}", current).replace("{next}", next).replace("{status}", current);
    }

    @Override
    public void setEnabled(boolean enabled) { if (button != null) button.setEnabled(enabled); }

    @Override
    public void setSelected(boolean selected) {
        if (!buttonNode.buttonInterface.ignoreButtonDeselect()) {
            button.setSelected(selected);
            if (bDebugLogGUIInfo) LOG.info("## BaseButton.setSelected() ## setSelected: button {} ( {} )",buttonNode.buttonInterface.getButtonID(), selected);
        } else {
            if (bDebugLogGUIInfo) LOG.info("## BaseButton.setSelected() ## ignoring deselect for {}", buttonNode.buttonInterface.getButtonID());
        }
    }

    @Override
    public void setVisible(boolean visible) {
        if (button != null) button.setVisible(visible);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (button.isSelected()) {
            if (buttonNode.buttonInterface.ignoreButtonDeselect()) {
                if (bDebugLogGUIInfo) LOG.info("## BaseButton.actionPerformed() ## isSelected ignoring button");
            } else {
                buttonManager.makeCurrent(buttonNode);
                if (bDebugLogGUIInfo) LOG.info("## BaseButton.actionPerformed() ## setting {} as current", buttonManager.getCurrentButtonID());
            }
        } else {
            if (buttonManager.getCurrentButton() != null) {
                if (buttonNode.buttonInterface.ignoreButtonDeselect()) {
                    if (bDebugLogGUIInfo) LOG.info("## BaseButton.actionPerformed() ## {} ignoring deselect", buttonNode.buttonInterface.getButtonID());
                } else {
                    if (bDebugLogGUIInfo) LOG.info("## BaseButton.actionPerformed() ## {} triggered deselect all", buttonNode.buttonInterface.getButtonID());
                    buttonManager.deSelectAll();
                }
            } else {
                if (bDebugLogGUIInfo) LOG.info("## BaseButton.actionPerformed() ## getCurrentButton() is null (actual button  = {} )", buttonNode.buttonInterface.getButtonID());
            }
        }
    }

    //
    // Tooltip helper functions, implement the ToolTipBuilder interface
    // and override the buildToolTip() function to create a custom tooltip
    // for your button.
    //

    /** updateTooltip() - Automatically called by the ButtonManager when
     * a new button is added, <br><br>NOTE:<br>(1) You must implement the
     * ToolTipBuilder interface for this to work correctly.<br>
     * If you don't implement theToolTipBuilder interface, you will need
     * to manually set the tooltip text for your button.<br>
     * (2) Can be called at any time.
    **/
    public void updateTooltip() {
        String description = toolTipDescription();
        if (description == null) {
            button.putClientProperty(ToolToolTip.FACTORY, null);
            setTooltip(buildToolTip());
            return;
        }
        // one source: the name, the description the Help shows, the shortcut; nothing else
        String name = toolTipName(), shortcut = toolTipShortcutText(), alt = toolTipAltKey();
        setTooltip(name + "\n" + description + (shortcut.isEmpty() ? "" : "\n\n( Shortcut: " + shortcut + (alt != null ? " / " + alt : "") + " )"));
        button.putClientProperty(ToolToolTip.FACTORY, (java.util.function.Supplier<javax.swing.JToolTip>) () -> new ToolToolTip(name, description, shortcut, alt));
    }

    /**
     * The button's one description, shown by its tooltip and by the Help: a tool's Help "what"
     * sentence, or the action's {@code help_action_<ID>_what}; null for a button without one.
     */
    public String toolTipDescription() {
        AutoDriveEditor.GUI.Help.ToolGuides.Guide guide = AutoDriveEditor.GUI.Help.ToolGuides.forButton(getButtonID());
        if (guide != null) return getLocaleString(guide.whatKey);
        return getLocaleStringOrEnglish("help_action_" + getButtonID() + "_what");
    }

    /** The button's short name: {@code toolpanel_name_<ID>}, else its toolbar label. */
    public String toolTipName() {
        String own = getLocaleStringOrEnglish("toolpanel_name_" + getButtonID());
        if (own != null) return own;
        String bar = getLocaleStringOrEnglish("actionbar_label_" + getButtonID());
        return bar != null ? bar : getToolbarLabel();
    }

    /** The shortcut the tooltip shows, null for none. */
    protected ShortcutManager.ShortcutID toolTipShortcut() { return null; }

    /** The menu item whose accelerator is the button's shortcut when it has no keybind of its own; null for none. */
    protected javax.swing.JMenuItem toolTipMenuItem() { return null; }

    /** Another key that does the same as the shortcut, e.g. Backspace for Delete; null for none. */
    protected String toolTipAltKey() { return null; }

    private String toolTipShortcutText() {
        ShortcutManager.ShortcutID id = toolTipShortcut();
        Shortcut s = id == null ? null : ShortcutManager.getUserShortcutByID(id);
        if (s != null) return s.getShortcutString();
        // a menu accelerator is the shortcut too, read from the menu item itself
        javax.swing.JMenuItem item = toolTipMenuItem();
        return item == null ? "" : Shortcut.keyText(item.getAccelerator());
    }

    /** The tooltip of a button without a description of its own; buttons with one never use it. */
    @Override
    public String buildToolTip() { return toolTipName(); }

    /** The tooltip as plain text, before styling. */
    public String rawToolTip() { return rawTooltip; }

    /** setToolTip() - Manually set the tooltip, can be called anytime
     * @param tooltip - The tooltip text to set
     **/
    public void setTooltip(String tooltip) {
        rawTooltip = tooltip;
        // key names and mouse words get the same distinct style everywhere
        String shown = ControlText.toHtml(tooltip);
        button.setToolTipText(shown);
        button.getAccessibleContext().setAccessibleDescription(shown);
        updateLabel();
    }

    // widths of the label and shortcut columns of a labelled toolbar row, in pixels
    public static final int ROW_LABEL_WIDTH = 92;
    public static final int ROW_SHORTCUT_WIDTH = 40;
    // icon size in a labelled row, smaller so every row fits the map height
    private static final int ROW_ICON_SIZE = 18;

    /** showLabel() - Show the button as a labelled toolbar row: its short
     * label, and its shortcut greyed at the right edge. The row follows the
     * tooltip, so it changes with the keybinds. Hidden, the button shows
     * only its icon.
     **/
    public void showLabel(boolean shown) {
        labelShown = shown;
        // the selected tool gets an accent bar on its left, no fill (option A)
        button.putClientProperty("JButton.buttonType", "toolBarButton");
        button.putClientProperty("FlatLaf.style", "toolbar.selectedBackground: #00000000" + (shown ? "; font: -1" : ""));
        button.setBorder(new SelectionBarBorder(shown ? new Insets(1, 3, 1, 3) : new Insets(3, 3, 3, 3), SelectionBarBorder.Edge.LEFT));
        button.setHorizontalAlignment(shown ? SwingConstants.LEADING : SwingConstants.CENTER);
        button.setIconTextGap(6);
        Icon icon = button.getIcon();
        if (icon instanceof ScaledIcon) icon = ((ScaledIcon) icon).getIcon();
        if (shown && icon != null) icon = new ScaledIcon(icon, ROW_ICON_SIZE);
        button.setIcon(icon);
        updateLabel();
    }

    /** showBarLabel() - Show the button as a flat action bar button, with its short label
     * right of the icon when shown, from the locale key actionbar_label_[buttonID]. The
     * "Aa" toggle shows and hides these labels together with the toolbar rows.
     **/
    public void showBarLabel(boolean shown) {
        showBarLabel(button, shown ? getLocaleStringOrEnglish("actionbar_label_" + getButtonID()) : null);
    }

    /**
     * A flat action bar button: no frame at rest, FlatLaf's toolbar hover and pressed
     * backgrounds, and a soft accent background when a toggle is on. With a label, the
     * label sits right of the icon in the font of the labelled toolbar rows.
     */
    public static void showBarLabel(AbstractButton button, String label) {
        button.putClientProperty("JButton.buttonType", "toolBarButton");
        button.setText(label);
        button.setVerticalTextPosition(SwingConstants.CENTER);
        button.setHorizontalTextPosition(SwingConstants.TRAILING);
        button.setIconTextGap(2);
        // a toggle that is on gets an accent bar under it, no fill (option A)
        button.setBorder(new SelectionBarBorder(label != null ? new Insets(2, 2, 1, 3) : new Insets(2, 3, 1, 3), SelectionBarBorder.Edge.BOTTOM));
        button.putClientProperty("FlatLaf.style", "toolbar.selectedBackground: #00000000" + (label != null ? "; font: -1" : ""));
    }

    /** The short label of the button, from the locale key toolbar_label_[buttonID],
     * or toolbar_label_simplified_[buttonID] while the legacy alignment tools are hidden. */
    public String getToolbarLabel() {
        if (!bLegacyAlignmentTools) {
            String simplified = getLocaleStringOrEnglish("toolbar_label_simplified_" + getButtonID());
            if (simplified != null) return simplified;
        }
        String label = getLocaleStringOrEnglish("toolbar_label_" + getButtonID());
        return label != null ? label : ToolbarLabel.fromTooltip(rawTooltip).getTitle();
    }

    /** The shortcut as a labelled row shows it: short, and with its place when the key is shared. */
    /** @return the button's shortcut as written in its tooltip, e.g. "Shift + L"; empty when it has none */
    public String getShortcutKey() {
        return ToolbarLabel.fromTooltip(rawTooltip).getShortcut();
    }

    public String getRowShortcut() {
        return ToolbarLabel.compactShortcut(ToolbarLabel.fromTooltip(rawTooltip).getShortcut());
    }

    private void updateLabel() {
        if (labelShown == null) return;
        if (!labelShown) {
            button.setText(null);
            return;
        }
        Color grey = UIManager.getColor("Label.disabledForeground");
        String greyHex = String.format("#%02x%02x%02x", grey.getRed(), grey.getGreen(), grey.getBlue());
        button.setText(ToolbarLabel.toRowHtml(getToolbarLabel(), getRowShortcut(), ROW_LABEL_WIDTH, ROW_SHORTCUT_WIDTH, greyHex));
    }

    public void setToolTipStale() {
        updateTooltip();
    }

    public String getShortcutText(ShortcutManager.ShortcutID shortcutID, String text) {
        Shortcut s = ShortcutManager.getUserShortcutByID(shortcutID);
        if (s != null) {
            return "<html>" + text + "<br> ( Shortcut: <b>" + s.getShortcutString() + " )</b</html>";
        } else {
            return text;
        }
    }

    public AbstractButton getButton() { return this.button; }

    /** getButtonNode() - Get the button node for this button
     * @return ButtonNode - The button node for this button
     * @see ButtonNode
     */
    public ButtonNode getButtonNode() { return this.buttonNode; }

    /** getToolTip() - Get the current buttons tooltip text
     * @return String - The current tooltip text
     **/
    public String getToolTip() { return button.getToolTipText(); }

    /** forceShowToolTip() - Force the tooltip to show for any component
     * @param component - The component to show the tooltip for
     **/
    public void forceShowToolTip(JComponent component) {
        ToolTipManager.sharedInstance().mouseMoved(
                new MouseEvent(component, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0,
                        0, 0, 0, false));
    }

    /**
     * Draws an arrow between two points, all the node locations must be
     * screen space co-ordinates
     *
     * @param g Graphics context the line will be drawn to
     * @param startNode Start point of the connection arrow
     * @param targetNode End point of the connection arrow
     * @param dualConnection Should it be drawn as a dual connection
     */
    public static void drawArrowBetween(Graphics g, Point2D startNode, Point2D targetNode, boolean dualConnection, Color colour) {

        Graphics2D gTrans = (Graphics2D) g.create();
        gTrans.setColor(colour);
        Polygon p = new Polygon();

        double startX = startNode.getX();
        double startY = startNode.getY();
        double targetX = targetNode.getX();
        double targetY = targetNode.getY();

        // the line runs between the node edges
        double angleRad = Math.atan2(startY - targetY, startX - targetX);
        double distCos = nodeSizeScaledHalf * Math.cos(angleRad);
        double distSin = nodeSizeScaledHalf * Math.sin(angleRad);
        gTrans.drawLine((int) (startX - distCos), (int) (startY - distSin), (int) (targetX + distCos), (int) (targetY + distSin));

        // same arrowheads as the map (ConnectionDrawThread), so the preview matches the result
        double arrowLength = NodeScreenSize.arrowBase(nodeSize, zoomLevel) * 0.7;
        if (ArrowHead.arrowVisible(nodeSizeScaled)) {
            if (bCentredArrows) {
                // centred style: dual links carry no arrowhead
                if (!dualConnection) drawArrowHead(gTrans, p, ArrowHead.centred(startX, startY, targetX, targetY, nodeSizeScaledHalf, arrowLength, false));
                gTrans.dispose();
                return;
            }
            drawArrowHead(gTrans, p, ArrowHead.compute(startX, startY, targetX, targetY, nodeSizeScaledHalf, arrowLength, dualConnection));
            if (dualConnection) {
                drawArrowHead(gTrans, p, ArrowHead.compute(targetX, targetY, startX, startY, nodeSizeScaledHalf, arrowLength, true));
            }
        }
        gTrans.dispose();
    }

    private static void drawArrowHead(Graphics2D g, Polygon p, double[] arrow) {
        if (arrow == null) return;
        if (bFilledArrows) {
            p.addPoint((int) arrow[0], (int) arrow[1]);
            p.addPoint((int) arrow[2], (int) arrow[3]);
            p.addPoint((int) arrow[4], (int) arrow[5]);
            g.fillPolygon(p);
            p.reset();
        } else {
            g.drawLine((int) arrow[0], (int) arrow[1], (int) arrow[2], (int) arrow[3]);
            g.drawLine((int) arrow[0], (int) arrow[1], (int) arrow[4], (int) arrow[5]);
        }
    }

    /** Colour of a link leading into endNode (into both nodes for a two-way link), see ConnectionDrawThread. */
    public static Color getConnectionColour(MapNode startNode, MapNode endNode, Connection.ConnectionType type) {
        if (type == Connection.ConnectionType.DUAL) return ConnectionDrawThread.dualColour(startNode.getFlag(), endNode.getFlag());
        return type.getColor(endNode);
    }
}
