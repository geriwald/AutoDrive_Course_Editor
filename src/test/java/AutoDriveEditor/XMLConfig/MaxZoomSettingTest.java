package AutoDriveEditor.XMLConfig;

import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;

import static org.junit.Assert.*;

/** The maximum zoom is one editor setting: a map loaded later, or an old per-map key, never replaces it. */
public class MaxZoomSettingTest {

    private static final String MAP = "MaxZoomTestMap";

    private int savedMaxZoom;
    private double savedZoom;
    private float savedNodeSize, savedGridX, savedGridY;
    private int savedGridSub;
    private EditorXML.GRID_TYPE savedGridType;
    private String savedMapName;

    @Before
    public void save() {
        savedMaxZoom = EditorXML.maxZoomLevel;
        savedZoom = MapPanel.zoomLevel;
        savedNodeSize = EditorXML.nodeSize;
        savedGridType = EditorXML.gridType;
        savedGridX = EditorXML.gridCustomX;
        savedGridY = EditorXML.gridCustomY;
        savedGridSub = EditorXML.gridCustomSubDivisions;
        savedMapName = RoadMap.mapName;
        // the saved config holds the key bindings, run alone this test has none yet
        if (ShortcutManager.getAllShortcuts() == null) {
            new ShortcutManager();
            ShortcutManager.addAllDefaultShortcuts();
        }
    }

    @After
    public void restore() {
        EditorXML.maxZoomLevel = savedMaxZoom;
        MapPanel.zoomLevel = savedZoom;
        EditorXML.nodeSize = savedNodeSize;
        EditorXML.gridType = savedGridType;
        EditorXML.gridCustomX = savedGridX;
        EditorXML.gridCustomY = savedGridY;
        EditorXML.gridCustomSubDivisions = savedGridSub;
        RoadMap.mapName = savedMapName;
        EditorXML.knownMapList.removeIf(m -> m.getMapName().equals(MAP));
    }

    private Document fixture() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/config-fixtures/EditorConfig-max-zoom-per-map.xml")) {
            return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(in);
        }
    }

    private static int globalMaxZoom(Document doc) {
        Element root = doc.getDocumentElement();
        NodeList all = root.getElementsByTagName("MaxZoomLevel");
        for (int i = 0; i < all.getLength(); i++) {
            if (all.item(i).getParentNode() == root) return Integer.parseInt(all.item(i).getTextContent().trim());
        }
        fail("no global <MaxZoomLevel>");
        return -1;
    }

    /** Startup then loading a map, as the editor does: global settings, known maps, then the map's own settings. */
    private static void startAndLoadMap(Document config) {
        EditorXML.maxZoomLevel = globalMaxZoom(config);
        EditorXML.readKnownMapSettings(config);
        RoadMap.mapName = MAP;
        EditorXML.checkStoredMapInfoFor(MAP);
    }

    @Test
    public void theGlobalSettingWinsOverAnOldPerMapValueWhenTheMapIsLoaded() throws Exception {
        startAndLoadMap(fixture());
        assertEquals(250, EditorXML.maxZoomLevel);
    }

    @Test
    public void theValueSetByTheUserIsSavedAndKeptAfterARestart() throws Exception {
        startAndLoadMap(fixture());
        EditorXML.maxZoomLevel = 120; // what the Max zoom spinner of the Editor tab does

        Document saved = EditorXML.buildConfigDocument();
        assertEquals(120, globalMaxZoom(saved));

        EditorXML.knownMapList.removeIf(m -> m.getMapName().equals(MAP));
        EditorXML.maxZoomLevel = 30;
        startAndLoadMap(saved);
        assertEquals(120, EditorXML.maxZoomLevel);
    }

    @Test
    public void theMapBlocksNoLongerCarryAMaxZoom() throws Exception {
        startAndLoadMap(fixture());
        Document saved = EditorXML.buildConfigDocument();
        NodeList maps = saved.getElementsByTagName("Map");
        assertTrue("the test map is saved", maps.getLength() > 0);
        for (int i = 0; i < maps.getLength(); i++) {
            assertEquals(0, ((Element) maps.item(i)).getElementsByTagName("MaxZoomLevel").getLength());
        }
    }

    @Test
    public void theOtherPerMapSettingsStillApply() throws Exception {
        startAndLoadMap(fixture());
        assertEquals(255.0, EditorXML.getStoredHeightScaleFor(MAP), 1e-9);
        assertEquals(EditorXML.GRID_TYPE.GRID_2x2, EditorXML.gridType);
    }
}
