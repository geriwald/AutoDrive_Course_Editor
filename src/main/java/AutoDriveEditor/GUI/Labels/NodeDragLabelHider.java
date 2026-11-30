package AutoDriveEditor.GUI.Labels;

import AutoDriveEditor.RoadNetwork.MapNode;

import javax.swing.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import static AutoDriveEditor.AutoDriveEditor.getMapPanel;
import static AutoDriveEditor.GUI.MapPanel.getNodeAtScreenPosition;

/**
 * Hides the hover box and the marker label of a node while it is dragged, once the drag
 * has lasted a moment, so they do not hide the snapping guides. It listens to the map
 * panel directly, so every way of dragging a node (Move tool, selection drag, game
 * controls) is covered.
 */
public final class NodeDragLabelHider extends MouseAdapter {

    private static final DragLabelTimer timer = new DragLabelTimer(System::currentTimeMillis);
    private static MapNode pressedNode;
    private static Timer repaintTimer;

    @Override
    public void mousePressed(MouseEvent e) {
        MapNode node = getNodeAtScreenPosition(e.getX(), e.getY());
        synchronized (NodeDragLabelHider.class) {
            pressedNode = node;
            timer.pressed(node != null);
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        synchronized (NodeDragLabelHider.class) {
            if (pressedNode == null) return;
            timer.dragged();
        }
        // the labels must go even if the mouse then stays still
        if (repaintTimer == null) {
            repaintTimer = new Timer((int) DragLabelTimer.HIDE_AFTER_MS + 10, ev -> getMapPanel().repaint());
            repaintTimer.setRepeats(false);
            repaintTimer.start();
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        boolean wasHidden;
        synchronized (NodeDragLabelHider.class) {
            wasHidden = timer.labelsHidden();
            timer.released();
            pressedNode = null;
        }
        if (repaintTimer != null) {
            repaintTimer.stop();
            repaintTimer = null;
        }
        if (wasHidden) getMapPanel().repaint();
    }

    public static synchronized boolean hidesHoverBox() {
        return timer.labelsHidden();
    }

    /** True for the dragged node, and for every selected node when it moves with the selection. */
    public static synchronized boolean hidesLabelOf(MapNode node) {
        if (!timer.labelsHidden() || pressedNode == null) return false;
        return node == pressedNode || (pressedNode.isSelected() && node.isSelected());
    }
}
