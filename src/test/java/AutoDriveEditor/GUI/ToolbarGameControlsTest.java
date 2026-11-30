package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.*;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static org.junit.Assert.*;

public class ToolbarGameControlsTest {

    private static Toolbar toolbar;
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
        new TextPanel();
        toolbar = new Toolbar();
        for (ButtonManager.ButtonInterface b : buttonManager.getPanelGroup("Nodes")) {
            if (b.getButtonID().equals("MoveNodeButton")) moveButton = (BaseButton) b;
        }
    }

    @Before
    public void normalMode() {
        GameControlsManager.setGameControls(false);
    }

    @Test
    public void moveToolShowsInNormalMode() {
        assertTrue(moveButton.getButton().isVisible());
    }

    @Test
    public void moveToolHidesInGameControlsMode() {
        GameControlsManager.setGameControls(true);
        assertTrue(EditorXML.bGameControls);
        assertFalse(moveButton.getButton().isVisible());
        GameControlsManager.setGameControls(false);
        assertFalse(EditorXML.bGameControls);
        assertTrue(moveButton.getButton().isVisible());
    }

    @Test
    public void hidingTheMoveToolDeselectsIt() {
        // makeCurrent() would build the move widget, which needs a loaded map
        ButtonManager.currentButton = moveButton.buttonNode;
        assertSame(moveButton, buttonManager.getCurrentButton());
        GameControlsManager.setGameControls(true);
        assertNull(buttonManager.getCurrentButton());
    }

    @Test
    public void nextToolTakesTheMoveToolsPlace() {
        JPanel nodePanel = (JPanel) moveButton.getButton().getParent();
        Component next = nodePanel.getComponent(nodePanel.getComponentZOrder(moveButton.getButton()) + 1);
        nodePanel.setSize(nodePanel.getPreferredSize());
        nodePanel.doLayout();
        Point movePlace = moveButton.getButton().getLocation();
        GameControlsManager.setGameControls(true);
        nodePanel.setSize(nodePanel.getPreferredSize());
        nodePanel.doLayout();
        assertEquals(movePlace, next.getLocation());
    }
}
