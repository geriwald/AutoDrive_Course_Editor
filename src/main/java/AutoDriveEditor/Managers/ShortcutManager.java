package AutoDriveEditor.Managers;

import AutoDriveEditor.Classes.CircularList;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.KeyBinds.ShortcutGroup;
import AutoDriveEditor.GUI.Buttons.BaseButton;

import javax.swing.*;
import java.awt.event.InputEvent;
import java.awt.event.ItemListener;
import java.awt.event.KeyEvent;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.Classes.Util_Classes.LoggerUtils.LOG;
import static AutoDriveEditor.GUI.Menus.DebugMenu.Logging.LogShortcutInfoMenu.bDebugLogShortcutInfo;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static AutoDriveEditor.Managers.ShortcutManager.ShortcutID.*;

/**
 * The ShortcutManager is responsible for managing the shortcuts used.
 * It provides methods for adding, updating, and retrieving shortcuts.
 */

@SuppressWarnings("unused")
public class ShortcutManager {

    // Enum representing all shortcut identifiers and the associated XML descriptor.
    public enum ShortcutID {
        DELETE_SHORTCUT("DELTE_NODE"),
        // the Path tool moved from L to P (2026-12-02): a new XML id makes the move once, see readLegacyShortcut
        NEW_LINEAR_LINE_SHORTCUT("PATH", "NEW_LINE", KeyEvent.VK_L),
        NEW_NODE_SHORTCUT("NEW_NODE"),
        FLIP_CONNECTION_SHORTCUT("FLIP_CONNECT"),
        CUT_LINK_SHORTCUT("CUT_LINK"),
        FIX_HEIGHT_SHORTCUT("FIX_HEIGHT"),
        ROTATE_NODES_SHORTCUT("ROTATE_NODES"),
        MERGE_NODES_SHORTCUT("MERGE_NODES"),
        BEZIER_CURVE_SHORTCUT("BEZIER_CURVE"),
        ADD_MARKER_SHORTCUT("ADD_MARKER"),
        EDIT_MARKER_SHORTCUT("EDIT_MARKER"),
        DELETE_MARKER_SHORTCUT("DELETE_MARKER"),
        ALIGN_NODES_HORIZONTALLY_SHORTCUT("ALIGN_HORIZ"),
        ALIGN_NODES_VERTICALLY_SHORTCUT("ALIGN_VERT"),
        ALIGN_NODES_ON_LINE_SHORTCUT("ALIGN_LINE"),
        DISTRIBUTE_NODES_EVENLY_SHORTCUT("DISTRIBUTE_EVENLY"),
        FOCUS_NODE_SHORTCUT("FOCUS_NODE"),
        CUT_SHORTCUT("CUT"),
        COPY_SHORTCUT("COPY"),
        PASTE_SHORTCUT("PASTE"),
        PASTE_ORIGINAL_LOCATION_SHORTCUT("PASTE_ORIGINAL"),
        TOGGLE_SELECT_HIDDEN_SHORTCUT("SELECT_HIDDEN"),
        TOGGLE_SHOW_GRID_SHORTCUT("SHOW_GRID"),
        TOGGLE_GRID_SNAPPING_SHORTCUT("GRID_SNAP"),
        TOGGLE_SUBDIVISION_SNAPPING_SHORTCUT("SUB_SNAP"),
        //TOGGLE_HIDDEN_NODES_SHORTCUT("HIDE_NODES"),
        NODE_SIZE_UP_SHORTCUT("NODE_UP"),
        NODE_SIZE_DOWN_SHORTCUT("NODE_DOWN"),
        TOGGLE_MARKER_NAMES_SHORTCUT("MARKER_NAMES"),
        TOGGLE_MARKER_ICONS_SHORTCUT("MARKER_ICONS"),
        TOGGLE_PARKING_ICONS_SHORTCUT("PARKING_ICONS"),
        // the key keeps its old XML id, so a rebound F4 (once Show node ID) carries over
        MAP_TOOLTIPS_SHORTCUT("NODE_ID_HOVER"),
        SELECT_SHORTCUT("SELECT"),
        CANCEL_SHORTCUT("CANCEL"),
        APPLY_CURVE_SHORTCUT("APPLY_CURVE"),
        RESAMPLE_PATH_SHORTCUT("RESAMPLE_PATH"),
        MANOEUVRE_SHORTCUT("MANOEUVRE"),
        MERGE_LANES_SHORTCUT("MERGE_LANES"),
        // the Deform tool got Shift+P (2026-12-02): a new XML id gives it once to profiles that saved it unbound, see readLegacyShortcut
        DEFORM_PATH_SHORTCUT("DEFORM", "DEFORM_PATH", 0),
        SPEED_VIEW_SHORTCUT("SPEED_VIEW");

        private final String xmlDescriptor;
        private final String legacyXmlDescriptor;
        private final int legacyDefaultKey;

        ShortcutID(String ID) { this(ID, null, 0); }

        ShortcutID(String ID, String legacyID, int legacyDefaultKey) {
            this.xmlDescriptor = ID;
            this.legacyXmlDescriptor = legacyID;
            this.legacyDefaultKey = legacyDefaultKey;
        }

        public String getXmlDescriptor() { return xmlDescriptor; }

        /** @return the XML id older profiles stored this action under, null if it never changed */
        public String getLegacyXmlDescriptor() { return legacyXmlDescriptor; }
    }

    // Lists to store shortcuts and default shortcuts
    private static List<Shortcut> shortcutList;
    private static List<Shortcut> defaultShortcutList;

    public static final String LINEAR_LINE_GROUP = "LinearLine Group";
    public static final String ADD_NODE_GROUP = "New Node Group";


    /**
     * Initialize the shortcut lists and sets default shortcuts.
     */
    public ShortcutManager() {
        LOG.info("  Initializing ShortcutManager");
        shortcutList = new ArrayList<>();
        defaultShortcutList = new ArrayList<>();

        // set default shortcuts

        defaultShortcutList.add(new Shortcut(DELETE_SHORTCUT, "panel_config_tab_keybinds_shortcut_delete", KeyEvent.VK_DELETE, 0, KeyEvent.VK_BACK_SPACE, 0));
        defaultShortcutList.add(new Shortcut(NEW_LINEAR_LINE_SHORTCUT, "panel_config_tab_keybinds_shortcut_linear_line", KeyEvent.VK_P, 0));
        defaultShortcutList.add(new Shortcut(NEW_NODE_SHORTCUT, "panel_config_tab_keybinds_shortcut_new_node", KeyEvent.VK_N, 0));
        defaultShortcutList.add(new Shortcut(FLIP_CONNECTION_SHORTCUT, "panel_config_tab_keybinds_shortcut_flip_connection", KeyEvent.VK_F, 0));
        defaultShortcutList.add(new Shortcut(CUT_LINK_SHORTCUT, "panel_config_tab_keybinds_shortcut_cut_link", KeyEvent.VK_X, 0));
        defaultShortcutList.add(new Shortcut(FIX_HEIGHT_SHORTCUT, "panel_config_tab_keybinds_shortcut_fix_height", KeyEvent.VK_T, 0));
        defaultShortcutList.add(new Shortcut(ROTATE_NODES_SHORTCUT, "panel_config_tab_keybinds_shortcut_rotate_nodes", KeyEvent.VK_R, 0));
        defaultShortcutList.add(new Shortcut(MERGE_NODES_SHORTCUT, "panel_config_tab_keybinds_shortcut_merge_nodes", KeyEvent.VK_M, KeyEvent.SHIFT_DOWN_MASK));
        defaultShortcutList.add(new Shortcut(BEZIER_CURVE_SHORTCUT, "panel_config_tab_keybinds_shortcut_create_bezier_curve", KeyEvent.VK_B, 0));
        defaultShortcutList.add(new Shortcut(ADD_MARKER_SHORTCUT, "panel_config_tab_keybinds_shortcut_add_marker", KeyEvent.VK_W, 0));
        defaultShortcutList.add(new Shortcut(EDIT_MARKER_SHORTCUT, "panel_config_tab_keybinds_shortcut_edit_marker", KeyEvent.VK_E, 0));
        defaultShortcutList.add(new Shortcut(DELETE_MARKER_SHORTCUT, "panel_config_tab_keybinds_shortcut_delete_marker", KeyEvent.VK_D, KeyEvent.SHIFT_DOWN_MASK));
        defaultShortcutList.add(new Shortcut(ALIGN_NODES_HORIZONTALLY_SHORTCUT, "panel_config_tab_keybinds_shortcut_align_nodes_horizontally", KeyEvent.VK_X, KeyEvent.SHIFT_DOWN_MASK));
        defaultShortcutList.add(new Shortcut(ALIGN_NODES_VERTICALLY_SHORTCUT, "panel_config_tab_keybinds_shortcut_align_nodes_vertically", KeyEvent.VK_Y, KeyEvent.SHIFT_DOWN_MASK));
        defaultShortcutList.add(new Shortcut(ALIGN_NODES_ON_LINE_SHORTCUT, "panel_config_tab_keybinds_shortcut_align_nodes_on_line", KeyEvent.VK_L, KeyEvent.SHIFT_DOWN_MASK));
        defaultShortcutList.add(new Shortcut(DISTRIBUTE_NODES_EVENLY_SHORTCUT, "panel_config_tab_keybinds_shortcut_distribute_nodes_evenly", KeyEvent.VK_E, KeyEvent.SHIFT_DOWN_MASK));
        defaultShortcutList.add(new Shortcut(FOCUS_NODE_SHORTCUT, "panel_config_tab_keybinds_shortcut_focus_node", KeyEvent.VK_F, KeyEvent.SHIFT_DOWN_MASK));
        defaultShortcutList.add(new Shortcut(CUT_SHORTCUT, "panel_config_tab_keybinds_shortcut_cut", KeyEvent.VK_X, KeyEvent.CTRL_DOWN_MASK));
        defaultShortcutList.add(new Shortcut(COPY_SHORTCUT, "panel_config_tab_keybinds_shortcut_copy", KeyEvent.VK_C, KeyEvent.CTRL_DOWN_MASK));
        defaultShortcutList.add(new Shortcut(PASTE_SHORTCUT, "panel_config_tab_keybinds_shortcut_paste", KeyEvent.VK_V, KeyEvent.CTRL_DOWN_MASK));
        defaultShortcutList.add(new Shortcut(PASTE_ORIGINAL_LOCATION_SHORTCUT, "panel_config_tab_keybinds_shortcut_paste_original_location", KeyEvent.VK_V, KeyEvent.SHIFT_DOWN_MASK));
        defaultShortcutList.add(new Shortcut(TOGGLE_SELECT_HIDDEN_SHORTCUT, "panel_config_tab_keybinds_shortcut_toggle_select_hidden", KeyEvent.VK_H, 0));
        defaultShortcutList.add(new Shortcut(TOGGLE_SHOW_GRID_SHORTCUT, "panel_config_tab_keybinds_shortcut_toggle_grid", KeyEvent.VK_G, 0));
        defaultShortcutList.add(new Shortcut(TOGGLE_GRID_SNAPPING_SHORTCUT, "panel_config_tab_keybinds_shortcut_toggle_grid_snapping", KeyEvent.VK_S, 0));
        defaultShortcutList.add(new Shortcut(TOGGLE_SUBDIVISION_SNAPPING_SHORTCUT, "panel_config_tab_keybinds_shortcut_toggle_subdivision_snapping", KeyEvent.VK_D, 0));
        //defaultShortcutList.add(new Shortcut(TOGGLE_HIDDEN_NODES_SHORTCUT, "panel_config_tab_keybinds_shortcut_toggle_hidden_nodes", KeyEvent.VK_H, 0));
        defaultShortcutList.add(new Shortcut(NODE_SIZE_UP_SHORTCUT, "panel_config_tab_keybinds_shortcut_node_size_up", KeyEvent.VK_ADD, 0, KeyEvent.VK_EQUALS, 0));
        defaultShortcutList.add(new Shortcut(NODE_SIZE_DOWN_SHORTCUT, "panel_config_tab_keybinds_shortcut_node_size_down", KeyEvent.VK_SUBTRACT, 0, KeyEvent.VK_MINUS, 0));
        defaultShortcutList.add(new Shortcut(TOGGLE_MARKER_NAMES_SHORTCUT, "panel_config_tab_keybinds_shortcut_toggle_marker_names", KeyEvent.VK_F1, 0));
        defaultShortcutList.add(new Shortcut(TOGGLE_MARKER_ICONS_SHORTCUT, "panel_config_tab_keybinds_shortcut_toggle_marker_icons", KeyEvent.VK_F2, 0));
        defaultShortcutList.add(new Shortcut(TOGGLE_PARKING_ICONS_SHORTCUT, "panel_config_tab_keybinds_shortcut_toggle_parking_icons", KeyEvent.VK_F3, 0));
        defaultShortcutList.add(new Shortcut(MAP_TOOLTIPS_SHORTCUT, "panel_config_tab_keybinds_shortcut_map_tooltips", KeyEvent.VK_F4, 0));
        defaultShortcutList.add(new Shortcut(SELECT_SHORTCUT, "panel_config_tab_keybinds_shortcut_select", KeyEvent.VK_V, 0));
        defaultShortcutList.add(new Shortcut(CANCEL_SHORTCUT, "panel_config_tab_keybinds_shortcut_cancel", KeyEvent.VK_ESCAPE, 0));
        defaultShortcutList.add(new Shortcut(APPLY_CURVE_SHORTCUT, "panel_config_tab_keybinds_shortcut_apply_curve", KeyEvent.VK_ENTER, 0));
        // no default key (spec 2026-12-01-resample-path, Q5): bound in the Keybinds tab
        defaultShortcutList.add(new Shortcut(RESAMPLE_PATH_SHORTCUT, "panel_config_tab_keybinds_shortcut_resample_path", 0, 0));
        // no default key (spec 2026-12-01-merge-parallel-one-ways, Q8): bound in the Keybinds tab
        defaultShortcutList.add(new Shortcut(MERGE_LANES_SHORTCUT, "panel_config_tab_keybinds_shortcut_merge_lanes", 0, 0));
        // Shift+P, "deform Path" (spec 2026-12-01-path-deform-tool, Q6 revised 2026-12-02)
        defaultShortcutList.add(new Shortcut(DEFORM_PATH_SHORTCUT, "panel_config_tab_keybinds_shortcut_deform_path", KeyEvent.VK_P, KeyEvent.SHIFT_DOWN_MASK));
        // no default key (spec 2026-12-01-reverse-parking-tool, Q2): bound in the Keybinds tab
        defaultShortcutList.add(new Shortcut(MANOEUVRE_SHORTCUT, "panel_config_tab_keybinds_shortcut_manoeuvre", 0, 0));
        // no default key: bound in the Keybinds tab
        defaultShortcutList.add(new Shortcut(SPEED_VIEW_SHORTCUT, "panel_config_tab_keybinds_shortcut_toggle_speed_view", 0, 0));
    }

    /**
     * Adds a new shortcut to the list.
     *
     * @param shortcutID The ID number of the required shortcut.
     * @param keyCode The key code for the shortcut.
     * @param modifier The modifiers for the shortcut (e.g., CTRL, SHIFT).
     */
    public static void addShortcut(ShortcutID shortcutID, int keyCode, int modifier) {
        Shortcut def = getDefaultShortcutByID(shortcutID);
        if (def == null) {
            LOG.info("## ShortcutManager.addShortcut() : No default shortcut found for ID {}", shortcutID);
            return;
        }
        shortcutList.add(new Shortcut(shortcutID, def.getPropertiesString(), keyCode, modifier, def.getAltKeyCode(), def.getAltModifier()));
    }

    /**
     * Reads one {@code <KeyBind>} element of EditorConfig.xml. An element without an
     * {@code AltKey} attribute comes from an older profile and gets the default alternate;
     * an empty {@code AltKey} is a cleared alternate.
     */
    public static Shortcut readShortcut(org.w3c.dom.Element element, Shortcut defaultShortcut) {
        Shortcut s = new Shortcut(defaultShortcut.getId(), defaultShortcut.getPropertiesString(),
                getVKInteger(element.getAttribute("Key")), getModifiersIntFromString(element.getAttribute("Modifier")),
                defaultShortcut.getAltKeyCode(), defaultShortcut.getAltModifier());
        if (element.hasAttribute("AltKey")) {
            int alt = getVKInteger(element.getAttribute("AltKey"));
            s.setAlt(alt, alt == 0 ? 0 : getModifiersIntFromString(element.getAttribute("AltModifier")));
        }
        return s;
    }

    /**
     * Reads a {@code <KeyBind>} saved under the action's old XML id. A key the user chose is kept;
     * the old default key (plain, no modifier) gives way to the new default.
     */
    public static Shortcut readLegacyShortcut(org.w3c.dom.Element element, Shortcut defaultShortcut) {
        Shortcut s = readShortcut(element, defaultShortcut);
        if (s.getKeyCode() == defaultShortcut.getId().legacyDefaultKey && s.getModifier() == 0) {
            s.setKeyCode(defaultShortcut.getKeyCode());
            s.setModifiers(defaultShortcut.getModifier());
        }
        return s;
    }

    public static void addUserShortcut(Shortcut shortcut) { shortcutList.add(shortcut); }

    /**
     * Adds a missing user-defined shortcut to the list.
     * @param defaultShortcut the default shortcut to be added.
     */
    public static void addMissingUserShortcut(Shortcut defaultShortcut) {
        shortcutList.add(new Shortcut(defaultShortcut.getId(), defaultShortcut.getPropertiesString(), defaultShortcut.getKeyCode(), defaultShortcut.getModifier(), defaultShortcut.getAltKeyCode(), defaultShortcut.getAltModifier()));
    }

    /**
     * Add all the default shortcuts to the usable list
     */
    public static void addAllDefaultShortcuts() {
        for (Shortcut defaultShortcut : defaultShortcutList) {
            LOG.info("    adding missing Shortcut: {}", defaultShortcut.getId());
            addMissingUserShortcut(defaultShortcut);
        }
    }

    /**
     * Registers a shortcut action to a given component.<br>
     * <b>NOTE:-</b> The owner of the shortcut can be null, but if yow want a callback to the
     * owner class, it is recommended to supply one, it is used to updateWidget the shortcut that is
     * displayed on the owner button tooltip.
     * @param owner The owner of the shortcut, can be null.
     * @param shortcut The Shortcut object containing the key code and modifiers for the shortcut.
     * @param action The Action to be performed when the shortcut is triggered.
     * @param component The JComponent to which the shortcut action will be registered.
     * @see Shortcut
     * @see Action
     */
    @SuppressWarnings("MagicConstant")
    public static void registerShortcut(Object owner, Shortcut shortcut, Action action, JComponent component) {

        if (bDebugLogShortcutInfo) {
            LOG.info("## ShortcutManager.registerShortcut() ## Registering shortcut: {} ( {} , {} )", shortcut.getId(), shortcut.getKeyCode(), shortcut.getModifier());
        }
        InputMap inputMap = component.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = component.getActionMap();
        shortcut.setInputMap(inputMap);
        shortcut.setOwner(owner);
        KeyStroke keyStroke = KeyStroke.getKeyStroke(shortcut.getKeyCode(), shortcut.getModifier());
        if (bDebugLogShortcutInfo)LOG.info("## ShortcutManager.registerShortcut() ## Registering KeyStroke: {}", keyStroke);
        shortcut.setKeyCode(keyStroke.getKeyCode());
        shortcut.setModifiers(keyStroke.getModifiers());
        inputMap.put(keyStroke, shortcut.getId());
        if (shortcut.hasAlt()) inputMap.put(KeyStroke.getKeyStroke(shortcut.getAltKeyCode(), shortcut.getAltModifier()), shortcut.getId());
        actionMap.put(shortcut.getId(), shortcut.getId() == ShortcutID.CANCEL_SHORTCUT ? action : duringDeformIgnored(action));
        shortcut.setEnabled(true);
    }

    // during a Deform drag only Esc works (spec 2026-12-01-path-deform-tool, 3.1): no tool switch, no save
    private static Action duringDeformIgnored(Action action) {
        return new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeformPathButton.isDragging()) return;
                action.actionPerformed(e);
            }

            @Override
            public boolean isEnabled() { return action.isEnabled(); }
        };
    }

    @SuppressWarnings("MagicConstant")
    public static void registerMenuShortcut(JMenuItem owner, Shortcut shortcut, int keyCode, int modifier) {
        if (bDebugLogShortcutInfo) {
            LOG.info("## ShortcutManager.registerMenuShortcut() ## Registering shortcut: {} ( {} , {} )",
                    shortcut.getId(), shortcut.getKeyCode(), shortcut.getModifier());
        }
        KeyStroke keyStroke = KeyStroke.getKeyStroke(shortcut.getKeyCode(), shortcut.getModifier());
        owner.setAccelerator(keyStroke);
        shortcut.setKeyCode(keyStroke.getKeyCode());
        shortcut.setModifiers(keyStroke.getModifiers());
        shortcut.setOwner(owner);
        shortcut.setEnabled(true);
        bindMenuAlt(owner, shortcut);
        if (bDebugLogShortcutInfo) {
            LOG.info("## ShortcutManager.registerMenuShortcut() ## Registered KeyStroke: {}", keyStroke);
        }
    }

    public static void registerMenuShortcut(JMenuItem owner, String menuText, boolean isSelected, Shortcut shortcut) {
        if (bDebugLogShortcutInfo) {
            LOG.info("## ShortcutManager.registerMenuShortcut() ## Registering shortcut: {} ( {} , {} )",
                    shortcut.getId(), shortcut.getKeyCode(), shortcut.getModifier());
        }
        KeyStroke keyStroke = KeyStroke.getKeyStroke(shortcut.getKeyCode(), shortcut.getModifier());
        owner.setText(getLocaleString(menuText));
        owner.setAccelerator(keyStroke);
        owner.setSelected(isSelected);
        owner.addItemListener((ItemListener) owner);

        shortcut.setKeyCode(keyStroke.getKeyCode());
        shortcut.setModifiers(keyStroke.getModifiers());
        shortcut.setOwner(owner);

        shortcut.setEnabled(true);
        bindMenuAlt(owner, shortcut);
        if (bDebugLogShortcutInfo) {
            LOG.info("## ShortcutManager.registerMenuShortcut() ## Registered KeyStroke: {}", keyStroke);
        }
    }

    // a menu item has one accelerator: its Alternate key goes through the map panel's input map
    private static final java.util.Map<Shortcut, JMenuItem> menuShortcuts = new java.util.LinkedHashMap<>();
    private static JComponent menuAltPanel;

    private static void bindMenuAlt(JMenuItem owner, Shortcut shortcut) {
        menuShortcuts.put(shortcut, owner);
        if (menuAltPanel != null) bindMenuAlt(menuAltPanel, owner, shortcut);
    }

    /** The menus are built before the map panel: their Alternate keys are bound once it exists. */
    public static void bindMenuAlternates(JComponent panel) {
        menuAltPanel = panel;
        for (java.util.Map.Entry<Shortcut, JMenuItem> e : menuShortcuts.entrySet()) bindMenuAlt(panel, e.getValue(), e.getKey());
    }

    @SuppressWarnings("MagicConstant")
    private static void bindMenuAlt(JComponent panel, JMenuItem owner, Shortcut shortcut) {
        InputMap inputMap = panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        shortcut.setAltInputMap(inputMap);
        panel.getActionMap().put(shortcut.getId(), new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) { owner.doClick(); }
        });
        if (shortcut.hasAlt()) inputMap.put(KeyStroke.getKeyStroke(shortcut.getAltKeyCode(), shortcut.getAltModifier()), shortcut.getId());
    }

    /**
     * Updates an existing shortcut with a new key code and modifiers.
     *
     * @param id The id of the action to updateWidget.
     * @param newKeyCode The new key code for the shortcut.
     * @param newModifiers The new modifiers for the shortcut.
     */
    public static void updateShortcut(ShortcutID id, int newKeyCode, int newModifiers) {
        if (bDebugLogShortcutInfo) {
            LOG.info("updateShortcut() : Update '{}' to Keycode: {}, Modifiers: {}", id, newKeyCode, newModifiers);
        }
        for (Shortcut shortcut : shortcutList) {
            if (shortcut.getId().equals(id)) {
                if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.updateShortcut() ## Found '{}' in shortcut list, updating", id);
                // Update the shortcut with the new key code and modifiers
                shortcut.updateInputMap(newKeyCode, newModifiers);
                refreshOwner(shortcut);
                return;
            }
        }
        LOG.info("updateShortcut() : Shortcut not found for action '{}'", id);
    }


    /** Rebinds the Alternate key of an action; key code 0 clears it. */
    public static void updateAltShortcut(ShortcutID id, int newKeyCode, int newModifiers) {
        Shortcut shortcut = getUserShortcutByID(id);
        if (shortcut == null) return;
        shortcut.updateAltInputMap(newKeyCode, newModifiers);
        refreshOwner(shortcut);
    }

    // the owner shows the keys in its tooltip or accelerator
    private static void refreshOwner(Shortcut shortcut) {
        // Check if the owner uses the ShortcutGroupInterface
        if (shortcut.getOwner() instanceof ShortcutGroup.ShortcutGroups) {
            // get the Owner group
            ShortcutGroup g = ((ShortcutGroup.ShortcutGroups) shortcut.getOwner()).getGroup();
            // get the list of group members
            CircularList<BaseButton> groupMembers = ((ShortcutGroup.ShortcutGroups) shortcut.getOwner()).getGroupMembers();
            // Update the tooltip for all buttons in the group
            for (BaseButton button : groupMembers) {
                if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.updateShortcut() ## Updating tooltips for {} buttons in group '{}'", groupMembers.getSize(), g.getGroupName() );
                button.updateTooltip();
            }
        } else if (shortcut.getOwner() instanceof BaseButton) {
            // If the owner is a BaseButton, updateWidget its tooltip
            BaseButton button = (BaseButton) shortcut.getOwner();
            if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.updateShortcut() ## Updating button tooltip for '{}'", button.getButtonID());
            button.updateTooltip();
        } else if (shortcut.getOwner() instanceof JMenuItem) {
            if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.updateShortcut() ## Updating menu tooltip for '{}'", shortcut.getOwner().getClass().getSimpleName());
            ((JMenuItem) shortcut.getOwner()).setAccelerator(shortcut.getKeyStroke());
            if (shortcut.getCallbackObject() instanceof BaseButton) ((BaseButton) shortcut.getCallbackObject()).updateTooltip();
        } else if (shortcut.getOwner() != null) {
            LOG.info("## Shortcut = {}", shortcut);
            LOG.info("## ShortcutManager.updateShortcut() ## Unknown condition met for '{}'", shortcut.getOwner().getClass().getSimpleName());
        }
    }

    /**
     * Retrieves the list of default shortcuts.
     *
     * @return A list of default shortcuts.
     */
    public static List<Shortcut> getDefaultShortcutList() { return defaultShortcutList;}

    /**
     * Retrieves the default shortcut for a given function name.
     *
     * @param functionName The name of the function.
     * @return The default Shortcut object for the function, or null if not found.
     */
    public static Shortcut getUserShortcutByName(String functionName) {
        if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.getUserShortcutByName() ## Find shortcut for '{}'", functionName);
        for (Shortcut shortcut : shortcutList) {
            if (shortcut.getLocalizedString().equals(functionName)) {
                if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.getUserShortcutByName() ## Found match for {} {}", functionName, shortcut);
                return shortcut;
            }
        }
        return null;
    }

    /**
     * Retrieves the shortcut for a given function name.
     *
     * @param shortcutID The id of the shortcut.
     * @return The Shortcut object for the function, or null if not found.
     */
    public static Shortcut getUserShortcutByID(ShortcutID shortcutID) {
        for (Shortcut shortcut : shortcutList) {
            if (shortcut.getId() == shortcutID) {
                return shortcut;
            }
        }
        LOG.info("## ShortcutManager.getUserShortcutByID() ## Shortcut not found for action '{}'", shortcutID.getXmlDescriptor());
        return null;
    }

    public static Shortcut getDefaultShortcutByName(String functionName) {
        if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.getDefaultShortcutByName() ## Searching for shortcut '{}'", functionName);
        for (Shortcut shortcut : ShortcutManager.getDefaultShortcutList()) {
            if (shortcut.getLocalizedString().equals(functionName) || shortcut.getId().getXmlDescriptor().equals(functionName)) {
                if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.getDefaultShortcutByName() ## Found match for {} {}", functionName, shortcut);
                return shortcut;
            }
        }
        return null;
    }

    public static Shortcut getDefaultShortcutByID(ShortcutID id) {
        if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.getDefaultShortcutByID() ## Find default shortcut for '{}'", id);
        for (Shortcut shortcut : ShortcutManager.getDefaultShortcutList()) {
            if (shortcut.getId().equals(id)) {
                if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.getDefaultShortcutByID() ## Found match for {} {}", id, shortcut);
                return shortcut;
            }
        }
        return null;
    }



    /**
     * Retrieves the list of all shortcuts.
     *
     * @return A list of all shortcuts.
     */
    public static List<Shortcut> getAllShortcuts() {
        return shortcutList;
    }

    /**
     * Resets all shortcuts to their default values.
     */
    public static void resetAllToDefault() {
        if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.resetAllToDefault() ## Reset all shortcuts to default");
        for (Shortcut shortcut : shortcutList) { shortcut.reset(); }
    }

    public static void clearAllShortcuts() {
        if (bDebugLogShortcutInfo) LOG.info("## ShortcutManager.clearAllShortcuts() ## Clearing all shortcuts");
        for (Shortcut shortcut : shortcutList) { shortcut.clear(); }
    }

    /**
     * Checks if a shortcut is already in use.
     *
     * @param keyCode The key code of the shortcut.
     * @param modifiers The modifiers of the shortcut.
     * @return True if the shortcut is in use, false otherwise.
     */
    public static boolean checkIfShortcutInUse(int keyCode, int modifiers) {
        for (Shortcut shortcut : shortcutList) {
            if (shortcut.getKeyCode() == keyCode && shortcut.getModifier() == modifiers) return true;
            if (shortcut.hasAlt() && shortcut.getAltKeyCode() == keyCode && shortcut.getAltModifier() == modifiers) return true;
        }
        return false;
    }


    @SuppressWarnings("MagicConstant")
    public static void checkUnregisteredShortcuts() {
        LOG.info("Checking for unregistered shortcuts...");
        for (Shortcut shortcut : shortcutList) {
            KeyStroke k = KeyStroke.getKeyStroke(shortcut.getKeyCode(), shortcut.getModifier());
            if (shortcut.getInputMap() == null || shortcut.getInputMap().get(k) == null) {
                LOG.info("Shortcut '{}' Not Registered", shortcut.getLocalizedString());

            }
        }
    }

    /**
     * Converts a string representation of modifiers to an integer.
     *
     * @param modifiersString The string representation of the modifiers.
     * @return The integer representation of the modifiers.
     */
    public static int getModifiersIntFromString(String modifiersString) {
        int modifiers = 0;
        if (modifiersString.contains("Ctrl") || modifiersString.contains("CTRL") || modifiersString.contains("CONTROL") || modifiersString.contains("CONTROL_DOWN_MASK")) {
            modifiers |= InputEvent.CTRL_DOWN_MASK;
        }
        if (modifiersString.contains("Shift") || modifiersString.contains("SHIFT") || modifiersString.contains("SHIFT_DOWN_MASK")) {
            modifiers |= InputEvent.SHIFT_DOWN_MASK;
        }
        if (modifiersString.contains("Alt") || modifiersString.contains("ALT") || modifiersString.contains("ALT_DOWN_MASK")) {
            modifiers |= InputEvent.ALT_DOWN_MASK;
        }
        return modifiers;
    }

    /**
     * Retrieves the string representation of a key code.
     *
     * @param keyCode The key code.
     * @return The string representation of the key code.
     */
    private static String getVKString(int keyCode) {
         // use reflection to get the VK_ constant name from the supplied integer value
        Field[] fields = KeyEvent.class.getDeclaredFields();
        for (Field field : fields) {
            if (field.getName().startsWith("VK_")) {
                try {
                    if (field.getInt(null) == keyCode) {
                        return field.getName();
                    }
                } catch (IllegalAccessException e1) {
                    e1.printStackTrace();
                    LOG.info("getVKString() : IllegalAccessException: VK_{} not found", keyCode);
                    return "VK_UNDEFINED";
                }
            }
        }
        LOG.info("getVKString() : VK_{} not found", keyCode);
        return "VK_UNDEFINED";
    }

    /**
     * Retrieves the integer representation of a VK_ constant name.
     *
     * @param vkName The VK_ constant name.
     * @return The integer representation of the VK_ constant, or 0 if not found.
     */
    public static int getVKInteger(String vkName) {
        if (!vkName.isEmpty() ) {
            // use reflection to try and get the integer value of the supplied VK_ constant name
            try {
                Field field = KeyEvent.class.getField(vkName);
                return field.getInt(null);
            } catch (NoSuchFieldException | IllegalAccessException e) {
                LOG.info("getVKInteger() : VK_{} not found", vkName);
                e.printStackTrace();
                return 0;// Return 0 if the field is not found or accessible
            }
        } else {
            return 0;
        }
    }
}
