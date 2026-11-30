package AutoDriveEditor.GUI.Checks;

import java.util.Objects;

/**
 * Decides when to run the checks from a fingerprint polled on a timer: once the fingerprint
 * differs from the last checked one and has stayed the same for the delay.
 */
final class ChangeDebouncer {

    private final long delayMillis;
    private Object seen;
    private long seenSince;
    private Object checked;
    private boolean forced;

    ChangeDebouncer(long delayMillis) {
        this.delayMillis = delayMillis;
    }

    /** @return true when the checks should run now */
    boolean poll(Object fingerprint, long nowMillis) {
        if (forced) {
            forced = false;
            seen = checked = fingerprint;
            seenSince = nowMillis;
            return true;
        }
        if (!Objects.equals(fingerprint, seen)) {
            seen = fingerprint;
            seenSince = nowMillis;
            return false;
        }
        if (Objects.equals(fingerprint, checked) || nowMillis - seenSince < delayMillis) return false;
        checked = fingerprint;
        return true;
    }

    /** Runs the checks at the next poll, for actions whose effect the fingerprint does not see. */
    void force() {
        forced = true;
    }
}
