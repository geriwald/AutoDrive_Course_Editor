package AutoDriveEditor.GUI.Buttons;

import AutoDriveEditor.GUI.NodeScreenSize;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.KeyBinds.ShortcutGroup;
import AutoDriveEditor.Classes.UI_Components.ScaledIcon;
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
import static AutoDriveEditor.Locale.LocaleManager.getLocaleStringOrEnglish;
import static AutoDriveEditor.Classes.Util_Classes.MathUtils.normalizeAngle;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogGUIInfoMenu.bDebugLogGUIInfo;
import static AutoDriveEditor.GUI.TextPanel.showInTextArea;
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
    }

    @Override
    public void setEnabled(boolean enabled) { if (button != null) button.setEnabled(enabled); }

    @Override
    public void setSelected(boolean selected) {
        if (!buttonNode.buttonInterface.ignoreButtonDeselect()) {
            button.setSelected(selected);
            if (selected) showInTextArea(buttonNode.buttonInterface.getInfoText(), true, false);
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
        setTooltip(buildToolTip());
    }

    /** setToolTip() - Manually set the tooltip, can be called anytime
     * @param tooltip - The tooltip text to set
     **/
    public void setTooltip(String tooltip) {
        rawTooltip = tooltip;
        String shown = withShortcutCycle(tooltip);
        button.setToolTipText(shown);
        button.getAccessibleContext().setAccessibleDescription(shown);
        updateLabel();
    }

    /** Position (from 1) and size of the cycle this button's shared shortcut runs through, or null. */
    private int[] shortcutCycle() {
        if (!(this instanceof ShortcutGroup.ShortcutGroups)) return null;
        ShortcutGroup group = ((ShortcutGroup.ShortcutGroups) this).getGroup();
        if (group == null || group.getButtonNodeList().getSize() < 2) return null;
        int position = 0;
        for (BaseButton member : group.getButtonNodeList()) {
            position++;
            if (member == this) return new int[]{position, group.getButtonNodeList().getSize()};
        }
        return null;
    }

    // A shared shortcut cycles through its group: the tooltip says how.
    private String withShortcutCycle(String tooltip) {
        String key = ToolbarLabel.fromTooltip(tooltip).getShortcut();
        if (shortcutCycle() == null || key.isEmpty()) return tooltip;
        List<String> tools = new ArrayList<>();
        for (BaseButton member : ((ShortcutGroup.ShortcutGroups) this).getGroup().getButtonNodeList()) tools.add(member.getToolbarLabel());
        String hint = getLocaleStringOrEnglish("toolbar_shortcut_cycle_tooltip")
                .replace("{key}", key)
                .replace("{tools}", String.join(" \u2192 ", tools))
                .replace("{first}", tools.get(0));
        String body = tooltip.regionMatches(true, 0, "<html>", 0, 6)
                ? tooltip.substring(6).replaceAll("(?i)</html>\\s*$", "")
                : tooltip.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
        return "<html>" + body + "<hr>" + hint + "</html>";
    }

    // widths of the label and shortcut columns of a labelled toolbar row, in pixels
    public static final int ROW_LABEL_WIDTH = 84;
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
        button.putClientProperty("JButton.buttonType", shown ? "toolBarButton" : null);
        button.putClientProperty("FlatLaf.style", shown ? "font: -1" : null);
        button.setMargin(shown ? new Insets(0, 3, 0, 3) : new Insets(2, 2, 2, 2));
        button.setHorizontalAlignment(shown ? SwingConstants.LEADING : SwingConstants.CENTER);
        button.setIconTextGap(6);
        Icon icon = button.getIcon();
        if (icon instanceof ScaledIcon) icon = ((ScaledIcon) icon).getIcon();
        button.setIcon(shown && icon != null ? new ScaledIcon(icon, ROW_ICON_SIZE) : icon);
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
        // FlatLaf ignores a margin set in the style property
        button.setMargin(label != null ? new Insets(2, 2, 2, 3) : new Insets(2, 3, 2, 3));
        button.putClientProperty("FlatLaf.style", "toolbar.selectedBackground: " + selectedBarBackground()
                + (label != null ? "; font: -1" : ""));
    }

    // a light tint of the accent colour, so a toggle that is on reads at a glance
    private static String selectedBarBackground() {
        Color accent = UIManager.getColor("Component.accentColor");
        Color base = UIManager.getColor("Panel.background");
        if (accent == null || base == null) return "#cfe0f5";
        float t = 0.28f;
        return String.format("#%02x%02x%02x",
                Math.round(base.getRed() + (accent.getRed() - base.getRed()) * t),
                Math.round(base.getGreen() + (accent.getGreen() - base.getGreen()) * t),
                Math.round(base.getBlue() + (accent.getBlue() - base.getBlue()) * t));
    }

    /** The short label of the button, from the locale key toolbar_label_[buttonID],
     * or toolbar_label_simplified_[buttonID] when the simplified alignment tools are on. */
    public String getToolbarLabel() {
        if (bSimplifiedAlignment) {
            String simplified = getLocaleStringOrEnglish("toolbar_label_simplified_" + getButtonID());
            if (simplified != null) return simplified;
        }
        String label = getLocaleStringOrEnglish("toolbar_label_" + getButtonID());
        return label != null ? label : ToolbarLabel.fromTooltip(rawTooltip).getTitle();
    }

    /** The shortcut as a labelled row shows it: short, and with its place when the key is shared. */
    public String getRowShortcut() {
        String key = ToolbarLabel.compactShortcut(ToolbarLabel.fromTooltip(rawTooltip).getShortcut());
        int[] cycle = shortcutCycle();
        return cycle == null || key.isEmpty() ? key : ToolbarLabel.cycleShortcut(key, cycle[0], cycle[1]);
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
        Polygon p = new Polygon();

        double startX = startNode.getX();
        double startY = startNode.getY();
        double targetX = targetNode.getX();
        double targetY = targetNode.getY();

        double angleRad = Math.atan2(startY - targetY, startX - targetX);

        // calculate where to start the line based around the circumference of the node

        double distCos = (nodeSizeScaledHalf) * Math.cos(angleRad);
        double distSin = (nodeSizeScaledHalf) * Math.sin(angleRad);

        double lineStartX = startX - distCos;
        double lineStartY = startY - distSin;

        // calculate where to finish the line based around the circumference of the node

        double lineEndX = targetX + distCos;
        double lineEndY = targetY + distSin;

        double maxDistance = Math.sqrt(Math.pow((targetX - startX), 2) + Math.pow((targetY - startY), 2));

        //set the transparency level
        //float tr = (hidden) ? hiddenNodesTransparencyLevel:  1f;
        //gTrans.setComposite(AlphaComposite.SrcOver.derive(tr));
        gTrans.setColor(colour);

        if (nodeSizeScaled >= 2.0) {

            double lineLength = maxDistance - nodeSizeScaled;
            int diff = 0;

            // arrow size adjustment code

            if (dualConnection) {
                if (lineLength <= (nodeSizeScaled * 2)) {
                    diff =(int) ((nodeSizeScaled * 2) - lineLength) / 2;
                }
            } else {
                if (lineLength <= nodeSizeScaled) {
                    diff = (int) (nodeSizeScaled - lineLength);
                }
            }
            double adjustedArrowLength = (NodeScreenSize.arrowBase(nodeSize, zoomLevel) * 0.7) - (diff / 1.15);

            // Calculate where the center of the edge closest to the start point is
            double targetPolygonCenterX = targetX + (Math.cos(angleRad) * (adjustedArrowLength));
            double targetPolygonCenterY = targetY + (Math.sin(angleRad) * (adjustedArrowLength));

            double arrowLeft = normalizeAngle(angleRad + Math.toRadians(-20));
            double arrowLeftX = targetX + (Math.cos(arrowLeft) * adjustedArrowLength);
            double arrowLeftY = targetY + (Math.sin(arrowLeft) * adjustedArrowLength);

            double arrowRight = normalizeAngle(angleRad + Math.toRadians(20));
            double arrowRightX = targetX + (Math.cos(arrowRight) * adjustedArrowLength);
            double arrowRightY = targetY + (Math.sin(arrowRight) * adjustedArrowLength);

            if (maxDistance >= nodeSizeScaled) {
                if (bFilledArrows) {
                    // filled arrows look better, but have a performance impact on the draw times
                    p.addPoint((int) lineEndX, (int) lineEndY);
                    p.addPoint((int) arrowLeftX, (int) arrowLeftY);
                    p.addPoint((int) arrowRightX, (int) arrowRightY);
                    gTrans.fillPolygon(p);
                    p.reset();
                } else {
                    gTrans.drawLine((int) lineStartX, (int) lineStartY, (int) lineEndX, (int) (lineEndY));
                    gTrans.drawLine((int) lineEndX, (int) lineEndY, (int) arrowLeftX, (int) arrowLeftY);
                    gTrans.drawLine((int) lineEndX, (int) lineEndY, (int) arrowRightX, (int) arrowRightY);
                }


                if (dualConnection) {
                    angleRad = normalizeAngle(angleRad+Math.PI);


                    arrowLeft = normalizeAngle(angleRad + Math.toRadians(-20));
                    arrowLeftX = startX + (Math.cos(arrowLeft) * adjustedArrowLength);
                    arrowLeftY = startY + (Math.sin(arrowLeft) * adjustedArrowLength);

                    arrowRight = normalizeAngle(angleRad + Math.toRadians(20));
                    arrowRightX = startX + (Math.cos(arrowRight) * adjustedArrowLength);
                    arrowRightY = startY + (Math.sin(arrowRight) * adjustedArrowLength);

                    if (bFilledArrows) {
                        // filled arrows look better, but have a performance impact on the draw times
                        p.addPoint((int) lineStartX, (int) lineStartY);
                        p.addPoint((int) arrowLeftX, (int) arrowLeftY);
                        p.addPoint((int) arrowRightX, (int) arrowRightY);
                        gTrans.fillPolygon(p);
                        p.reset();
                    } else {
                        gTrans.drawLine((int) lineStartX, (int) lineStartY, (int) lineEndX, (int) (lineEndY));
                        gTrans.drawLine((int) lineEndX, (int) lineEndY, (int) arrowLeftX, (int) arrowLeftY);
                        gTrans.drawLine((int) lineEndX, (int) lineEndY, (int) arrowRightX, (int) arrowRightY);
                    }
                }

                if (dualConnection) {
                    double startPolygonCenterX = startX + (Math.cos(angleRad) * adjustedArrowLength);
                    double startPolygonCenterY = startY + (Math.sin(angleRad) * adjustedArrowLength);
                    gTrans.drawLine((int) startPolygonCenterX, (int) startPolygonCenterY, (int) targetPolygonCenterX, (int) targetPolygonCenterY);
                } else {
                    gTrans.drawLine((int) lineStartX, (int) lineStartY, (int) targetPolygonCenterX, (int) targetPolygonCenterY);

                }
            }
        } else {
            // small zoomLevel's don't draw the actual Nodes, draw from the start to the end of
            // the node position, no visible gaps are seen between the node points.
            gTrans.drawLine((int) lineStartX, (int) lineStartY, (int) lineEndX, (int) (lineEndY));
        }
    }

    public static Color getConnectionColour(MapNode startNode, MapNode endNode, Connection.ConnectionType type) {
        Color colour;
        if (type == Connection.ConnectionType.DUAL) {
            if (startNode.getFlag() == NODE_FLAG_SUBPRIO || endNode.getFlag() == NODE_FLAG_SUBPRIO) {
                colour = colourConnectDualSubprio;
            } else {
                colour = colourConnectDual;
            }
        } else if (type == Connection.ConnectionType.REVERSE || type == Connection.ConnectionType.CROSSED_REVERSE) {
            if (startNode.getFlag() == NODE_FLAG_REGULAR) {
                colour = colourConnectReverse;
            } else {
                colour = colourConnectReverseSubprio;
            }
        } else if (type == Connection.ConnectionType.REGULAR || type == Connection.ConnectionType.CROSSED_REGULAR || type == Connection.ConnectionType.SUBPRIO) {
            if (startNode.getFlag() == NODE_FLAG_REGULAR) {
                colour = colourConnectRegular;
            } else {
                colour = colourConnectSubprio;
            }
        } else {
            colour = Color.WHITE;
        }
        return colour;
    }
}
