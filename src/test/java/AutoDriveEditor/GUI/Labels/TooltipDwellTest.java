package AutoDriveEditor.GUI.Labels;

import org.junit.Test;

import javax.swing.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class TooltipDwellTest {

    private final AtomicInteger repaints = new AtomicInteger();
    private final TooltipDwell dwell = new TooltipDwell(TooltipDwell.DELAY_MS, repaints::incrementAndGet);
    private final JPanel source = new JPanel();

    @Test
    public void theTooltipWaitsSixHundredMilliseconds() {
        assertEquals(600, TooltipDwell.DELAY_MS);
    }

    @Test
    public void theTooltipShowsOnlyOnceThePointerHasRestedOnTheItem() {
        dwell.hover("node 1");
        assertFalse(dwell.shows());
        assertTrue(dwell.pending());
        dwell.elapse();
        assertTrue(dwell.shows());
        assertEquals(1, repaints.get());
    }

    @Test
    public void movingOnTheSameItemKeepsTheTooltip() {
        dwell.hover("node 1");
        dwell.elapse();
        dwell.hover("node 1");
        assertTrue(dwell.shows());
    }

    @Test
    public void anotherItemHidesTheTooltipAndRestartsTheWait() {
        dwell.hover("node 1");
        dwell.elapse();
        dwell.hover("link 1-2");
        assertFalse(dwell.shows());
        assertTrue(dwell.pending());
        dwell.elapse();
        assertTrue(dwell.shows());
    }

    @Test
    public void leavingEveryItemHidesTheTooltipAtOnce() {
        dwell.hover("node 1");
        dwell.elapse();
        dwell.hover(null);
        assertFalse(dwell.shows());
        assertFalse(dwell.pending());
        dwell.elapse();
        assertFalse(dwell.shows());
    }

    @Test
    public void aPressHidesTheTooltipAndCancelsThePendingShow() {
        dwell.hover("node 1");
        dwell.mousePressed(mouse(MouseEvent.MOUSE_PRESSED));
        assertFalse(dwell.pending());
        dwell.elapse();
        assertFalse(dwell.shows());

        dwell.hover("node 1");
        dwell.elapse();
        int before = repaints.get();
        dwell.mousePressed(mouse(MouseEvent.MOUSE_PRESSED));
        assertFalse(dwell.shows());
        assertEquals("the hidden tooltip goes from the map", before + 1, repaints.get());
    }

    @Test
    public void aDragAWheelOrAKeyHidesTheTooltip() {
        dwell.hover("node 1");
        dwell.elapse();
        dwell.mouseDragged(mouse(MouseEvent.MOUSE_DRAGGED));
        assertFalse(dwell.shows());

        dwell.hover("node 1");
        dwell.elapse();
        dwell.mouseWheelMoved(new MouseWheelEvent(source, MouseEvent.MOUSE_WHEEL, 0, 0, 10, 10, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 1));
        assertFalse(dwell.shows());

        dwell.hover("node 1");
        dwell.elapse();
        assertFalse(dwell.dispatchKeyEvent(new KeyEvent(source, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_A, 'a')));
        assertFalse(dwell.shows());
    }

    @Test
    public void aKeyReleaseLeavesTheTooltip() {
        dwell.hover("node 1");
        dwell.elapse();
        dwell.dispatchKeyEvent(new KeyEvent(source, KeyEvent.KEY_RELEASED, 0, 0, KeyEvent.VK_A, 'a'));
        assertTrue(dwell.shows());
    }

    @Test
    public void afterAPressTheTooltipComesBackWhenThePointerRestsAgain() {
        dwell.hover("node 1");
        dwell.mousePressed(mouse(MouseEvent.MOUSE_PRESSED));
        dwell.hover("node 1");
        assertTrue(dwell.pending());
        dwell.elapse();
        assertTrue(dwell.shows());
    }

    @Test
    public void leavingTheMapHidesTheTooltip() {
        dwell.hover("node 1");
        dwell.elapse();
        dwell.mouseExited(mouse(MouseEvent.MOUSE_EXITED));
        assertFalse(dwell.shows());
    }

    @Test
    public void theSwingTimerShowsTheTooltipAfterTheDelay() throws InterruptedException {
        CountDownLatch shown = new CountDownLatch(1);
        TooltipDwell quick = new TooltipDwell(50, shown::countDown);
        SwingUtilities.invokeLater(() -> quick.hover("node 1"));
        assertTrue(shown.await(5, TimeUnit.SECONDS));
        assertTrue(quick.shows());
    }

    private MouseEvent mouse(int id) {
        return new MouseEvent(source, id, 0, 0, 10, 10, 1, false, MouseEvent.BUTTON1);
    }
}
