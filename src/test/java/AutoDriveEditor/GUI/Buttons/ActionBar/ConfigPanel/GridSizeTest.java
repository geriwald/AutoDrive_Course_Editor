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

    @Before
    public void save() {
        x = MapPanel.gridSpacingX;
        y = MapPanel.gridSpacingY;
        s = MapPanel.gridSubDivisions;
        type = EditorXML.gridType;
        map = RoadMap.mapName;
        GridSize.clearListenersForTests();
    }

    @After
    public void restore() {
        MapPanel.gridSpacingX = x;
        MapPanel.gridSpacingY = y;
        MapPanel.gridSubDivisions = s;
        EditorXML.gridType = type;
        RoadMap.mapName = map;
        EditorXML.knownMapList.removeIf(m -> m.getMapName().equals("GridSizeTestMap"));
        GridSize.clearListenersForTests();
    }

    @Test
    public void presetsAreSquareGridsWithoutSubdivisions() {
        GridSize.Value v = GridSize.preset(GRID_2x2);
        assertEquals(GRID_2x2, v.type);
        assertEquals(2f, v.x, 0);
        assertEquals(2f, v.y, 0);
        assertEquals(1, v.subdivisions);
        assertEquals(4f, GridSize.preset(GRID_4x4).x, 0);
        assertEquals(1f, GridSize.preset(GRID_1x1).y, 0);
    }

    @Test
    public void customValuesAreParsedAndEmptyFieldsFallBackToOne() {
        GridSize.Value v = GridSize.custom("8", "4.5", "3");
        assertEquals(GRID_CUSTOM, v.type);
        assertEquals(8f, v.x, 0);
        assertEquals(4.5f, v.y, 0);
        assertEquals(3, v.subdivisions);
        GridSize.Value empty = GridSize.custom("", null, " ");
        assertEquals(1f, empty.x, 0);
        assertEquals(1f, empty.y, 0);
        assertEquals(1, empty.subdivisions);
    }

    @Test
    public void applyingSetsTheOneGridUsedByDisplayAndSnapAndTellsThePanels() {
        int[] heard = {0};
        GridSize.addListener(() -> heard[0]++);
        GridSize.apply(GridSize.custom("6", "3", "2"));
        assertEquals(6f, MapPanel.gridSpacingX, 0);
        assertEquals(3f, MapPanel.gridSpacingY, 0);
        assertEquals(2, MapPanel.gridSubDivisions);
        assertEquals(GRID_CUSTOM, EditorXML.gridType);
        assertEquals(1, heard[0]);
        GridSize.Value current = GridSize.current();
        assertEquals(6f, current.x, 0);
        assertEquals(GRID_CUSTOM, current.type);
    }

    @Test
    public void applyingRemembersTheSizeForTheLoadedMap() {
        RoadMap.mapName = "GridSizeTestMap";
        MapInfoStore store = new MapInfoStore("GridSizeTestMap", 1, 2, GRID_1x1, 1, 1, 1, 30);
        EditorXML.knownMapList.add(store);
        GridSize.apply(GridSize.preset(GRID_4x4));
        assertEquals(GRID_4x4, store.getGridType());
        assertEquals(4f, store.getGridX(), 0);
    }
}
