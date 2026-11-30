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
 * to stay in step.
 */
public final class ViewState {

    private static final Map<ViewItem, Consumer<Boolean>> appliers = new EnumMap<>(ViewItem.class);
    private static final List<Runnable> listeners = new ArrayList<>();

    private ViewState() {}

    public static boolean isShown(ViewItem item) {
        switch (item) {
            case HELP_PANEL: return helpPanelState.visible;
            case LEGEND_PANEL: return legendPanelState.visible;
            case TEXT_PANEL: return bTextPanelVisible;
            case UNDO_REDO: return bUndoRedoVisible;
            default: return bCopyPasteVisible;
        }
    }

    public static void setShown(ViewItem item, boolean shown) {
        switch (item) {
            case HELP_PANEL: helpPanelState.visible = shown; break;
            case LEGEND_PANEL: legendPanelState.visible = shown; break;
            case TEXT_PANEL: bTextPanelVisible = shown; break;
            case UNDO_REDO: bUndoRedoVisible = shown; break;
            default: bCopyPasteVisible = shown;
        }
        Consumer<Boolean> applier = appliers.get(item);
        if (applier != null) applier.accept(shown);
        for (Runnable r : new ArrayList<>(listeners)) r.run();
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

    static void clearForTests() {
        appliers.clear();
        listeners.clear();
    }
}
