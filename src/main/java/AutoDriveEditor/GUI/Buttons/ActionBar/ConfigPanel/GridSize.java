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
 * The one grid size, used to draw the grid and to snap to it. The Show grid and the Grid snap
 * dropdowns both set it here; it is remembered per map.
 */
public final class GridSize {

    public static final class Value {
        public final GRID_TYPE type;
        public final float x, y;
        public final int subdivisions;

        Value(GRID_TYPE type, float x, float y, int subdivisions) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.subdivisions = subdivisions;
        }
    }

    private static final List<Runnable> listeners = new ArrayList<>();

    private GridSize() {}

    /** @return a square preset grid (1x1, 2x2, 4x4) without subdivisions */
    public static Value preset(GRID_TYPE type) {
        int size = type == GRID_TYPE.GRID_4x4 ? 4 : type == GRID_TYPE.GRID_2x2 ? 2 : 1;
        return new Value(type, size, size, 1);
    }

    /** @return a custom grid from the X, Y and subdivision fields; an empty field counts as 1 */
    public static Value custom(String x, String y, String subdivisions) {
        return new Value(GRID_TYPE.GRID_CUSTOM, parse(x), parse(y), (int) parse(subdivisions));
    }

    private static float parse(String text) {
        return text == null || text.trim().isEmpty() ? 1 : Float.parseFloat(text.trim());
    }

    public static Value current() {
        return new Value(EditorXML.gridType, gridSpacingX, gridSpacingY, gridSubDivisions);
    }

    /** Sets the grid size, remembers it for the loaded map and tells the dropdowns. */
    public static void apply(Value v) {
        EditorXML.gridType = v.type;
        gridSpacingX = v.x;
        gridSpacingY = v.y;
        gridSubDivisions = v.subdivisions;
        for (MapInfoStore store : knownMapList) {
            if (store.getMapName().equals(RoadMap.mapName)) {
                store.setGridSettings(v.type, v.x, v.y, v.subdivisions);
                break;
            }
        }
        fireChanged();
    }

    public static void addListener(Runnable listener) {
        listeners.add(listener);
    }

    /** Tells the dropdowns that the grid size changed, e.g. when a map is loaded. */
    public static void fireChanged() {
        for (Runnable r : new ArrayList<>(listeners)) r.run();
    }

    static void clearListenersForTests() {
        listeners.clear();
    }
}
