package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Listeners.MouseGestures;
import AutoDriveEditor.XMLConfig.EditorXML;

import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;

/**
 * The Mouse section rows. This is the single place that describes what the mouse does
 * on the map: update it when the mouse rules in {@link MouseGestures} change.
 */
public final class MouseControls {

    private MouseControls() {}

    /** @return the rows for the current settings; the Help panel shows these */
    public static List<GestureRow> currentRows() {
        return rows(EditorXML.bMiddleMouseMove);
    }

    /**
     * The mouse in every tool (spec 6.2). The pan row follows {@link MouseGestures#panButton(boolean)},
     * the rule the map itself uses: a right drag moves the node under it, and off the nodes pans,
     * or selects an area when the middle button pans.
     *
     * @param middleMouseMove the "Pan the map with the middle button" setting
     */
    public static List<GestureRow> rows(boolean middleMouseMove) {
        boolean middlePans = middlePans(middleMouseMove);
        List<GestureRow> rows = new ArrayList<>();
        rows.add(new GestureRow(LEFT_CLICK, "help_mouse_left_click"));
        rows.add(new GestureRow(LEFT_DRAG, "help_mouse_left_drag_select"));
        rows.add(new GestureRow(RIGHT_DRAG, middlePans ? "help_mouse_right_drag_node_middle" : "help_mouse_right_drag_node"));
        if (middlePans) rows.add(new GestureRow(MIDDLE_DRAG, "help_mouse_pan"));
        rows.add(new GestureRow(RIGHT_CLICK, "help_mouse_right_click"));
        rows.add(new GestureRow(WHEEL, "help_mouse_wheel_zoom"));
        rows.add(new GestureRow(WHEEL, "help_mouse_ctrl_wheel_spacing", "Ctrl"));
        return rows;
    }

    /** @return true when the middle button pans, so a right drag off the nodes selects */
    public static boolean middlePans(boolean middleMouseMove) {
        return MouseGestures.panButton(middleMouseMove) == MouseGestures.MouseButton.MIDDLE;
    }

    /** @return the locale key of the phrase that tells how to area-select, used by the tool steps */
    public static String areaSelectPhraseKey(boolean middleMouseMove) {
        return "help_select_phrase";
    }
}
