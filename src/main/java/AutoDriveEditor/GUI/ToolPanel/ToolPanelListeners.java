package AutoDriveEditor.GUI.ToolPanel;

import AutoDriveEditor.XMLConfig.ToolSettings;

import javax.swing.*;

/** Listeners of a Tool panel page, held only while the page is in the panel. */
final class ToolPanelListeners {

    private ToolPanelListeners() {}

    /** Runs {@code follow} on every change of the shared tool settings while {@code page} has a parent. */
    static void followToolSettings(JComponent page, Runnable follow) {
        ToolSettings.addListener(follow);
        page.addHierarchyListener(e -> {
            ToolSettings.removeListener(follow);
            if (page.getParent() != null) ToolSettings.addListener(follow);
        });
    }
}
