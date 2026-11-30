package AutoDriveEditor.GUI.Labels;

import org.junit.Test;

import static org.junit.Assert.*;

public class DragLabelTimerTest {

    private long now;
    private final DragLabelTimer timer = new DragLabelTimer(() -> now);

    @Test
    public void labelsStayDuringTheFirstMomentsOfANodeDrag() {
        now = 1000;
        timer.pressed(true);
        now = 1100;
        timer.dragged();
        now = 1100 + DragLabelTimer.HIDE_AFTER_MS - 1;
        assertFalse(timer.labelsHidden());
    }

    @Test
    public void labelsHideOnceTheNodeDragLastsLongEnough() {
        now = 1000;
        timer.pressed(true);
        now = 1100;
        timer.dragged();
        now = 1100 + DragLabelTimer.HIDE_AFTER_MS;
        assertTrue(timer.labelsHidden());
    }

    @Test
    public void theDelayCountsFromTheFirstMoveNotFromThePress() {
        now = 0;
        timer.pressed(true);
        now = 5000;
        timer.dragged();
        assertFalse(timer.labelsHidden());
        now = 5200;
        timer.dragged();
        assertFalse(timer.labelsHidden());
    }

    @Test
    public void labelsComeBackOnRelease() {
        now = 0;
        timer.pressed(true);
        timer.dragged();
        now = 10_000;
        assertTrue(timer.labelsHidden());
        timer.released();
        assertFalse(timer.labelsHidden());
    }

    @Test
    public void dragsThatDoNotStartOnANodeNeverHideLabels() {
        now = 0;
        timer.pressed(false);
        timer.dragged();
        now = 10_000;
        timer.dragged();
        assertFalse(timer.labelsHidden());
    }

    @Test
    public void aPressWithoutDragHidesNothing() {
        now = 0;
        timer.pressed(true);
        now = 10_000;
        assertFalse(timer.labelsHidden());
    }
}
