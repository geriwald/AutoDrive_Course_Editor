package AutoDriveEditor.Managers;

import AutoDriveEditor.Classes.Snapping.MapNodeSnapping;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ManoeuvreButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;
import AutoDriveEditor.GUI.MergeFeedback;
import AutoDriveEditor.GameControls.AdeGameGraph;
import AutoDriveEditor.GameControls.GameMouseButton;
import AutoDriveEditor.GameControls.NodeDragController;
import AutoDriveEditor.RoadNetwork.MapNode;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.TextPanel.showInTextArea;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.XMLConfig.AutoSave.resumeAutoSaving;
import static AutoDriveEditor.XMLConfig.AutoSave.suspendAutoSaving;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.Managers.MultiSelectManager.*;

/**
 * The single control model (docs/mouse-controls.md): a right drag on a node moves it, or the
 * selection it belongs to, in every tool; a right click or Esc first cancels what the tool has in
 * progress, then returns to the Select tool, the default tool.
 */
public class NodeDragMover extends RenderManager.Drawable {

    // a press that moves less than this, in pixels, is a click and not a drag
    private static final int DRAG_THRESHOLD = 3;

    private final AdeGameGraph graph = new AdeGameGraph();
    private final NodeDragController<MapNode> controller = new NodeDragController<>(graph);
    private Point pressPoint;
    // a press captured to move a node, see captureMovePress()
    private MouseEvent capturedPress;
    private boolean dragging;
    // a single node dropped on another merges into it (DragMerge); Alt keeps it free
    private MapNode draggedNode, mergeTarget;
    private String mergeRefusalKey;

    public NodeDragMover() {
        LOG.info("  Initializing NodeDragMover");
        setRenderPriority(RenderManager.PRIORITY_HIGH);
    }

    /** The Select tool is the default tool. */
    public static void updateToolbar() {
        if (DefaultToolRules.selectWhenNoTool(buttonManager.getCurrentButton() == null)) buttonManager.selectDefaultTool();
    }

    /**
     * Call on the right press, before the tools see it: they cancel their work on the press or the release.
     *
     * @return true when the click finds nothing to cancel, so the Select tool must take over after it
     */
    public boolean rightClickReturnsToSelect(MouseEvent e) {
        if (e.getButton() != MouseEvent.BUTTON3 || buttonManager == null) return false;
        ButtonManager.ButtonInterface tool = buttonManager.getCurrentButton();
        return DefaultToolRules.rightClickReturnsToSelect(tool instanceof MultiSelectButton, somethingToCancel(tool));
    }

    private static boolean somethingToCancel(ButtonManager.ButtonInterface tool) {
        // tools that keep their selection on a right click (Cut, Flip, display filters) have nothing to cancel
        boolean clearsSelection = tool != null && tool.useMultiSelection() && !tool.ignoreDeselect();
        return DefaultToolRules.somethingToCancel(
                LinkButton.hasWorkInProgress() || ManoeuvreButton.hasWorkInProgress(),
                curveManager != null && curveManager.isCurvePreviewCreated(),
                isMultiSelectDragging,
                clearsSelection,
                !multiSelectList.isEmpty());
    }

    /**
     * Esc: cancels what the tool has in progress (the Link tool's ladder, a selection that is the
     * tool's input), else returns to the Select tool; in the Select tool it clears the selection.
     * @return true when it did something
     */
    public static boolean escape() {
        if (buttonManager == null) return false;
        if (AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeformPathButton.cancelDrag()) return true;
        ButtonManager.ButtonInterface tool = buttonManager.getCurrentButton();
        if (AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SelectionTools.cancelReference()) return true;
        if (tool instanceof LinkButton && LinkButton.escape()) return true;
        if (tool instanceof ManoeuvreButton && ManoeuvreButton.escape()) return true;
        boolean clearsSelection = tool != null && tool.useMultiSelection() && !tool.ignoreDeselect();
        if (!multiSelectList.isEmpty() && (clearsSelection || tool instanceof MultiSelectButton)) {
            clearMultiSelection();
            if (editorSplitPane != null) getMapPanel().repaint();
            return true;
        }
        if (!(tool instanceof MultiSelectButton)) {
            buttonManager.selectDefaultTool();
            return true;
        }
        return false;
    }

    /** Nodes move with a right drag in every tool. */
    private boolean canMoveNodes() {
        return roadMap != null && buttonManager != null;
    }

    /**
     * Takes a right press on a node before the pan and the tools see it. A release without a
     * drag hands it back as a click.
     *
     * @return true when the press is captured; the caller must not pass it on
     */
    public boolean captureMovePress(MouseEvent e) {
        if (capturedPress != null) return true; // another button during the drag: ignore it
        if (!canMoveNodes()) return false;
        GameMouseButton button = GameMouseButton.fromAwt(e.getButton());
        if (button == null || !controller.mousePressed(button, nodeAt(e))) return false;
        capturedPress = e;
        draggedNode = nodeAt(e);
        pressPoint = e.getPoint();
        dragging = false;
        return true;
    }

    /** The node a drop now would merge the dragged node into, or null. */
    public MapNode getMergeTarget() { return mergeTarget; }

    /** Why the drop on {@link #getMergeTarget()} cannot merge, a locale key, or null when it can. */
    public String getMergeRefusalKey() { return mergeRefusalKey; }

    public boolean isCapturing() { return capturedPress != null; }

    /** @return true when the event comes from the button that was captured */
    public boolean isCapturedButton(MouseEvent e) { return capturedPress != null && e.getButton() == capturedPress.getButton(); }

    public void capturedMouseDragged(MouseEvent e) {
        if (capturedPress == null) return;
        if (!dragging && pressPoint.distance(e.getPoint()) < DRAG_THRESHOLD) return;
        dragging = true;
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        // Alt places freely, Shift keeps the height, Ctrl locks the move to one axis
        graph.setNodeSnapBypass(e.isAltDown());
        graph.setAxisLock(e.isControlDown());
        controller.mouseDragged(e.isShiftDown(), world.getX(), world.getY());
        mergeTarget = e.isAltDown() || !graph.movesOneNode() ? null
                : DragMerge.targetNear(AutoDriveEditor.RoadNetwork.RoadMap.networkNodesList, draggedNode, e.getX(), e.getY());
        mergeRefusalKey = mergeTarget == null ? null : DragMerge.refusalKey(draggedNode, mergeTarget);
    }

    /**
     * Ends the capture.
     *
     * @return the captured press when the gesture was a click, so the caller can deliver it
     *         as usual before this release; null after a node move
     */
    public MouseEvent releaseCapture(MouseEvent e) {
        MouseEvent press = capturedPress;
        capturedPress = null;
        pressPoint = null;
        if (press == null) return null;
        MapNode dragged = draggedNode, target = mergeTarget;
        String refusal = mergeRefusalKey;
        draggedNode = mergeTarget = null;
        mergeRefusalKey = null;
        double[] start = null;
        if (dragging && target != null && controller.isMoving()) {
            // the drop merges, or is refused: either way the move itself is not recorded
            start = graph.grabbedStart();
            graph.restoreStart();
        }
        boolean moved = controller.mouseReleased(GameMouseButton.fromAwt(e.getButton()));
        dragging = false;
        if (start != null) {
            dropOn(dragged, start, target, refusal);
            getMapPanel().repaint();
            return null;
        }
        if (moved) {
            getMapPanel().repaint();
            return null;
        }
        MapNodeSnapping.endGesture();
        return press;
    }

    private static void dropOn(MapNode dragged, double[] start, MapNode target, String refusalKey) {
        if (refusalKey != null) {
            showInTextArea(getLocaleString(refusalKey + "_text"), true, false);
            return;
        }
        suspendAutoSaving();
        DragMerge.Change change = DragMerge.merge(AutoDriveEditor.RoadNetwork.RoadMap.networkNodesList, dragged, start, target);
        changeManager.addChangeable(change);
        resumeAutoSaving();
        LOG.info("Dropped node {} on node {}: merged", dragged.id, change.getKeeper().id);
        showInTextArea(getLocaleString("drag_merge_done").replace("{id}", String.valueOf(change.getKeeper().id)), true, false);
    }

    private static MapNode nodeAt(MouseEvent e) {
        MapNode node = getNodeAtScreenPosition(e.getX(), e.getY());
        return (node != null && node.isMapNode() && node.isSelectable()) ? node : null;
    }

    /** The node snapping guides of a move under way, and the node a drop would merge into. */
    @Override
    public void drawToScreen(Graphics g) {
        if (!controller.isMoving()) return;
        MapNodeSnapping.drawGuides(g, graph.getNodeSnap());
        if (mergeTarget != null) {
            String text = getLocaleString(mergeRefusalKey != null ? mergeRefusalKey : "drag_merge_label");
            MergeFeedback.draw((Graphics2D) g, mergeTarget, text, mergeRefusalKey != null);
        }
    }
}
