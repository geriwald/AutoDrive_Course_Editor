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
        Toolbar.setSimplifiedAlignment(true);
        assertTrue(EditorXML.bSimplifiedAlignment);
        assertFalse(byId("HorizontalAlignButton").getButton().isVisible());
        assertFalse(byId("VerticalAlignButton").getButton().isVisible());
        assertEquals("Align", byId("LineAlignButton").getToolbarLabel());
        assertEquals("Fix height", byId("DepthAlignButton").getToolbarLabel());
        assertTrue(byId("DepthAlignButton").getButton().getText().contains(">Fix height<"));
        assertEquals(toolbar.getPreferredSize(), toolbar.getSize());
    }

    @Test
    public void turningItOffBringsEverythingBack() {
        Toolbar.setSimplifiedAlignment(true);
        Toolbar.setSimplifiedAlignment(false);
        assertTrue(byId("HorizontalAlignButton").getButton().isVisible());
        assertTrue(byId("LineAlignButton").getButton().getText().contains(">Align line<"));
    }

    @Test
    public void hidingTheActiveAxisToolDeselectsIt() {
        ButtonManager.currentButton = byId("VerticalAlignButton").buttonNode;
        Toolbar.setSimplifiedAlignment(true);
        assertNull(AutoDriveEditor.buttonManager.getCurrentButton());
    }

    @Test
    public void simplifiedLabelsFitTheirColumn() {
        Toolbar.setSimplifiedAlignment(true);
        for (String id : new String[]{"LineAlignButton", "DepthAlignButton"}) {
            BaseButton b = byId(id);
            FontMetrics fm = b.getButton().getFontMetrics(b.getButton().getFont());
            assertTrue(id, fm.stringWidth(b.getToolbarLabel()) <= BaseButton.ROW_LABEL_WIDTH);
        }
    }
}
