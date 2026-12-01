package AutoDriveEditor.GUI.View;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static AutoDriveEditor.XMLConfig.EditorXML.*;

/**
 * What the View menu shows or hides. Each item keeps its EditorConfig.xml flag; the component
 * that owns the item registers an applier that shows or hides it, and menus and buttons listen
 * to stay in step. The appliers get {@link #isDisplayed}, which keeps the Tool, Help, Legend and Checks panels
 * off the start page.
 */
public final class ViewState {

    private static final Map<ViewItem, Consumer<Boolean>> appliers = new EnumMap<>(ViewItem.class);
    private static final List<Runnable> listeners = new ArrayList<>();
    // the start page (no config loaded) hides the Help, Legend and Checks panels, whatever their setting
    private static boolean configLoaded;

    private ViewState() {}

    public static boolean isShown(ViewItem item) {
        switch (item) {
            case TOOL_PANEL: return toolPanelState.visible;
            case HELP_PANEL: return helpPanelState.visible;
            case LEGEND_PANEL: return legendPanelState.visible;
            case CHECKS_PANEL: return checksPanelState.visible;
            case CHECK_BADGES: return bShowCheckBadges;
            case SPEED_VIEW: return bSpeedView;
            case ACTION_BAR: return bActionBarVisible;
            case TOOL_BAR: return bToolBarVisible;
            case TEXT_PANEL: return bTextPanelVisible;
            case UNDO_REDO: return bUndoRedoVisible;
            default: return bCopyPasteVisible;
        }
    }

    public static void setShown(ViewItem item, boolean shown) {
        switch (item) {
            case TOOL_PANEL: toolPanelState.visible = shown; break;
            case HELP_PANEL: helpPanelState.visible = shown; break;
            case LEGEND_PANEL: legendPanelState.visible = shown; break;
            case CHECKS_PANEL: checksPanelState.visible = shown; break;
            case CHECK_BADGES: bShowCheckBadges = shown; break;
            case SPEED_VIEW: bSpeedView = shown; break;
            case ACTION_BAR: bActionBarVisible = shown; break;
            case TOOL_BAR: bToolBarVisible = shown; break;
            case TEXT_PANEL: bTextPanelVisible = shown; break;
            case UNDO_REDO: bUndoRedoVisible = shown; break;
            default: bCopyPasteVisible = shown;
        }
        apply(item);
        fireChanged();
    }

    /** Tells the listeners the view changed: an item, or the map colours (see MapColours). */
    public static void fireChanged() {
        for (Runnable r : new ArrayList<>(listeners)) r.run();
    }

    /** @return true when the item is on screen now: shown, and for the panels, a config is loaded */
    public static boolean isDisplayed(ViewItem item) {
        return isShown(item) && (configLoaded || !hiddenOnStartPage(item));
    }

    private static boolean hiddenOnStartPage(ViewItem item) {
        return item == ViewItem.TOOL_PANEL || item == ViewItem.HELP_PANEL || item == ViewItem.LEGEND_PANEL || item == ViewItem.CHECKS_PANEL;
    }

    /** Called when a config is loaded or closed: the panels follow, their settings stay as they are. */
    public static void setConfigLoaded(boolean loaded) {
        configLoaded = loaded;
        for (ViewItem item : ViewItem.values()) if (hiddenOnStartPage(item)) apply(item);
    }

    /** @return true once a config is loaded, false on the start page */
    public static boolean isConfigLoaded() { return configLoaded; }

    private static void apply(ViewItem item) {
        Consumer<Boolean> applier = appliers.get(item);
        if (applier != null) applier.accept(isDisplayed(item));
    }

    public static void toggle(ViewItem item) {
        setShown(item, !isShown(item));
    }

    /** The owner of an item shows or hides it here. */
    public static void setApplier(ViewItem item, Consumer<Boolean> applier) {
        appliers.put(item, applier);
    }

    public static void addListener(Runnable listener) {
        listeners.add(listener);
    }

    public static void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    static void clearForTests() {
        appliers.clear();
        listeners.clear();
        configLoaded = false;
    }
}
