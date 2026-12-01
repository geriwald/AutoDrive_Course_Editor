package AutoDriveEditor.GUI.Labels;

import org.w3c.dom.Element;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static AutoDriveEditor.Classes.Util_Classes.XMLUtils.getStringValue;

/**
 * The Map tooltips setting: the hover box of a node or link is hidden (Off), shows what it
 * is and what the checks found (Simple), or adds a small drawing of it with its neighbours
 * (Detailed). Set in Settings › Editor and in the View menu; kept in the editor config.
 */
public enum MapTooltips {
    OFF("map_tooltips_off"), SIMPLE("map_tooltips_simple"), DETAILED("map_tooltips_detailed");

    /** The element that keeps the mode in EditorConfig.xml. */
    public static final String XML_KEY = "MapTooltips";

    public final String localeKey;

    MapTooltips(String localeKey) { this.localeKey = localeKey; }

    private static volatile MapTooltips current = SIMPLE;
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

    public boolean shows() { return this != OFF; }

    public boolean detailed() { return this == DETAILED; }

    public static MapTooltips current() { return current; }

    /** Sets the mode; the listeners hear of it when it changes. */
    public static void set(MapTooltips mode) {
        if (mode == null || mode == current) return;
        current = mode;
        for (Runnable l : LISTENERS) l.run();
    }

    /** The next mode, for the shortcut: Off, Simple, Detailed, then Off again. */
    public static void next() {
        set(values()[(current.ordinal() + 1) % values().length]);
    }

    public static void addListener(Runnable listener) { LISTENERS.add(listener); }

    public static void removeListener(Runnable listener) { LISTENERS.remove(listener); }

    /** The mode saved in the config, Simple when there is none or it is not known. */
    public static MapTooltips read(Element root) {
        String value = getStringValue(root, XML_KEY, SIMPLE.name());
        for (MapTooltips m : values()) if (m.name().equalsIgnoreCase(value.trim())) return m;
        return SIMPLE;
    }
}
