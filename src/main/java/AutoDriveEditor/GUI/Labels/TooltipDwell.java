package AutoDriveEditor.GUI.Labels;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.Objects;

/**
 * When the map tooltip of a node or link shows: once the pointer has rested on the same item
 * for DELAY_MS, so moving across the map does not flash a box at every node. Another item
 * restarts the wait, no item hides the box at once, and a press, a drag, the wheel or a key
 * hides it and drops the pending show. Listens to the map panel and, for keys, the whole window.
 */
public final class TooltipDwell extends MouseAdapter implements KeyEventDispatcher {

    public static final int DELAY_MS = 600;

    private final Timer timer;
    private final Runnable repaint;
    private Object target;
    // read by the render threads
    private volatile boolean shown;

    public TooltipDwell(int delayMs, Runnable repaint) {
        this.repaint = repaint;
        timer = new Timer(delayMs, e -> elapse());
        timer.setRepeats(false);
    }

    /** The node or link under the pointer, null for none; an item equal to the last one changes nothing. */
    public void hover(Object item) {
        if (Objects.equals(item, target)) return;
        target = item;
        shown = false;
        if (item == null) timer.stop();
        else timer.restart();
    }

    public boolean shows() { return shown; }

    boolean pending() { return timer.isRunning(); }

    // the end of the wait (the timer's action)
    void elapse() {
        if (target == null || shown) return;
        shown = true;
        repaint.run();
    }

    private void cancel() {
        boolean wasShown = shown;
        target = null;
        shown = false;
        timer.stop();
        if (wasShown) repaint.run();
    }

    @Override
    public void mousePressed(MouseEvent e) { cancel(); }

    @Override
    public void mouseDragged(MouseEvent e) { cancel(); }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) { cancel(); }

    @Override
    public void mouseExited(MouseEvent e) { cancel(); }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getID() == KeyEvent.KEY_PRESSED) cancel();
        return false;
    }
}
