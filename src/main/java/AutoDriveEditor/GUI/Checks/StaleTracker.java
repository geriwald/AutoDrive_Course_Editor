package AutoDriveEditor.GUI.Checks;

import java.util.Objects;

/**
 * Whether the checks on screen describe the network as it is now: they go stale as soon as the
 * fingerprint differs from the one of the shown report, and fresh again once a report for the
 * current fingerprint arrives (or the change is undone).
 */
final class StaleTracker {

    private boolean hasReport;
    private Object current, pending, reported;
    private boolean stale;

    /** The fingerprint now. @return true when the stale state changed */
    boolean observe(Object fingerprint) {
        current = fingerprint;
        return update();
    }

    /** A run starts on this fingerprint. */
    void runStarted(Object fingerprint) {
        pending = fingerprint;
        if (current == null) current = fingerprint;
    }

    /** The run started last has reported. @return true when the stale state changed */
    boolean reported() {
        hasReport = true;
        reported = pending;
        return update();
    }

    boolean isStale() { return stale; }

    private boolean update() {
        boolean now = hasReport && !Objects.equals(current, reported);
        boolean changed = now != stale;
        stale = now;
        return changed;
    }
}
