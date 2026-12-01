package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.XMLConfig.EditorXML;

import java.util.*;
import java.util.function.Supplier;

import static AutoDriveEditor.GUI.Help.GestureRow.Mouse.*;

/**
 * A tool's controls, as data: the rows of the Help panel's Controls table, and for each state of
 * the tool the rows that apply in it, by meaning key. The Tool panel's gestures bar shows the rows
 * of the current state, and a click on one of them highlights the same row in the Help table.
 */
public final class ToolControls {

    /** The state of a tool that has only one. */
    public static final String ANY = "any";

    private final List<GestureRow> rows;
    private final Map<String, List<GestureRow>> byState;
    private final Supplier<String> state;

    private ToolControls(List<GestureRow> rows, Map<String, List<GestureRow>> byState, Supplier<String> state) {
        this.rows = Collections.unmodifiableList(rows);
        this.byState = byState;
        this.state = state;
    }

    /** @return every row, in the Help table's order */
    public List<GestureRow> rows() { return rows; }

    public Set<String> states() { return Collections.unmodifiableSet(byState.keySet()); }

    public String currentState() {
        String s = state.get();
        return byState.containsKey(s) ? s : byState.keySet().iterator().next();
    }

    /** @return the rows that apply in a state, in the order the gestures bar shows them */
    public List<GestureRow> availableIn(String state) {
        List<GestureRow> list = byState.get(state);
        return list == null ? Collections.emptyList() : Collections.unmodifiableList(list);
    }

    /** @return the rows that apply now */
    public List<GestureRow> available() { return availableIn(currentState()); }

    /** @return the row with this meaning key, or null */
    public GestureRow row(String meaningKey) {
        for (GestureRow r : rows) if (r.meaningKey.equals(meaningKey)) return r;
        return null;
    }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private final List<GestureRow> rows = new ArrayList<>();
        private final Map<String, List<String>> states = new LinkedHashMap<>();
        private Supplier<String> state = () -> ANY;

        public Builder row(GestureRow row) {
            rows.add(row);
            return this;
        }

        public Builder rows(List<GestureRow> more) {
            rows.addAll(more);
            return this;
        }

        /** The rows that apply in a state, by meaning key, in the gestures bar's order. */
        public Builder state(String name, String... meaningKeys) {
            states.put(name, Arrays.asList(meaningKeys));
            return this;
        }

        /** Where the tool's current state comes from; without it the tool's first state is current. */
        public Builder stateFrom(Supplier<String> supplier) {
            state = supplier;
            return this;
        }

        /** @throws IllegalArgumentException when a state names a row the table does not have */
        public ToolControls build() {
            Map<String, GestureRow> byKey = new HashMap<>();
            for (GestureRow r : rows) byKey.put(r.meaningKey, r);
            Map<String, List<GestureRow>> byState = new LinkedHashMap<>();
            if (states.isEmpty()) {
                byState.put(ANY, new ArrayList<>(rows));
                state = () -> ANY;
            }
            for (Map.Entry<String, List<String>> e : states.entrySet()) {
                List<GestureRow> list = new ArrayList<>();
                for (String key : e.getValue()) {
                    GestureRow r = byKey.get(key);
                    if (r == null) throw new IllegalArgumentException("state " + e.getKey() + " names no row " + key);
                    list.add(r);
                }
                byState.put(e.getKey(), list);
            }
            return new ToolControls(rows, byState, state);
        }
    }

    // ---- rows shared by the tools ----

    /** Right drag: move a node or its selection; elsewhere pan, or select when the middle button pans. */
    public static GestureRow moveRow() {
        boolean middlePans = MouseControls.middlePans(EditorXML.bMiddleMouseMove);
        return new GestureRow(RIGHT_DRAG, middlePans ? "help_mouse_right_drag_node_middle" : "help_mouse_right_drag_node");
    }

    public static final String BACK_RIGHT_CLICK = "controls_right_click_back", BACK_ESC = "controls_esc_back";
    public static final String SELECTION_RIGHT_CLICK = "controls_right_click_selection", SELECTION_ESC = "controls_esc_selection";

    /**
     * The controls of a tool that acts on a click and, when it has one, on an area: the click, the
     * area, the right drag that moves nodes, and the right click and Esc that cancel.
     *
     * @param clickKey meaning of a left click, null for none
     * @param dragKey  meaning of a left drag, null for none
     * @param keyRows  the tool's own key rows, e.g. the Delete key
     * @param onSelection true when the tool works on a selection: the right click clears it first
     */
    public static ToolControls simple(String clickKey, String dragKey, boolean onSelection, GestureRow... keyRows) {
        Builder b = builder();
        if (clickKey != null) b.row(new GestureRow(LEFT_CLICK, clickKey));
        if (dragKey != null) b.row(new GestureRow(LEFT_DRAG, dragKey));
        for (GestureRow r : keyRows) b.row(r);
        b.row(moveRow());
        b.row(new GestureRow(RIGHT_CLICK, onSelection ? SELECTION_RIGHT_CLICK : BACK_RIGHT_CLICK));
        b.row(GestureRow.keys(onSelection ? SELECTION_ESC : BACK_ESC, "Esc"));
        return b.build();
    }
}
