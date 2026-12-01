package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.*;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;

import static org.junit.Assert.*;

public class ToolbarSimplifiedAlignmentTest {

    private static Toolbar toolbar;

    @BeforeClass
    public static void buildToolbar() {
        toolbar = SharedToolbar.get();
    }

    @Before
    public void labelledRows() {
        SharedToolbar.reset();
        toolbar.getLabelToggle().doClick();
    }

    private static BaseButton byId(String id) { return SharedToolbar.byId(id); }

    @Test
    public void offByDefaultShowsEveryAlignTool() {
        assertTrue(byId("HorizontalAlignButton").getButton().isVisible());
        assertTrue(byId("VerticalAlignButton").getButton().isVisible());
        assertEquals("Align line", byId("LineAlignButton").getToolbarLabel());
        assertEquals("Align Z", byId("DepthAlignButton").getToolbarLabel());
    }

    @Test
    public void simplifiedHidesTheAxisToolsAndRenamesTheOthers() {
        Toolbar.setLegacyAlignmentTools(false);
        assertFalse(EditorXML.bLegacyAlignmentTools);
        assertFalse(byId("HorizontalAlignButton").getButton().isVisible());
        assertFalse(byId("VerticalAlignButton").getButton().isVisible());
        assertEquals("Align", byId("LineAlignButton").getToolbarLabel());
        assertFalse("Align Z hides with the axis tools", byId("DepthAlignButton").getButton().isVisible());
        assertTrue(byId("FixHeightButton").getButton().isVisible());
        assertEquals("Fix height", byId("FixHeightButton").getToolbarLabel());
        assertEquals(toolbar.getPreferredSize(), toolbar.getSize());
    }

    @Test
    public void turningItOffBringsEverythingBack() {
        Toolbar.setLegacyAlignmentTools(false);
        Toolbar.setLegacyAlignmentTools(true);
        assertTrue(byId("HorizontalAlignButton").getButton().isVisible());
        assertTrue(byId("DepthAlignButton").getButton().isVisible());
        assertEquals("Align Z", byId("DepthAlignButton").getToolbarLabel());
        assertTrue(byId("LineAlignButton").getButton().getText().contains(">Align line<"));
    }

    @Test
    public void hidingTheActiveAxisToolReturnsToSelect() {
        ButtonManager.currentButton = byId("VerticalAlignButton").buttonNode;
        Toolbar.setLegacyAlignmentTools(false);
        assertSame(byId("MultiSelectButton"), AutoDriveEditor.buttonManager.getCurrentButton());
    }

    @Test
    public void simplifiedLabelsFitTheirColumn() {
        Toolbar.setLegacyAlignmentTools(false);
        for (String id : new String[]{"LineAlignButton", "FixHeightButton"}) {
            BaseButton b = byId(id);
            FontMetrics fm = b.getButton().getFontMetrics(b.getButton().getFont());
            assertTrue(id, fm.stringWidth(b.getToolbarLabel()) <= BaseButton.ROW_LABEL_WIDTH);
        }
    }

    @Test
    public void fixHeightSitsAfterAlignZAndIsGreyedWithoutSelectionOrHeightmap() {
        java.util.List<BaseButton> buttons = toolbar.getToolbarButtons();
        int depth = buttons.indexOf(byId("DepthAlignButton"));
        assertSame(byId("FixHeightButton"), buttons.get(depth + 1));
        MultiSelectManager.clearMultiSelection();
        AutoDriveEditor.buttonManager.enableAllButtons();
        assertFalse(byId("FixHeightButton").getButton().isEnabled());
        assertTrue(byId("FixHeightButton").getToolTip(), byId("FixHeightButton").getToolTip().contains("T"));
    }

    @Test
    public void fixHeightLightsUpWithASelectionAndAHeightmap() {
        java.awt.image.BufferedImage saved = MapImage.heightMapImage;
        try {
            MapImage.heightMapImage = new java.awt.image.BufferedImage(4, 4, java.awt.image.BufferedImage.TYPE_INT_RGB);
            AutoDriveEditor.buttonManager.enableAllButtons();
            MapNode n = new MapNode(1, 0, 0, 0, 0, false);
            MultiSelectManager.addToMultiSelectList(n);
            assertTrue(byId("FixHeightButton").getButton().isEnabled());
            MultiSelectManager.clearMultiSelection();
            assertFalse(byId("FixHeightButton").getButton().isEnabled());
        } finally {
            MapImage.heightMapImage = saved;
        }
    }
}
