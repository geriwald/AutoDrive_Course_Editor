package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.*;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static org.junit.Assert.*;

public class ToolbarSelectionTest {

    private static BaseButton selectButton;
    private static BaseButton moveButton;

    @BeforeClass
    public static void buildToolbar() {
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

        JRootPane root = new JRootPane();
        AutoDriveEditor.editorSplitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        AutoDriveEditor.editorSplitPane.setTopComponent(new MapPanel());
        root.getContentPane().add(AutoDriveEditor.editorSplitPane);
        new Toolbar();

        ArrayList<ButtonManager.ButtonInterface> nodes = buttonManager.getPanelGroup("Nodes");
        for (ButtonManager.ButtonInterface b : nodes) {
            if (b.getButtonID().equals("MultiSelectButton")) selectButton = (BaseButton) b;
            if (b.getButtonID().equals("MoveNodeButton")) moveButton = (BaseButton) b;
        }
    }

    @Test
    public void selectionButtonIsTheFirstNodeTool() {
        assertNotNull("the selection button belongs to the Nodes group", selectButton);
        Container nodePanel = moveButton.getButton().getParent();
        assertSame(nodePanel, selectButton.getButton().getParent());
        assertSame(selectButton.getButton(), nodePanel.getComponent(0));
    }

    @Test
    public void tooltipExplainsTheGestures() {
        String tooltip = selectButton.buildToolTip();
        assertFalse(tooltip, tooltip.contains("{"));
        assertTrue(tooltip, tooltip.contains("click a node"));
        assertTrue(tooltip, tooltip.contains("left mouse button and drag"));
        assertTrue(tooltip, tooltip.contains("freeform"));
    }

    @Test
    public void infoTextExplainsSelectionMode() {
        String info = selectButton.getInfoText();
        assertTrue(info, info.startsWith("Selection mode"));
        assertTrue(info, info.contains("Right click this button"));
    }
}
