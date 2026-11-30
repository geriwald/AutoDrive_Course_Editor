package AutoDriveEditor.GUI.Checks;

import org.junit.Test;

import static org.junit.Assert.*;

public class StaleTrackerTest {

    private final StaleTracker tracker = new StaleTracker();

    @Test
    public void nothingIsStaleBeforeTheFirstReport() {
        tracker.observe("a");
        assertFalse(tracker.isStale());
    }

    @Test
    public void aChangeMakesTheShownReportStaleUntilItsRunReports() {
        tracker.observe("a");
        tracker.runStarted("a");
        tracker.reported();
        assertFalse(tracker.isStale());
        tracker.observe("b");                    // a node moved
        assertTrue(tracker.isStale());
        tracker.runStarted("b");
        assertTrue(tracker.isStale());           // still checking
        tracker.reported();
        assertFalse(tracker.isStale());
    }

    @Test
    public void aReportForAnOlderStateStaysStale() {
        tracker.runStarted("a");
        tracker.reported();
        tracker.observe("b");
        tracker.runStarted("b");
        tracker.observe("c");                    // changed again while checking
        tracker.reported();
        assertTrue(tracker.isStale());
    }

    @Test
    public void goingBackToTheReportedStateIsFreshAgain() {
        tracker.runStarted("a");
        tracker.reported();
        tracker.observe("b");
        tracker.observe("a");                    // undo
        assertFalse(tracker.isStale());
    }

    @Test
    public void observeTellsWhenTheStaleStateFlips() {
        tracker.runStarted("a");
        tracker.reported();
        assertTrue(tracker.observe("b"));
        assertFalse(tracker.observe("b"));
        assertTrue(tracker.observe("a"));
    }
}
