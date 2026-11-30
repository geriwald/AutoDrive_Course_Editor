package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Menus.EditorMenu;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.*;
import AutoDriveEditor.XMLConfig.EditorXML;

import javax.swing.*;

/**
 * One toolbar for every test class. The button list and the shortcut groups
 * are static, so a second toolbar in the same JVM would get buttons that the
 * ButtonManager rejects as duplicates.
 */
final class SharedToolbar {

    private static Toolbar toolbar;

    private SharedToolbar() {}

    static synchronized Toolbar get() {
        if (toolbar == null) {
            System.setProperty("java.awt.headless", "true");
            LocaleManager.setLocale();
            AutoDriveEditor.debugDisplayManager = new DebugDisplayManager();
            AutoDriveEditor.shortcutManager = new ShortcutManager();
            AutoDriveEditor.iconManager = new IconManager();
            AutoDriveEditor.buttonManager = new ButtonManager();
            AutoDriveEditor.changeManager = new ChangeManager();
            AutoDriveEditor.widgetManager = new WidgetManager();
            AutoDriveEditor.curveManager = new CurveManager();
            EditorXML.loadEditorXMLConfig();
            EditorXML.bToolbarLabels = false;
            EditorXML.bSimplifiedAlignment = false;
            EditorXML.bGameControls = false;

            JRootPane root = new JRootPane();
            AutoDriveEditor.editorSplitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
            AutoDriveEditor.editorSplitPane.setTopComponent(new MapPanel());
            root.getContentPane().add(AutoDriveEditor.editorSplitPane);
            new TextPanel();
            // the action bar's copy and paste buttons drive menu items
            new EditorMenu();
            new ActionBar();
            toolbar = new Toolbar();
        }
        return toolbar;
    }

    /** Back to the defaults: icons only, every alignment tool shown, game controls off. */
    static void reset() {
        Toolbar t = get();
        if (t.getLabelToggle().isSelected()) t.getLabelToggle().doClick();
        Toolbar.setSimplifiedAlignment(false);
        GameControlsManager.setGameControls(false);
    }

    static BaseButton byId(String id) {
        for (BaseButton b : get().getToolbarButtons()) if (b.getButtonID().equals(id)) return b;
        throw new AssertionError("no button " + id);
    }
}
