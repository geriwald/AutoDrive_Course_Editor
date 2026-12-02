package AutoDriveEditor.Tools.TestTrack;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.IconManager;
import AutoDriveEditor.Managers.ShortcutManager;

import javax.swing.JSplitPane;

/**
 * The little of the editor a headless run needs: the strings, and a map panel for the curves of
 * the reverse parking writer to repaint. The user's editor settings are not read, so the
 * defaults apply (12 m spacing, Target speed 50 km/h).
 */
final class HeadlessEditor {

    private HeadlessEditor() {}

    static synchronized void init() {
        System.setProperty("java.awt.headless", "true");
        if (LocaleManager.localeString == null) LocaleManager.setLocale();
        if (AutoDriveEditor.editorSplitPane == null) {
            if (AutoDriveEditor.shortcutManager == null) AutoDriveEditor.shortcutManager = new ShortcutManager();
            if (AutoDriveEditor.iconManager == null) AutoDriveEditor.iconManager = new IconManager();
            AutoDriveEditor.editorSplitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
            AutoDriveEditor.editorSplitPane.setTopComponent(new MapPanel());
        }
    }
}
