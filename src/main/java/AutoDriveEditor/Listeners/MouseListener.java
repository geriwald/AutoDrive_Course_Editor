package AutoDriveEditor.Listeners;

import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.Buttons.LinerLineBaseButton;
import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.GUI.SpacingOverlay;
import AutoDriveEditor.Managers.MultiSelectManager;

import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.awt.geom.Point2D;

import static AutoDriveEditor.AutoDriveEditor.*;
import static AutoDriveEditor.GUI.MapImage.pdaImage;
import static AutoDriveEditor.GUI.MapPanel.screenPosToWorldPos;
import static AutoDriveEditor.Listeners.MouseGestures.*;
import static AutoDriveEditor.XMLConfig.EditorXML.bMiddleMouseMove;
import AutoDriveEditor.XMLConfig.ToolSettings;

public class MouseListener implements MouseMotionListener, MouseWheelListener, java.awt.event.MouseListener {

    private final MultiSelectManager multiSelectManager;
    private final ControlPointDragger controlPointDragger = new ControlPointDragger();
    public static int currentMouseX;
    public static int currentMouseY;
    public static int prevMousePosX;
    public static int prevMousePosY;

    // a pan button press, held back from the tools until we know it is a click
    private MouseEvent heldPanPress;
    private boolean heldPanPressDragged;
    private int swallowClickButton = MouseEvent.NOBUTTON;
    // game-controls mode: decided on the right press, before the tools cancel their work on the press or release
    private boolean rightClickBackToSelect;

    public MouseListener(MapPanel mapPanel) {
        this.multiSelectManager = new MultiSelectManager();
    }

    public MouseListener() {
        this.multiSelectManager = new MultiSelectManager();
    }

    /** @return the mouse button that pans the map when dragged */
    public static MouseButton currentPanButton() {
        return panButton(bMiddleMouseMove);
    }

    @Override
    public void mouseClicked(MouseEvent e) {
        // the click that ends a pan drag is not a click for the tools
        boolean backToSelect = e.getButton() == MouseEvent.BUTTON3 && rightClickBackToSelect;
        if (e.getButton() == MouseEvent.BUTTON3) rightClickBackToSelect = false;
        if (e.getButton() == swallowClickButton) {
            swallowClickButton = MouseEvent.NOBUTTON;
            return;
        }
        storeCurrentMousePos(e.getX(), e.getY());
        multiSelectManager.mouseClicked(e);
        widgetManager.mouseClicked(e);
        buttonManager.mouseClicked(e);
        curveManager.mouseClicked(e);
        getMapPanel().mouseButtonClicked(e);
        if (backToSelect) buttonManager.selectDefaultTool();
        storePreviousMousePos(e.getX(), e.getY());

    }

    @Override
    public void mousePressed(MouseEvent e) {
        storeCurrentMousePos(e.getX(), e.getY());
        // game-controls mode: a right click that has nothing to cancel returns to the Select tool.
        // The tools cancel a line or a selection on the press or the release, so the state is read now.
        if (e.getButton() == MouseEvent.BUTTON3 && !controlPointDragger.isCapturing() && !gameControlsManager.isCapturing()) {
            rightClickBackToSelect = gameControlsManager.rightClickReturnsToSelect(e);
        }
        // a press on a curve control point drags it, whatever the tool; other presses wait for its release
        if (controlPointDragger.isCapturing() || controlPointDragger.mousePressed(e)) {
            storePreviousMousePos(e.getX(), e.getY());
            return;
        }
        // game-controls mode: a right press on a node moves it, before the pan or a tool can take it
        if (gameControlsManager.isCapturing() || gameControlsManager.captureMovePress(e)) {
            storePreviousMousePos(e.getX(), e.getY());
            return;
        }
        swallowClickButton = MouseEvent.NOBUTTON;
        MouseButton button = MouseButton.fromAwt(e.getButton());
        if (heldPanPress == null && button != null && holdsPressUntilClick(button, currentPanButton())) {
            // a pan drag must not reach the tools (it would cancel a line, toggle nodes, ...),
            // so only the release tells if this press was a click
            heldPanPress = e;
            heldPanPressDragged = false;
            getMapPanel().mouseButtonPressed(e);
        } else {
            // a press that grabs a node in game-controls mode must not pan the map
            if (!deliverPressedToTools(e)) getMapPanel().mouseButtonPressed(e);
        }
        storePreviousMousePos(e.getX(), e.getY());
    }

    /** @return true when game-controls mode took the press to move a node */
    private boolean deliverPressedToTools(MouseEvent e) {
        multiSelectManager.mousePressed(e);
        widgetManager.mousePressed(e);
        buttonManager.mousePressed(e);
        curveManager.mousePressed(e);
        return gameControlsManager.mousePressed(e);
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (controlPointDragger.isCapturing()) {
            // other buttons are ignored until the dragging button is released
            if (!controlPointDragger.isCapturedButton(e)) return;
            MouseEvent clickPress = controlPointDragger.mouseReleased(e);
            if (clickPress == null) {
                // the control point drag is over, nobody else saw it
                swallowClickButton = e.getButton();
                storeCurrentMousePos(e.getX(), e.getY());
                storePreviousMousePos(e.getX(), e.getY());
                return;
            }
            // it was a click: the tools get the press they missed, then the release
            storeCurrentMousePos(clickPress.getX(), clickPress.getY());
            if (!deliverPressedToTools(clickPress)) getMapPanel().mouseButtonPressed(clickPress);
        }
        if (gameControlsManager.isCapturing()) {
            if (!gameControlsManager.isCapturedButton(e)) return;
            MouseEvent clickPress = gameControlsManager.releaseCapture(e);
            if (clickPress == null) {
                // the node move is over, nobody else saw it
                swallowClickButton = e.getButton();
                storeCurrentMousePos(e.getX(), e.getY());
                storePreviousMousePos(e.getX(), e.getY());
                return;
            }
            // it was a click: the tools get the press they missed, then the release
            storeCurrentMousePos(clickPress.getX(), clickPress.getY());
            if (!deliverPressedToTools(clickPress)) getMapPanel().mouseButtonPressed(clickPress);
        }
        if (heldPanPress != null && e.getButton() == heldPanPress.getButton()) {
            MouseEvent press = heldPanPress;
            heldPanPress = null;
            if (heldPanPressDragged) {
                swallowClickButton = e.getButton();
                storeCurrentMousePos(e.getX(), e.getY());
                getMapPanel().mouseButtonReleased(e);
                storePreviousMousePos(e.getX(), e.getY());
                return;
            }
            // it was a click: the tools get the press they missed, then the release
            storeCurrentMousePos(press.getX(), press.getY());
            deliverPressedToTools(press);
        }
        storeCurrentMousePos(e.getX(), e.getY());
        multiSelectManager.mouseReleased(e);
        widgetManager.mouseReleased(e);
        buttonManager.mouseReleased(e);
        curveManager.mouseReleased(e);
        gameControlsManager.mouseReleased(e);
        getMapPanel().mouseButtonReleased(e);
        storePreviousMousePos(e.getX(), e.getY());
    }

    @Override
    public void mouseEntered(MouseEvent e) {
        buttonManager.mouseEntered(e);
    }

    @Override
    public void mouseExited(MouseEvent e) {
        buttonManager.mouseExited(e);
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        storeCurrentMousePos(e.getX(), e.getY());
        if (controlPointDragger.isCapturing()) {
            controlPointDragger.mouseDragged(e);
            storePreviousMousePos(e.getX(), e.getY());
            return;
        }
        if (gameControlsManager.isCapturing()) {
            gameControlsManager.capturedMouseDragged(e);
            storePreviousMousePos(e.getX(), e.getY());
            return;
        }
        if (heldPanPress != null) {
            // a pan drag only moves the map
            if (isPastDragThreshold(heldPanPress.getX(), heldPanPress.getY(), e.getX(), e.getY())) heldPanPressDragged = true;
            getMapPanel().mouseDragged(e.getX(), e.getY());
            storePreviousMousePos(e.getX(), e.getY());
            return;
        }
        multiSelectManager.mouseDragged(e);
        widgetManager.mouseDragged(e);
        buttonManager.mouseDragged(e);
        curveManager.mouseDragged(e);
        gameControlsManager.mouseDragged(e);
        getMapPanel().mouseDragged(e.getX(), e.getY());
        storePreviousMousePos(e.getX(), e.getY());
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        storeCurrentMousePos(e.getX(), e.getY());
        multiSelectManager.mouseMoved(e);
        widgetManager.mouseMoved(e);
        buttonManager.mouseMoved(e);
        curveManager.mouseMoved(e);
        gameControlsManager.mouseMoved(e);
        controlPointDragger.mouseMoved(e);
        getMapPanel().mouseMoved(e.getX(), e.getY());
        storePreviousMousePos(e.getX(), e.getY());
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        if (adjustNodeSpacing(e)) return;
        int num = Math.min(Math.max(e.getWheelRotation(), -1), 1);
        if (!e.isShiftDown() && pdaImage != null)  getMapPanel().setNewZoomLevel(num, e.getX(), e.getY());
        widgetManager.mouseWheelMoved(e);
        buttonManager.mouseWheelMoved(e);
        curveManager.mouseWheelMoved(e);
    }


    /**
     * Ctrl + wheel while a line or curve is being drawn changes the node spacing instead of zooming.
     * Curves use the same spacing as lines and re-spread their nodes at once.
     * Returns true when the event was consumed.
     */
    private boolean adjustNodeSpacing(MouseWheelEvent e) {
        NodeSpacing.Target target = NodeSpacing.decide(e.isControlDown(),
                LinerLineBaseButton.isLineInProgress(), curveManager.isCurvePreviewCreated());
        int rotation = e.getWheelRotation();
        if (target == NodeSpacing.Target.NONE || rotation == 0) return false;
        // through ToolSettings, so the Tool panel's spacing slider follows
        if (target == NodeSpacing.Target.LINE) {
            ToolSettings.setSpacing(NodeSpacing.adjust(ToolSettings.getSpacing(), rotation));
            LinerLineBaseButton.refreshLinePreview();
        } else {
            if (curveManager.getCurrentCurve() == null) return false;
            ToolSettings.setSpacing(NodeSpacing.adjust(ToolSettings.getSpacing(), rotation));
            curveManager.updateAllCurves();
        }
        // the spacing label shows for a moment after the change, for lines and curves alike
        SpacingOverlay.flash();
        getMapPanel().repaint();
        return true;
    }

    private void storeCurrentMousePos(int x, int y) {
        currentMouseX = x;
        currentMouseY = y;
    }
    private void storePreviousMousePos(int x, int y) {
        prevMousePosX = x;
        prevMousePosY = y;
    }


    public static Point2D getCurrentMouseWorldPos() {
        return screenPosToWorldPos(currentMouseX, currentMouseY);
    }


    public static double getCurrentMouseWorldY() {
        Point2D p = screenPosToWorldPos(currentMouseX, currentMouseY);
        return p.getY();
    }

    public static double getCurrentMouseWorldX() {
        Point2D p = screenPosToWorldPos(currentMouseX, currentMouseY);
        return p.getX();
    }

    public static int getCurrentMouseY() {
        return currentMouseY;
    }

    public static int getPrevMouseX() {
        return prevMousePosX;
    }

    public static int getPrevMouseY() {
        return prevMousePosY;
    }
}
