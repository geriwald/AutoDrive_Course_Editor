package AutoDriveEditor.Classes.Session;

import org.junit.Test;

import java.util.function.Predicate;

import static org.junit.Assert.*;

public class StartupDecisionTest {

    private static final Predicate<String> EXISTS = p -> true;
    private static final Predicate<String> MISSING = p -> false;

    private static SessionStore storeWith(boolean reopen, String path, int type) {
        SessionStore s = new SessionStore();
        s.setReopenLastFile(reopen);
        if (path != null) s.setLastFile(path, type);
        return s;
    }

    @Test
    public void optionOnAndFilePresentReopensIt() {
        assertEquals("/a.xml", StartupDecision.fileToReopen(storeWith(true, "/a.xml", 1), EXISTS));
    }

    @Test
    public void optionOffStartsEmpty() {
        assertNull(StartupDecision.fileToReopen(storeWith(false, "/a.xml", 1), EXISTS));
    }

    @Test
    public void missingFileStartsEmpty() {
        assertNull(StartupDecision.fileToReopen(storeWith(true, "/a.xml", 1), MISSING));
    }

    @Test
    public void noLastFileStartsEmpty() {
        assertNull(StartupDecision.fileToReopen(storeWith(true, null, 0), EXISTS));
    }

    @Test
    public void routeManagerFileIsReopenedToo() {
        assertEquals("/r.xml", StartupDecision.fileToReopen(storeWith(true, "/r.xml", 2), EXISTS));
    }
}
