package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;
import AutoDriveEditor.GUI.Menus.EditMenu.RedoMenu;
import AutoDriveEditor.GUI.Menus.EditMenu.UndoMenu;
import AutoDriveEditor.GUI.Menus.FileMenu.CloseConfigMenu;
import AutoDriveEditor.GUI.Menus.FileMenu.SaveAsConfigMenu;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.GameXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntSupplier;

import static org.junit.Assert.*;

/** File > Close: back to the start page, as at start-up, after asking about unsaved changes. */
public class CloseConfigTest {

    private static final double SCALE = 0.2;

    private IntSupplier savedAsk;
    private Runnable savedSave;
    private boolean savedGrid, savedNodeSnap;
    private ToolSettings.Shape savedShape;
    private final AtomicInteger asked = new AtomicInteger();
    private final AtomicInteger saved = new AtomicInteger();
    private MapNode a, b;

    @Before
    public void setUp() {
        SharedToolbar.get();
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        savedAsk = CloseConfigMenu.askToSave;
        savedSave = CloseConfigMenu.save;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedShape = ToolSettings.getShape();
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bNodeSnapEnabled = false;
        ToolSettings.setShape(ToolSettings.Shape.STRAIGHT);
        CloseConfigMenu.askToSave = () -> { asked.incrementAndGet(); return JOptionPane.NO_OPTION; };
        CloseConfigMenu.save = () -> { saved.incrementAndGet(); MapPanel.setStale(false); };
        loadConfigA();
    }

    @After
    public void tearDown() {
        LinkButton.cancelPending();
        AutoDriveEditor.buttonManager.deSelectAll();
        CloseConfigMenu.askToSave = savedAsk;
        CloseConfigMenu.save = savedSave;
        EditorXML.bGridSnapEnabled = savedGrid;
        EditorXML.bNodeSnapEnabled = savedNodeSnap;
        ToolSettings.setShape(savedShape);
        AutoDriveEditor.getMapPanel().setRoadMap(null);
        MapImage.pdaImage = null;
        MapImage.heightMapImage = null;
        MapPanel.stale = false;
        GameXML.xmlConfigFile = null;
        MapPanel.zoomLevel = 1;
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        ConnectionSelectBaseButton.connectionsList.clear();
    }

    /** What a config load leaves behind, plus an edit, a selection and a pending link. */
    private void loadConfigA() {
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapImage.heightMapImage = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        RoadMap map = new RoadMap();
        RoadMap.mapName = "MapA";
        AutoDriveEditor.getMapPanel().setRoadMap(map);
        GameXML.xmlConfigFile = new File("/nowhere/A/AutoDrive_config.xml");
        MapPanel.configType = MapPanel.CONFIG_SAVEGAME;
        MapPanel.zoomLevel = 4 / SCALE;
        MapPanel.nodeSizeScaledHalf = 4;
        AutoDriveEditor.changeManager.clear();
        SaveAsConfigMenu.menu_SaveConfigAs.setEnabled(true);
        a = node(1, -20, 0);
        b = node(2, 20, 0);
        // an edit in the undo history
        AutoDriveEditor.changeManager.addChangeable(new ChangeManager.Changeable() {
            public void undo() {}
            public void redo() {}
        });
        MapPanel.setStale(true);
        // a pending link in the Link tool
        LinkButton link = (LinkButton) SharedToolbar.byId("LinkButton");
        link.getButton().setEnabled(true);
        AutoDriveEditor.buttonManager.makeCurrent(link.buttonNode);
        MouseListener mouse = new MouseListener();
        click(mouse, a);
        click(mouse, b);
        assertEquals(1, LinkButton.pendingCount());
        // and a selection
        MultiSelectManager.selectOnly(Collections.singletonList(a));
        assertFalse(MultiSelectManager.multiSelectList.isEmpty());
    }

    private static MapNode node(int id, double x, double z) {
        MapNode n = new MapNode(id, x * SCALE, 0, z * SCALE, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    private static void click(MouseListener mouse, MapNode n) {
        Point p = MapPanel.worldPosToScreenPos(n.x, n.z);
        Component c = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    @Test
    public void theMenuItemIsCloseWithCtrlWAndOnlyEnabledWithAConfig() {
        JMenuItem item = CloseConfigMenu.menu_CloseConfig;
        assertEquals("Close", item.getText());
        assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_W, InputEvent.CTRL_DOWN_MASK), item.getAccelerator());
        assertTrue("a config is loaded", item.isEnabled());
        MapPanel.setStale(false);
        assertTrue(CloseConfigMenu.closeConfig());
        assertFalse("nothing to close on the start page", item.isEnabled());
    }

    @Test
    public void closingReturnsToTheStartPage() {
        MapPanel.setStale(false);
        assertTrue(ViewState.isConfigLoaded());
        assertTrue(CloseConfigMenu.closeConfig());
        assertEquals("no question without unsaved changes", 0, asked.get());
        // setRoadMap(null) is what shows the start page, the same call that hides it on a load
        assertNull(MapPanel.roadMap);
        assertNull(GameXML.xmlConfigFile);
        assertFalse(ViewState.isConfigLoaded());
        assertFalse("the Tool panel is off the start page", ViewState.isDisplayed(ViewItem.TOOL_PANEL));
        assertFalse(SaveAsConfigMenu.menu_SaveConfigAs.isEnabled());
    }

    @Test
    public void unsavedChangesAskAndCancelKeepsTheConfig() {
        CloseConfigMenu.askToSave = () -> { asked.incrementAndGet(); return JOptionPane.CANCEL_OPTION; };
        assertFalse(CloseConfigMenu.closeConfig());
        assertEquals(1, asked.get());
        assertEquals(0, saved.get());
        assertNotNull(MapPanel.roadMap);
        assertTrue(MapPanel.isStale());
        assertEquals(1, LinkButton.pendingCount());
        assertTrue(ViewState.isConfigLoaded());
    }

    @Test
    public void closingTheQuestionIsCancelToo() {
        CloseConfigMenu.askToSave = () -> JOptionPane.CLOSED_OPTION;
        assertFalse(CloseConfigMenu.closeConfig());
        assertNotNull(MapPanel.roadMap);
    }

    @Test
    public void dontSaveClosesWithoutSaving() {
        assertTrue(CloseConfigMenu.closeConfig());
        assertEquals(1, asked.get());
        assertEquals(0, saved.get());
        assertNull(MapPanel.roadMap);
        assertFalse(MapPanel.isStale());
    }

    @Test
    public void saveSavesThenCloses() {
        CloseConfigMenu.askToSave = () -> JOptionPane.YES_OPTION;
        assertTrue(CloseConfigMenu.closeConfig());
        assertEquals(1, saved.get());
        assertNull(MapPanel.roadMap);
    }

    @Test
    public void aFailedSaveKeepsTheConfigOpen() {
        CloseConfigMenu.askToSave = () -> JOptionPane.YES_OPTION;
        CloseConfigMenu.save = saved::incrementAndGet;
        assertFalse(CloseConfigMenu.closeConfig());
        assertEquals(1, saved.get());
        assertNotNull(MapPanel.roadMap);
    }

    @Test
    public void closingLeavesNothingOfTheConfigBehind() {
        assertTrue(CloseConfigMenu.closeConfig());
        assertTrue("selection", MultiSelectManager.multiSelectList.isEmpty());
        assertFalse("undo", AutoDriveEditor.changeManager.canUndo());
        assertFalse("redo", AutoDriveEditor.changeManager.canRedo());
        assertEquals("pending links", 0, LinkButton.pendingCount());
        assertFalse(LinkButton.isDrawing());
        assertTrue("network", RoadMap.networkNodesList.isEmpty());
        assertNull(RoadMap.mapName);
        assertNull("map image", MapImage.pdaImage);
        assertNull(MapImage.mapPanelImage);
        assertNull("heightmap", MapImage.heightMapImage);
        assertTrue("the Select tool, as at start-up", AutoDriveEditor.buttonManager.getCurrentButton() instanceof MultiSelectButton);
        assertFalse(UndoMenu.menu_Undo.isEnabled());
        assertFalse(RedoMenu.menu_Redo.isEnabled());
    }

    @Test
    public void aConfigLoadedAfterACloseStartsClean() {
        assertTrue(CloseConfigMenu.closeConfig());
        // config B, as loadGameConfig sets it
        AutoDriveEditor.getMapPanel().setRoadMap(new RoadMap());
        MapNode other = node(7, 0, 0);
        AutoDriveEditor.changeManager.clear();
        assertTrue(CloseConfigMenu.menu_CloseConfig.isEnabled());
        assertTrue(ViewState.isConfigLoaded());
        assertEquals(Collections.singletonList(other), RoadMap.networkNodesList);
        assertTrue(MultiSelectManager.multiSelectList.isEmpty());
        assertFalse(AutoDriveEditor.changeManager.canUndo());
        assertFalse("nothing of A to redo on B", AutoDriveEditor.changeManager.canRedo());
        assertEquals(0, LinkButton.pendingCount());
    }
}
