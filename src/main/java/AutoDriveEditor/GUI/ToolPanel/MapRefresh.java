package AutoDriveEditor.GUI.ToolPanel;

/** Repaints the map when a Tool panel setting changes, so the map never waits for the mouse. */
public final class MapRefresh {

    private static int requests;

    private MapRefresh() {}

    /** Asks for a map repaint. */
    public static void request() {
        requests++;
        // a curve preview follows the new settings at once
        if (AutoDriveEditor.AutoDriveEditor.curveManager != null && AutoDriveEditor.AutoDriveEditor.curveManager.getCurrentCurve() != null) {
            AutoDriveEditor.AutoDriveEditor.curveManager.updateAllCurves();
        }
        java.awt.Component map = AutoDriveEditor.AutoDriveEditor.editorSplitPane == null ? null
                : AutoDriveEditor.AutoDriveEditor.editorSplitPane.getTopComponent();
        if (map != null) map.repaint();
    }

    /** @return how many repaints were asked for, for the tests */
    public static int requests() { return requests; }
}
