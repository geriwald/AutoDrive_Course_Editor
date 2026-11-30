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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import static AutoDriveEditor.AutoDriveEditor.buttonManager;
import static org.junit.Assert.*;

public class ToolbarOptionCTest {

    private static Toolbar toolbar;
    private static final List<BaseButton> nodeButtons = new ArrayList<>();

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
        EditorXML.bToolbarLabels = false;

        JRootPane root = new JRootPane();
        AutoDriveEditor.editorSplitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        AutoDriveEditor.editorSplitPane.setTopComponent(new MapPanel());
        root.getContentPane().add(AutoDriveEditor.editorSplitPane);
        toolbar = new Toolbar();
        nodeButtons.addAll(toolbar.getToolbarButtons().subList(0, 10));
    }

    @Before
    public void iconsOnly() {
        if (toolbar.getLabelToggle().isSelected()) toolbar.getLabelToggle().doClick();
        layout(toolbar);
    }

    private static void layout(Container c) {
        c.setSize(c.getPreferredSize());
        c.doLayout();
        for (Component child : c.getComponents()) if (child instanceof Container) layout((Container) child);
    }

    private static int y(int i) { return nodeButtons.get(i).getButton().getY(); }

    private static BaseButton byId(String id) {
        for (BaseButton b : toolbar.getToolbarButtons()) if (b.getButtonID().equals(id)) return b;
        throw new AssertionError("no button " + id);
    }

    private static String rowText(String id) { return byId(id).getButton().getText(); }

    @Test
    public void defaultIsIconsOnlyFourPerRow() {
        assertFalse(EditorXML.bToolbarLabels);
        for (BaseButton b : nodeButtons) assertTrue(b.getButton().getText() == null || b.getButton().getText().isEmpty());
        assertEquals(y(0), y(3));
        assertTrue(y(4) > y(3));
    }

    @Test
    public void toggleShowsOneLabelledRowPerTool() {
        toolbar.getLabelToggle().doClick();
        layout(toolbar);
        assertTrue(EditorXML.bToolbarLabels);
        assertTrue(y(1) > y(0));
        String move = nodeButtons.get(0).getButton().getText();
        assertTrue(move, move.contains(">Move<"));
        assertTrue(move, move.contains(">M<"));
        assertEquals(18, nodeButtons.get(0).getButton().getIcon().getIconHeight());
    }

    @Test
    public void toggleResizesTheToolbarItself() {
        // in the editor the toolbar sits in a layered pane with no layout manager
        int gridWidth = toolbar.getWidth();
        toolbar.getLabelToggle().doClick();
        assertTrue(gridWidth + " -> " + toolbar.getWidth(), toolbar.getWidth() > gridWidth);
        assertEquals(toolbar.getPreferredSize(), toolbar.getSize());
    }

    @Test
    public void toggleBackRestoresTheGrid() {
        toolbar.getLabelToggle().doClick();
        toolbar.getLabelToggle().doClick();
        layout(toolbar);
        assertFalse(EditorXML.bToolbarLabels);
        assertEquals(y(0), y(1));
        assertTrue(nodeButtons.get(0).getButton().getIcon().getIconHeight() > 18);
    }

    @Test
    public void everyToolbarButtonHasAnEnglishShortLabel() {
        ResourceBundle english = ResourceBundle.getBundle("locale.AutoDriveEditor", Locale.US);
        assertEquals(23, toolbar.getToolbarButtons().size());
        for (BaseButton b : toolbar.getToolbarButtons()) {
            assertTrue("toolbar_label_" + b.getButtonID(), english.containsKey("toolbar_label_" + b.getButtonID()));
        }
    }

    @Test
    public void sharedShortcutRowsShowTheCycleInGroupOrder() {
        toolbar.getLabelToggle().doClick();
        assertTrue(rowText("NormalConnectionButton"), rowText("NormalConnectionButton").contains(">L 1/3<"));
        assertTrue(rowText("DualConnectionButton"), rowText("DualConnectionButton").contains(">L 2/3<"));
        assertTrue(rowText("ReverseConnectionButton"), rowText("ReverseConnectionButton").contains(">L 3/3<"));
        assertTrue(rowText("AddPrimaryNodeButton"), rowText("AddPrimaryNodeButton").contains(">N 1/2<"));
        assertTrue(rowText("AddSecondaryNodeButton"), rowText("AddSecondaryNodeButton").contains(">N 2/2<"));
        assertTrue(rowText("MoveNodeButton"), rowText("MoveNodeButton").contains(">M<"));
    }

    @Test
    public void sharedShortcutTooltipExplainsTheCycle() {
        String tooltip = byId("DualConnectionButton").getButton().getToolTipText();
        assertTrue(tooltip, tooltip.contains("Connect \u2192 Dual \u2192 Reverse"));
        assertTrue(tooltip, tooltip.contains("each further press"));
        String move = byId("MoveNodeButton").getButton().getToolTipText();
        assertFalse(move, move.contains("each further press"));
    }

    @Test
    public void labelsAndShortcutsFitTheirColumns() {
        toolbar.getLabelToggle().doClick();
        for (BaseButton b : toolbar.getToolbarButtons()) {
            FontMetrics fm = b.getButton().getFontMetrics(b.getButton().getFont());
            assertTrue(b.getToolbarLabel(), fm.stringWidth(b.getToolbarLabel()) <= BaseButton.ROW_LABEL_WIDTH);
            // the shortcut is right-aligned: keep a 6 px gap after the label column
            assertTrue(b.getRowShortcut(), fm.stringWidth(b.getRowShortcut()) <= BaseButton.ROW_SHORTCUT_WIDTH - 6);
        }
    }

    @Test
    public void toolbarKeepsAMarginFromTheMapEdge() {
        assertTrue("x " + toolbar.getX(), toolbar.getX() >= 6);
        assertTrue("y " + toolbar.getY(), toolbar.getY() >= 6);
    }
}
