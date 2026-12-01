package AutoDriveEditor.GUI.View;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.IconManager;
import AutoDriveEditor.XMLConfig.EditorXML;
import net.miginfocom.swing.MigLayout;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;

import static org.junit.Assert.*;

/**
 * The right dock column takes room only while a panel is docked in it: with every panel floating
 * or closed the map gets the whole width, and docking one back brings the column back at its width.
 */
public class DockColumnCollapseTest {

    private static final int WINDOW_WIDTH = 1200;

    private boolean toolShown, legendShown, toolFloating, legendFloating;
    private JPanel host, map;

    @BeforeClass
    public static void setUpClass() {
        System.setProperty("java.awt.headless", "true");
        LocaleManager.setLocale();
        if (AutoDriveEditor.iconManager == null) AutoDriveEditor.iconManager = new IconManager();
    }

    @Before
    public void setUp() {
        toolShown = EditorXML.toolPanelState.visible;
        legendShown = EditorXML.legendPanelState.visible;
        toolFloating = EditorXML.toolPanelState.floating;
        legendFloating = EditorXML.legendPanelState.floating;
        ViewState.clearForTests();

        // the editor's content pane: the map grows, the dock column docks east
        host = new JPanel(new MigLayout("insets 0 0 0 0"));
        map = new JPanel();
        host.add(map, "grow, push");
        host.setSize(WINDOW_WIDTH, 800);
        DockablePanel.useDockHostForTests(host);
        ViewState.setConfigLoaded(true);

        EditorXML.toolPanelState.floating = false;
        EditorXML.legendPanelState.floating = false;
        EditorXML.toolPanelState.visible = false;
        EditorXML.legendPanelState.visible = false;
        new DockablePanel(ViewItem.TOOL_PANEL, "panel_tool_title", EditorXML.toolPanelState, false, new JPanel());
        new DockablePanel(ViewItem.LEGEND_PANEL, "panel_legend_title", EditorXML.legendPanelState, false, new JPanel());
    }

    @After
    public void tearDown() {
        DockablePanel.useDockHostForTests(null);
        ViewState.clearForTests();
        EditorXML.toolPanelState.visible = toolShown;
        EditorXML.legendPanelState.visible = legendShown;
        EditorXML.toolPanelState.floating = toolFloating;
        EditorXML.legendPanelState.floating = legendFloating;
    }

    private static void layout(Container c) {
        c.doLayout();
        for (Component ch : c.getComponents()) if (ch instanceof Container) layout((Container) ch);
    }

    /** @return the width the dock column takes in the window, 0 when it is gone */
    private int columnWidth() {
        layout(host);
        int width = 0;
        for (Component c : host.getComponents()) if (c != map && c.isVisible()) width += c.getWidth();
        return width;
    }

    private int mapWidth() {
        layout(host);
        return map.getWidth();
    }

    @Test
    public void aDockedPanelGivesTheColumnItsWidth() {
        ViewState.setShown(ViewItem.TOOL_PANEL, true);
        assertEquals(DockablePanel.DOCK_WIDTH, columnWidth());
        assertEquals(WINDOW_WIDTH - DockablePanel.DOCK_WIDTH, mapWidth());
    }

    @Test
    public void withNoDockedPanelTheMapTakesTheWholeWidth() {
        ViewState.setShown(ViewItem.TOOL_PANEL, true);
        ViewState.setShown(ViewItem.LEGEND_PANEL, true);
        ViewState.setShown(ViewItem.TOOL_PANEL, false);
        ViewState.setShown(ViewItem.LEGEND_PANEL, false);

        assertEquals(0, columnWidth());
        assertEquals(WINDOW_WIDTH, mapWidth());
        assertEquals("nothing but the map is left in the window", 1, host.getComponentCount());
    }

    @Test
    public void closingTheLastDockedPanelCollapsesTheColumn() {
        ViewState.setShown(ViewItem.TOOL_PANEL, true);
        ViewState.setShown(ViewItem.LEGEND_PANEL, true);
        ViewState.setShown(ViewItem.LEGEND_PANEL, false);
        assertEquals("one panel is still docked", DockablePanel.DOCK_WIDTH, columnWidth());

        ViewState.setShown(ViewItem.TOOL_PANEL, false);
        assertEquals(0, columnWidth());
        assertEquals(WINDOW_WIDTH, mapWidth());
    }

    @Test
    public void dockingAPanelBackRestoresTheColumnWidth() {
        ViewState.setShown(ViewItem.TOOL_PANEL, true);
        ViewState.setShown(ViewItem.TOOL_PANEL, false);
        assertEquals(WINDOW_WIDTH, mapWidth());

        ViewState.setShown(ViewItem.LEGEND_PANEL, true);
        assertEquals(DockablePanel.DOCK_WIDTH, columnWidth());
        assertEquals(WINDOW_WIDTH - DockablePanel.DOCK_WIDTH, mapWidth());
    }
}
