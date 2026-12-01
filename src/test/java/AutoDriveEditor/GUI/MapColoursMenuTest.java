package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.ActionBar.ConfigPanel.MapColoursButton;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.LegendPanel;
import AutoDriveEditor.GUI.Speed.MapColours;
import AutoDriveEditor.GUI.Speed.MapColours.Links;
import AutoDriveEditor.GUI.Speed.MapColours.Nodes;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.w3c.dom.Element;

import javax.swing.*;
import java.awt.*;

import static org.junit.Assert.*;

/** The action bar's Map colours button: its menu, its sync with the speed view, its setting and its badge. */
public class MapColoursMenuTest {

    private boolean savedSpeedView;
    private Links savedLinks;

    @Before
    public void save() {
        SharedToolbar.get();
        savedSpeedView = EditorXML.bSpeedView;
        savedLinks = MapColours.links();
    }

    @After
    public void restore() {
        ViewState.setShown(ViewItem.SPEED_VIEW, savedSpeedView);
        MapColours.setLinks(savedLinks);
    }

    private static MapColoursButton button() {
        for (BaseButton b : ActionBar.barButtons()) if (b instanceof MapColoursButton) return (MapColoursButton) b;
        throw new AssertionError("no Map colours button in the action bar");
    }

    private static JRadioButtonMenuItem item(JPopupMenu menu, String key) {
        // Nodes and Links both have a "Speed": the item is named by its locale key
        for (Component c : menu.getComponents()) {
            if (c instanceof JRadioButtonMenuItem && key.equals(c.getName())) {
                assertEquals(LocaleManager.getLocaleString(key), ((JRadioButtonMenuItem) c).getText());
                return (JRadioButtonMenuItem) c;
            }
        }
        throw new AssertionError("no menu item " + key);
    }

    @Test
    public void theActionBarHasTheButtonNamedMapColours() {
        MapColoursButton b = button();
        assertEquals("Map colours", b.toolTipName());
        assertNotNull(b.toolTipDescription());
        assertTrue(b.getButton().getToolTipText().startsWith("Map colours"));
    }

    @Test
    public void theMenuHasTheTwoGroupsWithTheCurrentChoicesChecked() {
        MapColours.setNodes(Nodes.TYPE);
        MapColours.setLinks(Links.PRIORITY);
        JPopupMenu menu = button().menu();
        assertTrue(item(menu, "mapcolours_nodes_type").isSelected());
        assertFalse(item(menu, "mapcolours_nodes_speed").isSelected());
        assertFalse(item(menu, "mapcolours_links_direction").isSelected());
        assertTrue(item(menu, "mapcolours_links_priority").isSelected());
        assertFalse(item(menu, "mapcolours_links_speed").isSelected());
    }

    @Test
    public void nodesSpeedIsTheSpeedView() {
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        item(button().menu(), "mapcolours_nodes_speed").doClick();
        assertTrue(EditorXML.bSpeedView);
        assertEquals(Nodes.SPEED, MapColours.nodes());
        // the speed view turned off elsewhere (View menu, Speed row): the menu follows
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        assertEquals(Nodes.TYPE, MapColours.nodes());
        assertTrue(item(button().menu(), "mapcolours_nodes_type").isSelected());
        ViewState.setShown(ViewItem.SPEED_VIEW, true);
        assertTrue(item(button().menu(), "mapcolours_nodes_speed").isSelected());
    }

    @Test
    public void choosingALinksModeSetsIt() {
        MapColours.setLinks(Links.DIRECTION);
        item(button().menu(), "mapcolours_links_speed").doClick();
        assertEquals(Links.SPEED, MapColours.links());
        item(button().menu(), "mapcolours_links_direction").doClick();
        assertEquals(Links.DIRECTION, MapColours.links());
    }

    @Test
    public void theLinksModeIsKeptInTheConfig() throws Exception {
        MapColours.setLinks(Links.PRIORITY);
        Element root = EditorXML.buildConfigDocument().getDocumentElement();
        assertEquals("PRIORITY", root.getElementsByTagName(MapColours.LINKS_XML_KEY).item(0).getTextContent());
        MapColours.setLinks(Links.DIRECTION);
        assertEquals(Links.PRIORITY, MapColours.readLinks(root));
        // Direction for a profile without the key, or with an unknown value
        Element empty = EditorXML.buildConfigDocument().createElement("EditorConfig");
        assertEquals(Links.DIRECTION, MapColours.readLinks(empty));
        Element odd = EditorXML.buildConfigDocument().createElement("EditorConfig");
        Element v = odd.getOwnerDocument().createElement(MapColours.LINKS_XML_KEY);
        v.setTextContent("RAINBOW");
        odd.appendChild(v);
        assertEquals(Links.DIRECTION, MapColours.readLinks(odd));
    }

    @Test
    public void theBadgeShowsWhenAGroupIsNotOnItsDefault() {
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        MapColours.setLinks(Links.DIRECTION);
        assertTrue(MapColours.isDefault());
        assertFalse(button().showsBadge());
        MapColours.setLinks(Links.SPEED);
        assertTrue(button().showsBadge());
        MapColours.setLinks(Links.DIRECTION);
        ViewState.setShown(ViewItem.SPEED_VIEW, true);
        assertTrue(button().showsBadge());
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        assertFalse(button().showsBadge());
    }

    @Test
    public void theBadgeIsDrawnOnTheIcon() {
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        MapColours.setLinks(Links.DIRECTION);
        int plain = paintedPixels(button().getButton().getIcon());
        MapColours.setLinks(Links.PRIORITY);
        assertTrue(paintedPixels(button().getButton().getIcon()) > plain);
    }

    private static int paintedPixels(Icon icon) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(icon.getIconWidth(), icon.getIconHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        icon.paintIcon(new JButton(), g, 0, 0);
        g.dispose();
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) if ((img.getRGB(x, y) >>> 24) > 0) n++;
        return n;
    }

    private static boolean hasText(Container c, String text) {
        for (Component child : c.getComponents()) {
            if (child instanceof JLabel && text.equals(((JLabel) child).getText())) return true;
            if (child instanceof Container && hasText((Container) child, text)) return true;
        }
        return false;
    }

    @Test
    public void theLegendShowsTheSpeedSectionForNodesOrLinksOnSpeed() {
        String title = LocaleManager.getLocaleString("help_section_speed_view");
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        MapColours.setLinks(Links.DIRECTION);
        LegendPanel legend = new LegendPanel();
        assertFalse(hasText(legend, title));
        MapColours.setLinks(Links.SPEED);
        legend.refresh();
        assertTrue(hasText(legend, title));
        MapColours.setLinks(Links.PRIORITY);
        legend.refresh();
        assertFalse(hasText(legend, title));
        assertTrue(hasText(legend, LocaleManager.getLocaleString("help_section_link_priority")));
    }

    @Test
    public void theLegendShowsTheDirectionColoursOnlyForLinksOnDirection() {
        String connections = LocaleManager.getLocaleString("help_section_connections");
        String priority = LocaleManager.getLocaleString("help_section_link_priority");
        String speed = LocaleManager.getLocaleString("help_section_speed_view");
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        MapColours.setLinks(Links.DIRECTION);
        LegendPanel legend = new LegendPanel();
        assertTrue(hasText(legend, connections));
        MapColours.setLinks(Links.PRIORITY);
        legend.refresh();
        assertFalse(hasText(legend, connections));
        assertTrue(hasText(legend, priority));
        MapColours.setLinks(Links.SPEED);
        legend.refresh();
        assertFalse(hasText(legend, connections));
        assertTrue(hasText(legend, speed));
    }
}
