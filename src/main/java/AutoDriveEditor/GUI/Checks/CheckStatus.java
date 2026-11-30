package AutoDriveEditor.GUI.Checks;

/** Outcome of one check, shown as the icon of its row. */
public enum CheckStatus {
    OK, INFO, WARNING, ERROR, NOT_APPLICABLE;

    private int severity() {
        switch (this) {
            case ERROR: return 4;
            case WARNING: return 3;
            case INFO: return 2;
            case OK: return 1;
            default: return 0;
        }
    }

    /** The most serious status: error, warning, info, ok, then not applicable. */
    public static CheckStatus worst(CheckStatus... statuses) {
        CheckStatus worst = NOT_APPLICABLE;
        for (CheckStatus s : statuses) if (s.severity() > worst.severity()) worst = s;
        return worst;
    }
}
