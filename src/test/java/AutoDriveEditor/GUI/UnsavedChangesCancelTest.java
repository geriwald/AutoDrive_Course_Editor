package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Menus.FileMenu.OpenConfigMenu;
import AutoDriveEditor.GUI.Menus.FileMenu.RecentFilesMenu;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.GameXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.io.File;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntSupplier;

import static org.junit.Assert.*;

/** Exit, Open and Open Recent ask Save / Don't save / Cancel; Cancel keeps the config as it is. */
public class UnsavedChangesCancelTest {

    private IntSupplier savedAsk;
    private Runnable savedSave;
    private final AtomicInteger asked = new AtomicInteger();
    private final AtomicInteger saved = new AtomicInteger();
    private final AtomicInteger shutDown = new AtomicInteger();
    private RoadMap map;
    private final File configA = new File("/nowhere/A/AutoDrive_config.xml");

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedAsk = MapPanel.askToSave;
        savedSave = MapPanel.saveConfig;
        MapPanel.askToSave = () -> { asked.incrementAndGet(); return JOptionPane.CANCEL_OPTION; };
        MapPanel.saveConfig = () -> { saved.incrementAndGet(); MapPanel.setStale(false); };
        map = new RoadMap();
        AutoDriveEditor.getMapPanel().setRoadMap(map);
        GameXML.xmlConfigFile = configA;
        MapPanel.configType = MapPanel.CONFIG_SAVEGAME;
        MapPanel.setStale(true);
    }

    @After
    public void tearDown() {
        MapPanel.askToSave = savedAsk;
        MapPanel.saveConfig = savedSave;
        AutoDriveEditor.getMapPanel().setRoadMap(null);
        GameXML.xmlConfigFile = null;
        MapPanel.stale = false;
    }

    @Test
    public void cancelStopsAndKeepsTheChanges() {
        assertFalse(MapPanel.confirmUnsavedChanges());
        assertEquals(1, asked.get());
        assertEquals(0, saved.get());
        assertTrue(MapPanel.isStale());
    }

    @Test
    public void closingTheQuestionIsCancel() {
        MapPanel.askToSave = () -> JOptionPane.CLOSED_OPTION;
        assertFalse(MapPanel.confirmUnsavedChanges());
        assertTrue(MapPanel.isStale());
    }

    @Test
    public void dontSaveGoesOnWithoutSaving() {
        MapPanel.askToSave = () -> JOptionPane.NO_OPTION;
        assertTrue(MapPanel.confirmUnsavedChanges());
        assertEquals(0, saved.get());
    }

    @Test
    public void saveSavesThenGoesOn() {
        MapPanel.askToSave = () -> JOptionPane.YES_OPTION;
        assertTrue(MapPanel.confirmUnsavedChanges());
        assertEquals(1, saved.get());
    }

    @Test
    public void aFailedSaveStops() {
        MapPanel.askToSave = () -> JOptionPane.YES_OPTION;
        MapPanel.saveConfig = saved::incrementAndGet;
        assertFalse(MapPanel.confirmUnsavedChanges());
        assertTrue(MapPanel.isStale());
    }

    @Test
    public void nothingIsAskedWithoutUnsavedChanges() {
        MapPanel.setStale(false);
        assertTrue(MapPanel.confirmUnsavedChanges());
        assertEquals(0, asked.get());
    }

    @Test
    public void cancelOnExitKeepsTheEditorOpen() {
        assertFalse(AutoDriveEditor.windowClosing(shutDown::incrementAndGet));
        assertEquals(1, asked.get());
        assertEquals("no shutdown", 0, shutDown.get());
        assertSame(map, MapPanel.roadMap);
    }

    @Test
    public void dontSaveOnExitShutsDown() {
        MapPanel.askToSave = () -> JOptionPane.NO_OPTION;
        assertTrue(AutoDriveEditor.windowClosing(shutDown::incrementAndGet));
        assertEquals(1, shutDown.get());
    }

    @Test
    public void cancelOnOpenShowsNoFileChooserAndKeepsTheConfig() {
        // headless: reaching the file chooser would throw
        OpenConfigMenu.chooseAndOpenConfig();
        assertEquals(1, asked.get());
        assertSame(map, MapPanel.roadMap);
        assertSame(configA, GameXML.xmlConfigFile);
        assertTrue(MapPanel.isStale());
    }

    @Test
    public void cancelOnOpenRecentKeepsTheConfig() {
        RecentFilesMenu.openRecentConfig("/nowhere/B/AutoDrive_config.xml", MapPanel.CONFIG_SAVEGAME);
        assertEquals(1, asked.get());
        assertSame(map, MapPanel.roadMap);
        assertSame(configA, GameXML.xmlConfigFile);
        assertTrue(MapPanel.isStale());
    }
}
