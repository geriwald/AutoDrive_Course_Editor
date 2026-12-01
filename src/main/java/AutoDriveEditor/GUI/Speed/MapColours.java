package AutoDriveEditor.GUI.Speed;

import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;
import org.w3c.dom.Element;

import java.awt.*;

import static AutoDriveEditor.Classes.Util_Classes.XMLUtils.getStringValue;
import static AutoDriveEditor.XMLConfig.EditorXML.bSpeedView;

/**
 * What the map colours, set in the action bar's Map colours menu: the nodes by their type or by
 * AutoDrive's speed there (the speed view), the links by their direction, their priority or the
 * speed at their ends. Nodes is the speed view's own setting; Links is kept as {@code LinkColours}
 * in EditorConfig.xml. A change tells the View listeners, so the Legend and the button follow.
 */
public final class MapColours {

    public enum Nodes {
        TYPE("mapcolours_nodes_type"), SPEED("mapcolours_nodes_speed");

        public final String localeKey;

        Nodes(String localeKey) { this.localeKey = localeKey; }
    }

    public enum Links {
        DIRECTION("mapcolours_links_direction"), PRIORITY("mapcolours_links_priority"), SPEED("mapcolours_links_speed");

        public final String localeKey;

        Links(String localeKey) { this.localeKey = localeKey; }
    }

    /** The element that keeps the Links mode in EditorConfig.xml. */
    public static final String LINKS_XML_KEY = "LinkColours";

    /** Links › Priority: a colour-blind-safe blue and orange pair; orange already means secondary in the default colours. */
    public static final Color PRIORITY_MAIN = new Color(0x0571B0);
    public static final Color PRIORITY_SECONDARY = new Color(0xE66101);

    private static volatile Links links = Links.DIRECTION;

    private MapColours() {}

    public static Nodes nodes() { return bSpeedView ? Nodes.SPEED : Nodes.TYPE; }

    /** Nodes › Speed is the speed view: every other switch of it follows. */
    public static void setNodes(Nodes mode) { ViewState.setShown(ViewItem.SPEED_VIEW, mode == Nodes.SPEED); }

    public static Links links() { return links; }

    public static void setLinks(Links mode) {
        if (mode == null || mode == links) return;
        links = mode;
        ViewState.fireChanged();
        if (AutoDriveEditor.AutoDriveEditor.editorSplitPane != null) AutoDriveEditor.AutoDriveEditor.getMapPanel().repaint();
    }

    /** @return true while both groups are on their default, Nodes Type and Links Direction */
    public static boolean isDefault() { return nodes() == Nodes.TYPE && links == Links.DIRECTION; }

    /** @return true while the speeds show somewhere on the map, so the Legend shows the ramp */
    public static boolean showsSpeeds() { return nodes() == Nodes.SPEED || links == Links.SPEED; }

    public static Color priorityColour(boolean secondary) { return secondary ? PRIORITY_SECONDARY : PRIORITY_MAIN; }

    /** @return the colour of a link between nodes of these speeds, the slower one's; null while either is unknown */
    public static Color speedColour(NodeSpeed a, NodeSpeed b) {
        if (a == null || b == null) return null;
        return SpeedView.colourOf(a.kmh <= b.kmh ? a : b);
    }

    /** The Links mode saved in the config, Direction when there is none or it is not known. */
    public static Links readLinks(Element root) {
        String value = getStringValue(root, LINKS_XML_KEY, Links.DIRECTION.name());
        for (Links m : Links.values()) if (m.name().equalsIgnoreCase(value.trim())) return m;
        return Links.DIRECTION;
    }
}
