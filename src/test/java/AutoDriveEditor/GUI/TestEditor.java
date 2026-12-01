package AutoDriveEditor.GUI;

/** For tests outside this package that need the editor's singletons (map panel, managers, toolbar). */
public final class TestEditor {

    private TestEditor() {}

    public static void setUp() { SharedToolbar.get(); }
}
