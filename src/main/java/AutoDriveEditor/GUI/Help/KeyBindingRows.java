package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;

import java.util.*;

/**
 * Turns the live keybinds into the grouped rows of the Keyboard section.
 * Groups follow the toolbar groups. Shortcut ids are matched by name so a
 * branch that adds a shortcut only has to add its name to {@link #GROUP_OF}.
 */
public final class KeyBindingRows {

    /** One keybind: the keys to press (modifiers first, then the key) and what it does. */
    public static final class Binding {
        public final String id;
        public final String label;
        public final List<String> keys;
        /** the Alternate key, empty when there is none */
        public final List<String> altKeys;

        public Binding(String id, String label, List<String> keys) {
            this(id, label, keys, Collections.emptyList());
        }

        public Binding(String id, String label, List<String> keys, List<String> altKeys) {
            this.id = id;
            this.label = label;
            this.keys = Collections.unmodifiableList(new ArrayList<>(keys));
            this.altKeys = Collections.unmodifiableList(new ArrayList<>(altKeys));
        }

        public static Binding of(Shortcut shortcut) {
            return new Binding(shortcut.getId().name(), shortcut.getLocalizedString(),
                    caps(shortcut.getKeyCode(), shortcut.getModifier()), caps(shortcut.getAltKeyCode(), shortcut.getAltModifier()));
        }

        // modifiers first, then the key
        private static List<String> caps(int keyCode, int modifiers) {
            List<String> keys = new ArrayList<>();
            if (keyCode == 0) return keys;
            String mods = java.awt.event.InputEvent.getModifiersExText(modifiers);
            if (!mods.isEmpty()) keys.addAll(Arrays.asList(mods.split("\\+")));
            keys.add(java.awt.event.KeyEvent.getKeyText(keyCode));
            return keys;
        }
    }

    public static final class Group {
        public final String titleKey;
        public final List<Binding> rows;

        Group(String titleKey, List<Binding> rows) {
            this.titleKey = titleKey;
            this.rows = Collections.unmodifiableList(rows);
        }
    }

    public static final String GROUP_NODES = "toolbar_nodes";
    public static final String GROUP_LINKS = "toolbar_links";
    public static final String GROUP_MARKERS = "toolbar_markers";
    public static final String GROUP_ALIGN = "toolbar_align";
    public static final String GROUP_EDIT = "help_keys_group_edit";
    public static final String GROUP_VIEW = "help_keys_group_view";
    public static final String GROUP_OTHER = "help_keys_group_other";

    private static final List<String> GROUP_ORDER = Arrays.asList(
            GROUP_NODES, GROUP_LINKS, GROUP_MARKERS, GROUP_ALIGN, GROUP_EDIT, GROUP_VIEW, GROUP_OTHER);

    // declared in toolbar order: rows are sorted by it
    static final Map<String, String> GROUP_OF = new LinkedHashMap<>();
    static {
        for (String id : new String[]{"SELECT_SHORTCUT", "RESAMPLE_PATH_SHORTCUT", "MERGE_LANES_SHORTCUT", "NEW_NODE_SHORTCUT",
                "ROTATE_NODES_SHORTCUT", "MERGE_NODES_SHORTCUT", "DELETE_SHORTCUT", "TOGGLE_SELECT_HIDDEN_SHORTCUT"}) GROUP_OF.put(id, GROUP_NODES);
        for (String id : new String[]{"NEW_LINEAR_LINE_SHORTCUT", "DEFORM_PATH_SHORTCUT", "FLIP_CONNECTION_SHORTCUT",
                "CUT_LINK_SHORTCUT", "MANOEUVRE_SHORTCUT", "BEZIER_CURVE_SHORTCUT", "APPLY_CURVE_SHORTCUT"}) GROUP_OF.put(id, GROUP_LINKS);
        for (String id : new String[]{"ADD_MARKER_SHORTCUT", "EDIT_MARKER_SHORTCUT", "DELETE_MARKER_SHORTCUT"}) GROUP_OF.put(id, GROUP_MARKERS);
        for (String id : new String[]{"ALIGN_NODES_HORIZONTALLY_SHORTCUT", "ALIGN_NODES_VERTICALLY_SHORTCUT", "ALIGN_NODES_ON_LINE_SHORTCUT",
                "DISTRIBUTE_NODES_EVENLY_SHORTCUT", "FIX_HEIGHT_SHORTCUT"}) GROUP_OF.put(id, GROUP_ALIGN);
        for (String id : new String[]{"CANCEL_SHORTCUT", "CUT_SHORTCUT", "COPY_SHORTCUT", "PASTE_SHORTCUT",
                "PASTE_ORIGINAL_LOCATION_SHORTCUT"}) GROUP_OF.put(id, GROUP_EDIT);
        for (String id : new String[]{"FOCUS_NODE_SHORTCUT", "TOGGLE_SHOW_GRID_SHORTCUT", "TOGGLE_GRID_SNAPPING_SHORTCUT",
                "TOGGLE_SUBDIVISION_SNAPPING_SHORTCUT", "NODE_SIZE_UP_SHORTCUT", "NODE_SIZE_DOWN_SHORTCUT",
                "TOGGLE_MARKER_NAMES_SHORTCUT", "TOGGLE_MARKER_ICONS_SHORTCUT", "TOGGLE_PARKING_ICONS_SHORTCUT",
                "MAP_TOOLTIPS_SHORTCUT", "SPEED_VIEW_SHORTCUT"}) GROUP_OF.put(id, GROUP_VIEW);
    }

    private KeyBindingRows() {}

    /** @return the non-empty groups in toolbar order; rows in toolbar order, unknown ones last in input order */
    public static List<Group> build(List<Binding> bindings) {
        Map<String, List<Binding>> byGroup = new LinkedHashMap<>();
        for (String g : GROUP_ORDER) byGroup.put(g, new ArrayList<>());
        for (Binding b : bindings) byGroup.get(GROUP_OF.getOrDefault(b.id, GROUP_OTHER)).add(b);
        List<String> toolbarOrder = new ArrayList<>(GROUP_OF.keySet());
        Comparator<Binding> byToolbar = Comparator.comparingInt(b -> {
            int i = toolbarOrder.indexOf(b.id);
            return i < 0 ? Integer.MAX_VALUE : i;
        });
        for (List<Binding> rows : byGroup.values()) rows.sort(byToolbar);
        List<Group> groups = new ArrayList<>();
        for (Map.Entry<String, List<Binding>> e : byGroup.entrySet()) {
            if (!e.getValue().isEmpty()) groups.add(new Group(e.getKey(), e.getValue()));
        }
        return groups;
    }

    public static List<Group> fromShortcuts(List<Shortcut> shortcuts) {
        List<Binding> bindings = new ArrayList<>();
        for (Shortcut s : shortcuts) bindings.add(Binding.of(s));
        return build(bindings);
    }
}
