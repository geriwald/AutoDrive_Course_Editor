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
        SharedToolbar.get();

        ArrayList<ButtonManager.ButtonInterface> nodes = buttonManager.getPanelGroup("Nodes");
        for (ButtonManager.ButtonInterface b : nodes) {
            if (b.getButtonID().equals("MultiSelectButton")) selectButton = (BaseButton) b;
            if (b.getButtonID().equals("DeleteNodeButton")) moveButton = (BaseButton) b;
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
        assertTrue(tooltip, tooltip.contains("drag an area"));
        assertTrue("the shape is chosen in the Tool panel", tooltip.contains("Tool panel"));
    }

    @Test
    public void infoTextExplainsSelectionMode() {
        String info = selectButton.getInfoText();
        assertTrue(info, info.startsWith("Selection mode"));
        assertTrue(info, info.contains("Tool panel"));
        assertFalse(info, info.contains("Right click this button"));
    }
}
