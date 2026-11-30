package AutoDriveEditor.Classes.Session;

import java.util.function.Predicate;

/** Decides which config file, if any, to reopen when the editor starts. */
public final class StartupDecision {

    private StartupDecision() {}

    /** @return the path to reopen, or null to start without a file as before. */
    public static String fileToReopen(SessionStore store, Predicate<String> fileExists) {
        if (!store.isReopenLastFile()) return null;
        String path = store.getLastFilePath();
        if (path == null || !SessionStore.isValidType(store.getLastFileType())) return null;
        return fileExists.test(path) ? path : null;
    }
}
