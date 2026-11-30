package AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel;

import AutoDriveEditor.GUI.MapPanel;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.EditorXML.MapInfoStore;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static AutoDriveEditor.XMLConfig.EditorXML.GRID_TYPE.*;
import static org.junit.Assert.*;

public class GridSizeTest {

    private float x, y;
    private int s;
    private EditorXML.GRID_TYPE type;
    private String map;
    private boolean show;

    @Before
    public void save() {
        x = MapPanel.gridSpacingX;
        y = MapPanel.gridSpacingY;
        s = MapPanel.gridSubDivisions;
        type = EditorXML.gridType;
        map = RoadMap.mapName;
        show = EditorXML.bShowGrid;
        GridSize.clearListenersForTests();
    }

    @After
    public void restore() {
        MapPanel.gridSpacingX = x;
        MapPanel.gridSpacingY = y;
        MapPanel.gridSubDivisions = s;
        EditorXML.gridType = type;
        RoadMap.mapName = map;
        EditorXML.bShowGrid = show;
        EditorXML.knownMapList.removeIf(m -> m.getMapName().equals("GridSizeTestMap"));
        GridSize.clearListenersForTests();
    }

    @Test
    public void theSizeStaysBetweenHalfAMetreAndFiftyMetres() {
        assertEquals(0.5f, GridSize.clamp(0.1f), 0);
        assertEquals(50f, GridSize.clamp(80f), 0);
        assertEquals(7.5f, GridSize.clamp(7.5f), 0);
    }

    @Test
    public void oneSizeSetsBothAxesForDisplayAndSnap() {
        MapPanel.gridSubDivisions = 3;
        GridSize.applySize(7.5f);
        assertEquals(7.5f, MapPanel.gridSpacingX, 0);
        assertEquals(7.5f, MapPanel.gridSpacingY, 0);
        assertEquals(GRID_CUSTOM, EditorXML.gridType);
        // the subdivisions used by the subdivision snap are kept
        assertEquals(3, MapPanel.gridSubDivisions);
        assertEquals(7.5f, GridSize.size(), 0);
    }

    @Test
    public void theOldPresetSizesKeepTheirPresetType() {
        GridSize.applySize(2f);
        assertEquals(GRID_2x2, EditorXML.gridType);
        GridSize.applySize(4f);
        assertEquals(GRID_4x4, EditorXML.gridType);
        GridSize.applySize(1f);
        assertEquals(GRID_1x1, EditorXML.gridType);
    }

    @Test
    public void applyingRemembersTheSizeForTheLoadedMapAndTellsTheDropdown() {
        int[] heard = {0};
        GridSize.addListener(() -> heard[0]++);
        RoadMap.mapName = "GridSizeTestMap";
        MapInfoStore store = new MapInfoStore("GridSizeTestMap", 1, 2, GRID_1x1, 1, 1, 1, 30);
        EditorXML.knownMapList.add(store);
        GridSize.applySize(10f);
        assertEquals(10f, store.getGridX(), 0);
        assertEquals(10f, store.getGridY(), 0);
        assertEquals(1, heard[0]);
    }

    @Test
    public void showGridIsPartOfTheSameSetting() {
        int[] heard = {0};
        GridSize.addListener(() -> heard[0]++);
        GridSize.setShowGrid(true);
        assertTrue(EditorXML.bShowGrid);
        GridSize.setShowGrid(false);
        assertFalse(EditorXML.bShowGrid);
        assertEquals(2, heard[0]);
    }
}
