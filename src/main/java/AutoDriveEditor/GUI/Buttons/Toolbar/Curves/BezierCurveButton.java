package AutoDriveEditor.GUI.Buttons.Toolbar.Curves;

import AutoDriveEditor.Classes.Interfaces.WidgetInterface;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.UI_Components.ScaleAnimIcon;
import AutoDriveEditor.Classes.Widgets.CurveWidget;
import AutoDriveEditor.Classes.Curves.BezierCurve;
import AutoDriveEditor.Classes.Interfaces.CurveInterface;
import AutoDriveEditor.Classes.Snapping.MapNodeSnapping;
import AutoDriveEditor.Classes.Snapping.NodeSnapper;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.MapNode;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Classes.Curves.ArcSpline.CURVE_TYPE_ARCSPLINE;
import static AutoDriveEditor.Classes.Curves.BezierCurve.CURVE_TYPE_BEZIER;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapPanel.getNodeAtScreenPosition;
import static AutoDriveEditor.GUI.MapPanel.screenPosToWorldPos;
import static AutoDriveEditor.GUI.MapPanel.worldPosToScreenPos;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogCurveInfoMenu.bDebugLogCurveInfo;
import static AutoDriveEditor.GUI.TextPanel.showInTextArea;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.IconManager.*;
import static AutoDriveEditor.Managers.RenderManager.PRIORITY_HIGH;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.BEZIER_CURVE_SHORTCUT;
import static AutoDriveEditor.Managers.ShortcutManager.getUserShortcutByID;
import static AutoDriveEditor.Managers.ShortcutManager.registerShortcut;
import static AutoDriveEditor.RoadNetwork.MapNode.NODE_FLAG_REGULAR;
import static AutoDriveEditor.RoadNetwork.MapNode.createNewNetworkNode;

public final class BezierCurveButton extends BaseButton {

    private MapNode curveStartNode;
    private final Point2D selectEnd = new Point2D.Double();
    private boolean showConnectingLine = false;
    // where a Ctrl + click off the nodes would create the end node, shown while Ctrl is held
    private AddNodeBaseButton.Placement newEndPlacement;

    private WidgetInterface curveWidget;

    @Override
    public String getButtonID() { return "BezierCurveButton"; }

    @Override
    public String getButtonAction() { return "ActionButton"; }

    @Override
    public String getButtonPanel() { return "Curves"; }

    @Override
    public String getInfoText() { return getLocaleString("toolbar_nodes_curve_bezier_infotext"); }

    @Override
    public javax.swing.JComponent createToolOptions() { return new AutoDriveEditor.GUI.ToolPanel.SpacingSlider(); }

    @Override
    public void onButtonDeselect() {
        super.onButtonDeselect();
        cancelSelection();
    }

    public BezierCurveButton(JPanel panel) {
        ScaleAnimIcon animCubicCurveIcon = createScaleAnimIcon(BUTTON_BEZIER_CURVE_ICON, false);
        button = createAnimToggleButton(animCubicCurveIcon, panel, null, null,  false, false, this);
        setRenderPriority(PRIORITY_HIGH);

        // Setup Keyboard Shortcuts
        Shortcut moveShortcut = getUserShortcutByID(BEZIER_CURVE_SHORTCUT);
        if (moveShortcut != null) {
            Action moveButtonAction = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (button.isEnabled() && !button.isSelected()) {
                        buttonManager.makeCurrent(buttonNode);
                    } else {
                        buttonManager.deSelectAll();
                    }
                }
            };
            registerShortcut(this, moveShortcut, moveButtonAction, getMapPanel());
        }
    }

    public void mouseReleased(MouseEvent e) {
        if (e.getButton() == MouseEvent.BUTTON1) {
            MapNode selected = getNodeAtScreenPosition(e.getX(), e.getY());
            if (selected == null && curveStartNode != null && e.isControlDown()) {
                endAtNewNode(e);
            } else if (selected != null && !selected.isControlNode()) {
                if (curveStartNode == null) {
                    curveStartNode = selected;
                    selectEnd.setLocation(selected.getScreenPosition2D());
                    showInTextArea(getLocaleString("toolbar_curves_select_end"), true, false);
                    showConnectingLine = true;
                } else if (selected == curveStartNode) {
                    curveStartNode = null;
                    showInTextArea(getLocaleString("toolbar_curves_canceled"), true, false);
                    showConnectingLine = false;
                } else {
                    showInTextArea(getLocaleString("toolbar_curves_preview"), true, false);
                    if (bDebugLogCurveInfo) LOG.info("Creating Bezier Curve Preview {} -> {}", curveStartNode, selected);
                    // the mouse position tells which side of the chord the default handles bow towards
                    Point2D mouseWorld = screenPosToWorldPos(e.getX(), e.getY());
                    curveManager.addActiveCurve(this.getButtonID(), CURVE_TYPE_BEZIER, CurveWidget.class, curveStartNode, selected, mouseWorld);
                    curveStartNode = null;
                    showConnectingLine = false;
                }
                getMapPanel().repaint();
            }
        } else if (e.getButton() == MouseEvent.BUTTON3) {
            if (curveStartNode != null) {
                showInTextArea(getLocaleString("toolbar_curves_canceled"), true, false);
                cancelSelection();
            }
        }
    }

    /**
     * Ctrl + click off the nodes: creates the end node at the pointer (grid and node snapping as for
     * a new node, height from the heightmap) and opens the curve preview as a click on an end node
     * would. Cancelling the curve removes the node again; applying it keeps the node in the same
     * undo step as the curve.
     */
    private void endAtNewNode(MouseEvent e) {
        AddNodeBaseButton.Placement placement = AddNodeBaseButton.placeNewNode(e.getX(), e.getY(), e.isAltDown(), e.isShiftDown());
        MapNode snappedNode = (placement.snap != null && placement.snap.kind == NodeSnapper.Kind.NODE) ? placement.snap.target : null;
        if (snappedNode != null && snappedNode != curveStartNode && !snappedNode.isControlNode()) {
            // snapped onto an existing node: end there rather than stack a new node on it
            Point2D mouseWorld = screenPosToWorldPos(e.getX(), e.getY());
            showInTextArea(getLocaleString("toolbar_curves_preview"), true, false);
            curveManager.addActiveCurve(this.getButtonID(), CURVE_TYPE_BEZIER, CurveWidget.class, curveStartNode, snappedNode, mouseWorld);
            cancelSelection();
            return;
        }
        MapNode endNode = createNewNetworkNode(placement.world.getX(), placement.height(), placement.world.getY(), NODE_FLAG_REGULAR, false);
        showInTextArea(getLocaleString("toolbar_curves_preview"), true, false);
        if (bDebugLogCurveInfo) LOG.info("Creating Bezier Curve Preview {} -> new end node {}", curveStartNode, endNode);
        Point2D mouseWorld = screenPosToWorldPos(e.getX(), e.getY());
        CurveInterface curve = curveManager.addActiveCurve(this.getButtonID(), CURVE_TYPE_BEZIER, CurveWidget.class, curveStartNode, endNode, mouseWorld);
        if (curve instanceof BezierCurve) {
            ((BezierCurve) curve).setEndNodeCreatedForCurve();
        } else {
            // no preview: no orphan node either
            RoadMap.removeMapNode(endNode);
        }
        cancelSelection();
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        if (showConnectingLine) {
            MapNode endNode = getNodeAtScreenPosition(e.getX(), e.getY());
            newEndPlacement = null;
            if (endNode != null) {
                Point2D nodePose = worldPosToScreenPos(endNode.x, endNode.z);
                selectEnd.setLocation(nodePose);
            } else {
                // keeps the node snapping's acquisition going, so a Ctrl + click can snap
                AddNodeBaseButton.Placement placement = AddNodeBaseButton.placeNewNode(e.getX(), e.getY(), e.isAltDown(), e.isShiftDown());
                if (e.isControlDown()) {
                    newEndPlacement = placement;
                    selectEnd.setLocation(worldPosToScreenPos(placement.world.getX(), placement.world.getY()));
                } else {
                    selectEnd.setLocation(e.getX(), e.getY());
                }
            }
            getMapPanel().repaint();
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (showConnectingLine) {
            selectEnd.setLocation(e.getX(), e.getY());
            getMapPanel().repaint();
        }
    }

    /** True while the curve has its start node picked and waits for the end node. */
    public boolean isStartNodePicked() { return curveStartNode != null; }

    private void cancelSelection() {
        curveStartNode = null;
        showConnectingLine = false;
        newEndPlacement = null;
        MapNodeSnapping.endGesture();
        getMapPanel().repaint();
    }

    @Override
    public void drawToScreen(Graphics g) {
        // draw the initial connection arrow
        if (showConnectingLine) {
            Point2D startNodePos = worldPosToScreenPos(curveStartNode.x, curveStartNode.z);
            drawArrowBetween(g, startNodePos, selectEnd, false, Color.WHITE);
            if (newEndPlacement != null) MapNodeSnapping.drawGuides(g, newEndPlacement.snap);
        }
    }

    @Override
    public String buildToolTip() {
        Shortcut s = ShortcutManager.getUserShortcutByID(BEZIER_CURVE_SHORTCUT);
        if (s != null) {
            return getLocaleString("toolbar_nodes_curve_bezier_tooltip") + "\n\n( Shortcut: " + s.getShortcutString() + " )";
        } else {
            return getLocaleString("toolbar_nodes_curve_bezier_tooltip");
        }
    }
}
