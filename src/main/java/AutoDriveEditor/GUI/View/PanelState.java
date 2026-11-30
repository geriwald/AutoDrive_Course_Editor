package AutoDriveEditor.GUI.View;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import static AutoDriveEditor.Classes.Util_Classes.XMLUtils.*;

/**
 * Saved state of a dockable panel (Help, Legend, Checks): shown or not, docked or floating, and the
 * floating window bounds. Stored in EditorConfig.xml as [prefix]Visible, [prefix]Floating,
 * [prefix]X, [prefix]Y, [prefix]Width and [prefix]Height.
 */
public class PanelState {

    private static final int MIN_WIDTH = 120, MIN_HEIGHT = 80;

    public final String prefix;
    public boolean visible;
    public boolean floating;
    public int x, y, width = -1, height = -1;

    public PanelState(String prefix) {
        this(prefix, false);
    }

    /** @param visibleByDefault shown when the config file does not say otherwise */
    public PanelState(String prefix, boolean visibleByDefault) {
        this.prefix = prefix;
        this.visible = visibleByDefault;
    }

    public boolean hasBounds() {
        return width >= MIN_WIDTH && height >= MIN_HEIGHT;
    }

    public void setBounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public void read(Element root) {
        visible = getBooleanValue(root, prefix + "Visible", visible);
        floating = getBooleanValue(root, prefix + "Floating", floating);
        x = getIntegerValue(root, prefix + "X", x);
        y = getIntegerValue(root, prefix + "Y", y);
        width = getIntegerValue(root, prefix + "Width", width);
        height = getIntegerValue(root, prefix + "Height", height);
    }

    public void write(Document doc, Element root) {
        setBooleanValue(doc, root, prefix + "Visible", visible);
        setBooleanValue(doc, root, prefix + "Floating", floating);
        setIntegerValue(doc, root, prefix + "X", x);
        setIntegerValue(doc, root, prefix + "Y", y);
        setIntegerValue(doc, root, prefix + "Width", width);
        setIntegerValue(doc, root, prefix + "Height", height);
    }
}
