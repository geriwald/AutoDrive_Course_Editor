package AutoDriveEditor.Managers;

import AutoDriveEditor.GUI.StartPage.GameControlsPromo;
import AutoDriveEditor.GUI.StartPage.StartPage;
import AutoDriveEditor.Classes.Snapping.MapNodeSnapping;
import AutoDriveEditor.Classes.Snapping.NodeSnapper;
import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
import AutoDriveEditor.GUI.Buttons.LinerLineBaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Curves.BezierCurveButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MoveNodeButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;
import AutoDriveEditor.GameControls.AdeGameGraph;
import AutoDriveEditor.GameControls.GameControlsController;
import AutoDriveEditor.GameControls.GameModifier;
import AutoDriveEditor.GameControls.GameMouseButton;
import AutoDriveEditor.GameControls.ModifierKeyTracker;
import AutoDriveEditor.RoadNetwork.ConnectionSplitter;
import AutoDriveEditor.RoadNetwork.MapNode;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.Set;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static AutoDriveEditor.AutoDriveEditor.curveManager;
import static AutoDriveEditor.Managers.MultiSelectManager.multiSelectList;
import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.GUI.TextPanel.showInTextArea;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Listeners.MouseListener.currentMouseX;
import static AutoDriveEditor.Listeners.MouseListener.currentMouseY;
import static AutoDriveEditor.XMLConfig.EditorXML.*;

/**
 * Game-controls mode: the Select tool is the default tool, and in it the map also
 * reacts to the modified mouse gestures of AutoDrive's in-game editor. Any other
 * toolbar tool keeps its own behaviour. See docs/game-controls-mode.md.
 */
public class GameControlsManager extends RenderManager.Drawable {

    // a press that moves less than this, in pixels, is a click and not a drag
    private static final int DRAG_THRESHOLD = 3;

    private final AdeGameGraph graph = new AdeGameGraph();
    // snap of the node a left Ctrl click would create, and whether that gesture is running
    private NodeSnapper.SnapResult<MapNode> createSnap;
    private boolean creatingGesture;
    // the connection a left Ctrl click would insert the new node on, for the "+" indicator
    private ConnectionSplitter.Hit insertHit;
    private final GameControlsController<MapNode> controller = new GameControlsController<>(graph);
    private final ModifierKeyTracker keyTracker = new ModifierKeyTracker();
    private Point pressPoint;
    // a press captured to move a node, see captureMovePress()
    private MouseEvent capturedPress;
    private boolean dragging;
    private boolean hintShown;

    public GameControlsManager() {
        LOG.info("  Initializing GameControlsManager");
        keyTracker.install();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this::escapeKey);
        setRenderPriority(RenderManager.PRIORITY_HIGH);
        StartPage.setFooterFactory(GameControlsPromo::create);
    }

    /** Turns the mode on or off and updates the toolbar at once. */
    public static void setGameControls(boolean on) {
        bGameControls = on;
        updateToolbar();
    }

    /** The mode moves nodes by dragging them, so the Move tool is hidden while it is on. */
    public static void updateToolbar() {
        for (ButtonManager.ButtonInterface b : buttonManager.getPanelGroup("Nodes")) {
            if (b instanceof MoveNodeButton) ((MoveNodeButton) b).showInToolbar(!bGameControls);
        }
        // the Select tool is the default tool of the mode
        if (DefaultToolRules.selectWhenNoTool(bGameControls, buttonManager.getCurrentButton() == null)) buttonManager.selectDefaultTool();
    }

    private boolean isActive() {
        if (bGameControls && roadMap != null && isSelectToolOrNone(buttonManager.getCurrentButton())) return true;
        // a tool or the settings took over: forget the half-done gesture
        if (controller.getSelected() != null || controller.isMoving()) controller.reset();
        updateHint();
        return false;
    }

    /** @return true while a chain is under way (a pending node), so the Help panel shows the Chain guide */
    public boolean isChainActive() {
        return bGameControls && controller.getSelected() != null;
    }

    /** Escape drops the pending first node. It is left alone when there is none, or when a text field or dialog has the key. */
    private boolean escapeKey(KeyEvent e) {
        if (e.getID() != KeyEvent.KEY_PRESSED || e.getKeyCode() != KeyEvent.VK_ESCAPE) return false;
        if (!isActive() || controller.getSelected() == null) return false;
        if (e.getComponent() == null || SwingUtilities.getWindowAncestor(getMapPanel()) != SwingUtilities.getWindowAncestor(e.getComponent())) return false;
        if (e.getComponent() instanceof javax.swing.text.JTextComponent) return false;
        controller.cancel();
        updateHint();
        getMapPanel().repaint();
        return true;
    }

    /** Shows the hint in the info panel while a node is pending, and clears it afterwards. */
    private void updateHint() {
        boolean pending = controller.getSelected() != null;
        if (pending == hintShown) return;
        hintShown = pending;
        showInTextArea(pending ? getLocaleString("gamecontrols_pending_infotext") : "", true, false);
    }

    // the event's button number: SwingUtilities also reads the button masks, where Alt can pass for the middle button
    private static GameMouseButton toGameButton(MouseEvent e) {
        return GameMouseButton.fromAwt(e.getButton());
    }

    private static MapNode nodeAt(MouseEvent e) {
        MapNode node = getNodeAtScreenPosition(e.getX(), e.getY());
        return (node != null && node.isMapNode() && node.isSelectable()) ? node : null;
    }

    private Set<GameModifier> modifiers(MouseEvent e) {
        return keyTracker.modifiersFor(e.getModifiersEx());
    }

    /**
     * Call on the right press, before the tools see it: they cancel their work on the press or the release.
     *
     * @return true when the click finds nothing to cancel, so the Select tool must take over after it
     */
    public boolean rightClickReturnsToSelect(MouseEvent e) {
        if (e.getButton() != MouseEvent.BUTTON3 || buttonManager == null) return false;
        ButtonManager.ButtonInterface tool = buttonManager.getCurrentButton();
        // tools that keep their selection on a right click (Cut, Flip, Cycle type, display filters)
        // have nothing to cancel: their right click goes straight back to Select
        boolean rightClickClearsSelection = tool != null && tool.useMultiSelection() && !tool.ignoreDeselect();
        boolean somethingToCancel = DefaultToolRules.somethingToCancel(
                LinerLineBaseButton.isLineInProgress()
                        || (tool instanceof BezierCurveButton && ((BezierCurveButton) tool).isStartNodePicked()),
                curveManager != null && curveManager.isCurvePreviewCreated(),
                controller.getSelected() != null,
                MultiSelectManager.isMultiSelectDragging,
                rightClickClearsSelection,
                !multiSelectList.isEmpty());
        boolean modifierHeld = e.isControlDown() || e.isAltDown() || e.isShiftDown();
        return DefaultToolRules.rightClickReturnsToSelect(bGameControls, tool instanceof MultiSelectButton, somethingToCancel, modifierHeld);
    }

    /** The game gestures live in the Select tool, the default tool of the mode (none only for a moment). */
    private static boolean isSelectToolOrNone(ButtonManager.ButtonInterface tool) {
        return tool == null || tool instanceof MultiSelectButton;
    }

    /** Nodes move with a right drag in the Select tool. */
    private boolean canMoveNodes() {
        if (!bGameControls || roadMap == null || buttonManager == null) return false;
        return isSelectToolOrNone(buttonManager.getCurrentButton());
    }

    /**
     * In the Select tool, left Ctrl, left Alt and right Shift clicks are game gestures
     * (chain, delete, connect), so the tool must not also toggle the node.
     */
    public boolean isGameModifierClick(MouseEvent e) {
        if (!bGameControls) return false;
        Set<GameModifier> mods = modifiers(e);
        return mods.contains(GameModifier.LEFT_CTRL) || mods.contains(GameModifier.LEFT_ALT) || mods.contains(GameModifier.RIGHT_SHIFT);
    }

    /**
     * Takes a press that may move a node (right button, or middle when it does not pan, on a node)
     * before the pan and the tools see it. A release without a drag hands it back as a click.
     *
     * @return true when the press is captured; the caller must not pass it on
     */
    public boolean captureMovePress(MouseEvent e) {
        if (capturedPress != null) return true; // another button during the drag: ignore it
        if (!canMoveNodes()) return false;
        GameMouseButton button = toGameButton(e);
        if (button == null || !controller.mousePressed(button, modifiers(e), nodeAt(e), bMiddleMouseMove)) return false;
        capturedPress = e;
        pressPoint = e.getPoint();
        dragging = false;
        return true;
    }

    public boolean isCapturing() { return capturedPress != null; }

    /** @return true while the mode waits for the next node of a chain: Esc then belongs to it */
    public boolean hasPendingNode() { return bGameControls && controller.getSelected() != null; }

    /** @return true when the event comes from the button that was captured */
    public boolean isCapturedButton(MouseEvent e) { return capturedPress != null && e.getButton() == capturedPress.getButton(); }

    public void capturedMouseDragged(MouseEvent e) {
        if (capturedPress == null) return;
        if (!dragging && pressPoint.distance(e.getPoint()) < DRAG_THRESHOLD) return;
        dragging = true;
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        graph.setNodeSnapBypass(e.isAltDown());
        controller.mouseDragged(modifiers(e), world.getX(), world.getY());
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
        if (controller.isMoving()) {
            Point2D world = screenPosToWorldPos(e.getX(), e.getY());
            controller.mouseReleased(toGameButton(e), modifiers(e), nodeAt(e), world.getX(), world.getY());
            dragging = false;
            getMapPanel().repaint();
            return null;
        }
        controller.cancelMove();
        MapNodeSnapping.endGesture();
        dragging = false;
        return press;
    }

    /** @return true when the press belongs to a node move, so the map must not pan */
    public boolean mousePressed(MouseEvent e) {
        if (!isActive()) return false;
        GameMouseButton button = toGameButton(e);
        if (button == null) return false;
        pressPoint = e.getPoint();
        dragging = false;
        return controller.mousePressed(button, modifiers(e), nodeAt(e), bMiddleMouseMove);
    }

    public void mouseDragged(MouseEvent e) {
        if (!isActive() || pressPoint == null) return;
        if (!dragging && pressPoint.distance(e.getPoint()) < DRAG_THRESHOLD) return;
        dragging = true;
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        graph.setNodeSnapBypass(e.isAltDown());
        controller.mouseDragged(modifiers(e), world.getX(), world.getY());
    }

    public void mouseReleased(MouseEvent e) {
        if (!isActive()) return;
        GameMouseButton button = toGameButton(e);
        pressPoint = null;
        if (button == null) return;
        Point2D world = screenPosToWorldPos(e.getX(), e.getY());
        // left Ctrl + click on empty ground creates a node: at the snapped position
        if (button == GameMouseButton.LEFT && MapNodeSnapping.isActive(createSnap) && modifiers(e).contains(GameModifier.LEFT_CTRL)) {
            world = new Point2D.Double(createSnap.x, createSnap.z);
        }
        controller.mouseReleased(button, modifiers(e), nodeAt(e), world.getX(), world.getY());
        updateHint();
        updateInsertHit(e);
        getMapPanel().repaint();
    }

    public void mouseMoved(MouseEvent e) {
        updateCreateSnap(e);
        updateInsertHit(e);
        if (controller.getSelected() != null && isActive()) getMapPanel().repaint();
    }

    /**
     * While left Ctrl is held (node creation), snaps the future node like the add node tools
     * and runs the hover acquisition. Alt is a creation modifier here (dual connection), so it
     * does not bypass the snapping; turn Snap to nodes off to place freely.
     */
    private void updateCreateSnap(MouseEvent e) {
        boolean creating = bNodeSnapEnabled && isActive() && modifiers(e).contains(GameModifier.LEFT_CTRL);
        if (!creating) {
            if (createSnap != null || creatingGesture) {
                createSnap = null;
                creatingGesture = false;
                MapNodeSnapping.endGesture();
                getMapPanel().repaint();
            }
            return;
        }
        creatingGesture = true;
        Point2D raw = screenPosToWorldPos(e.getX(), e.getY());
        NodeSnapper<MapNode> snapper = MapNodeSnapping.creationSnapper();
        MapNodeSnapping.track(snapper, raw.getX(), raw.getY(), false);
        createSnap = nodeAt(e) != null ? null
                : snapper.snap(raw.getX(), raw.getY(), MapNodeSnapping.toleranceWorld(), false, MapNodeSnapping.acquired());
        getMapPanel().repaint();
    }

    /** Finds the connection a left Ctrl click here would split, at the position the click would use. */
    private void updateInsertHit(MouseEvent e) {
        ConnectionSplitter.Hit hit = null;
        if (isActive() && !controller.isMoving() && controller.wouldCreateNode(modifiers(e), nodeAt(e))) {
            Point2D at = MapNodeSnapping.isActive(createSnap) ? new Point2D.Double(createSnap.x, createSnap.z) : screenPosToWorldPos(e.getX(), e.getY());
            hit = AddNodeBaseButton.connectionHitAt(at.getX(), at.getY());
        }
        if (hit != insertHit) {
            insertHit = hit;
            getMapPanel().repaint();
        }
    }

    /** Draws the selected node and a line from it to the mouse, like the game's editor. */
    @Override
    public void drawToScreen(Graphics g) {
        if (!bGameControls || buttonManager == null) return;
        // a node move also runs with the Select tool
        if (controller.isMoving()) MapNodeSnapping.drawGuides(g, graph.getNodeSnap());
        if (!isSelectToolOrNone(buttonManager.getCurrentButton())) return;
        if (creatingGesture && !controller.isMoving()) MapNodeSnapping.drawGuides(g, createSnap);
        if (insertHit != null && !controller.isMoving()) AddNodeBaseButton.drawInsertIndicator(g, insertHit);
        MapNode selected = controller.getSelected();
        if (selected == null) return;
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Point p = worldPosToScreenPos(selected.x, selected.z);
        int r = Math.max(6, (int) nodeSizeScaledHalf + 3);
        g2d.setColor(colourNodeSelected);
        g2d.setStroke(new BasicStroke(2f));
        g2d.drawOval(p.x - r, p.y - r, r * 2, r * 2);
        g2d.setColor(controller.isChaining() ? colourConnectSubprio : colourConnectRegular);
        g2d.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{6f, 6f}, 0f));
        g2d.drawLine(p.x, p.y, currentMouseX, currentMouseY);
        g2d.dispose();
    }
}
