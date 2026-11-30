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
        toolbar = SharedToolbar.get();
        for (ButtonManager.ButtonInterface b : buttonManager.getPanelGroup("Nodes")) {
            if (b.getButtonID().equals("MoveNodeButton")) moveButton = (BaseButton) b;
        }
    }

    @Before
    public void normalMode() {
        SharedToolbar.reset();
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
    public void hidingTheMoveToolFallsBackToTheSelectTool() {
        // makeCurrent() would build the move widget, which needs a loaded map
        ButtonManager.currentButton = moveButton.buttonNode;
        assertSame(moveButton, buttonManager.getCurrentButton());
        GameControlsManager.setGameControls(true);
        assertSame(SharedToolbar.byId("MultiSelectButton"), buttonManager.getCurrentButton());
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
