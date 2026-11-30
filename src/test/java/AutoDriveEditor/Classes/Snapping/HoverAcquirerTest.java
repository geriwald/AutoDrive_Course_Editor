package AutoDriveEditor.Classes.Snapping;

import org.junit.Test;

import java.util.List;

import static AutoDriveEditor.Classes.Snapping.HoverAcquirer.*;
import static org.junit.Assert.*;

public class HoverAcquirerTest {

    private final HoverAcquirer<String> acq = new HoverAcquirer<>();

    private void dwell(String node, long from) {
        acq.update(node, from);
        acq.update(node, from + DWELL_MS);
    }

    @Test
    public void acquiresAfterTheDwell() {
        assertFalse(acq.update("a", 0));
        assertFalse(acq.update("a", DWELL_MS - 1));
        assertTrue(acq.update("a", DWELL_MS));
        assertEquals(List.of("a"), acq.getAcquired());
    }

    @Test
    public void leavingTheNodeRestartsTheDwell() {
        acq.update("a", 0);
        acq.update(null, 200);
        acq.update("a", 300);
        assertFalse(acq.update("a", 300 + DWELL_MS - 1));
        assertTrue(acq.getAcquired().isEmpty());
        assertTrue(acq.update("a", 300 + DWELL_MS));
    }

    @Test
    public void stayingOnTheNodeDoesNotToggleItAgain() {
        dwell("a", 0);
        assertFalse(acq.update("a", 5 * DWELL_MS));
        assertEquals(List.of("a"), acq.getAcquired());
    }

    @Test
    public void hoveringAnAcquiredNodeAgainReleasesIt() {
        dwell("a", 0);
        acq.update(null, 1000);
        dwell("a", 1100);
        assertTrue(acq.getAcquired().isEmpty());
    }

    @Test
    public void keepsTheLastThreeInOrder() {
        dwell("a", 0);
        dwell("b", 1000);
        dwell("c", 2000);
        dwell("d", 3000);
        assertEquals(List.of("b", "c", "d"), acq.getAcquired());
        assertEquals(3, CAPACITY);
    }

    @Test
    public void acquisitionsLastUntilReleasedOrCleared() {
        dwell("a", 0);
        assertFalse(acq.update(null, 10 * 60 * 1000));
        assertEquals(List.of("a"), acq.getAcquired());
    }

    @Test
    public void clearForgetsEverything() {
        dwell("a", 0);
        acq.clear();
        assertTrue(acq.getAcquired().isEmpty());
        // a clear also forgets the node being hovered
        assertFalse(acq.update("a", DWELL_MS + 1));
    }

    @Test
    public void reportsThePendingDwell() {
        acq.update("a", 0);
        assertEquals("a", acq.getPending());
        dwell("a", 0);
        assertNull(acq.getPending());
    }
}
