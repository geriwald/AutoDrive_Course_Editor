package AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel;

import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.EditorXML.GRID_TYPE;
import AutoDriveEditor.XMLConfig.EditorXML.MapInfoStore;

import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.GUI.MapPanel.*;
import static AutoDriveEditor.XMLConfig.EditorXML.knownMapList;

/**
 * The grid: one size in metres, used to draw it and to snap to it, and whether it is shown.
 * The Grid dropdown of the Action Bar sets both; the size is remembered per map.
 */
public final class GridSize {

    public static final float MIN = 0.5f;
    public static final float MAX = 50f;

    private static final List<Runnable> listeners = new ArrayList<>();

    private GridSize() {}

    public static float clamp(float metres) {
        return Math.max(MIN, Math.min(MAX, metres));
    }

    /** @return the current grid size in metres */
    public static float size() {
        return gridSpacingX;
    }

    /** Sets a square grid of that size, remembers it for the loaded map and tells the dropdown. */
    public static void applySize(float metres) {
        float size = clamp(metres);
        // the sizes of the old presets keep their type, so older configs read the same
        GRID_TYPE type = size == 1f ? GRID_TYPE.GRID_1x1 : size == 2f ? GRID_TYPE.GRID_2x2 : size == 4f ? GRID_TYPE.GRID_4x4 : GRID_TYPE.GRID_CUSTOM;
        EditorXML.gridType = type;
        gridSpacingX = size;
        gridSpacingY = size;
        for (MapInfoStore store : knownMapList) {
            if (store.getMapName().equals(RoadMap.mapName)) {
                store.setGridSettings(type, size, size, gridSubDivisions);
                break;
            }
        }
        fireChanged();
    }

    public static void setShowGrid(boolean show) {
        EditorXML.bShowGrid = show;
        fireChanged();
    }

    public static void addListener(Runnable listener) {
        listeners.add(listener);
    }

    /** Tells the dropdown that the grid changed, e.g. when a map is loaded. */
    public static void fireChanged() {
        for (Runnable r : new ArrayList<>(listeners)) r.run();
    }

    static void clearListenersForTests() {
        listeners.clear();
    }
}
