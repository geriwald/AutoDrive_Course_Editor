package AutoDriveEditor.GUI;

import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.Help.LegendPanel;
import AutoDriveEditor.GUI.Labels.MapLabelRenderer.HoverRow;
import AutoDriveEditor.GUI.Speed.SpeedView;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.EditorKeyActions;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.w3c.dom.Element;

import javax.swing.*;
import java.awt.*;
import java.util.List;

import static org.junit.Assert.*;

/** The speed view's toggles, its setting, its Legend section and its hover row. */
public class SpeedViewTest {

    private boolean saved;

    @Before
    public void save() {
        SharedToolbar.get();
        saved = EditorXML.bSpeedView;
    }

    @After
    public void restore() {
        ViewState.setShown(ViewItem.SPEED_VIEW, saved);
    }

    @Test
    public void theViewMenuItemComesAfterTheCheckBadges() {
        List<ViewItem> items = java.util.Arrays.asList(ViewItem.values());
        assertEquals(items.indexOf(ViewItem.CHECK_BADGES) + 1, items.indexOf(ViewItem.SPEED_VIEW));
        assertEquals("Speed View", LocaleManager.getLocaleString(ViewItem.SPEED_VIEW.localeKey));
    }

    @Test
    public void theModeIsASettingKeptInTheConfig() throws Exception {
        ViewState.setShown(ViewItem.SPEED_VIEW, true);
        assertTrue(EditorXML.bSpeedView);
        assertTrue(SpeedView.isOn());
        Element root = EditorXML.buildConfigDocument().getDocumentElement();
        assertEquals("true", root.getElementsByTagName("SpeedView").item(0).getTextContent());
        EditorXML.bSpeedView = false;
        EditorXML.readSpeedView(root);
        assertTrue(EditorXML.bSpeedView);
        // off for a profile without the key
        Element empty = EditorXML.buildConfigDocument().createElement("EditorConfig");
        EditorXML.readSpeedView(empty);
        assertFalse(EditorXML.bSpeedView);
    }

    @Test
    public void theDisplayGroupButtonTogglesTheModeAndFollowsIt() {
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        AutoDriveEditor.AutoDriveEditor.buttonManager.enableAllButtons();
        AbstractButton button = SharedToolbar.byId("SpeedViewButton").getButton();
        assertEquals("Display", SharedToolbar.byId("SpeedViewButton").getButtonPanel());
        button.doClick();
        assertTrue(EditorXML.bSpeedView);
        assertTrue(button.isSelected());
        // the menu or the key turns it off: the button follows (a fresh button, as other tests
        // clear the View listeners the shared toolbar registered)
        AutoDriveEditor.GUI.Buttons.Toolbar.Display.SpeedViewButton fresh = new AutoDriveEditor.GUI.Buttons.Toolbar.Display.SpeedViewButton(new JPanel());
        assertTrue(fresh.getButton().isSelected());
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        assertFalse(fresh.getButton().isSelected());
    }

    @Test
    public void theKeybindActionHasNoDefaultKey() {
        Shortcut s = ShortcutManager.getDefaultShortcutByID(ShortcutManager.ShortcutID.SPEED_VIEW_SHORTCUT);
        assertNotNull(s);
        assertEquals(0, s.getKeyCode());
        assertEquals("Speed View", LocaleManager.getLocaleString(s.getPropertiesString()));
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        EditorKeyActions.toggleSpeedView();
        assertTrue(EditorXML.bSpeedView);
        EditorKeyActions.toggleSpeedView();
        assertFalse(EditorXML.bSpeedView);
    }

    private static boolean hasText(Container c, String text) {
        for (Component child : c.getComponents()) {
            if (child instanceof JLabel && text.equals(((JLabel) child).getText())) return true;
            if (child instanceof Container && hasText((Container) child, text)) return true;
        }
        return false;
    }

    @Test
    public void theLegendShowsTheRampOnlyWhileTheModeIsOn() {
        String title = LocaleManager.getLocaleString("help_section_speed_view");
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        LegendPanel legend = new LegendPanel();
        assertFalse(hasText(legend, title));
        ViewState.setShown(ViewItem.SPEED_VIEW, true);
        legend.refresh();
        assertTrue(hasText(legend, title));
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        legend.refresh();
        assertFalse(hasText(legend, title));
    }

    @Test
    public void theHoverBoxShowsTheSpeedWhileTheModeIsOn() {
        NodeSpeed slow = new NodeSpeed(23.75);
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        assertNull(SpeedView.hoverRow(slow));
        ViewState.setShown(ViewItem.SPEED_VIEW, true);
        HoverRow row = SpeedView.hoverRow(slow);
        assertEquals("Speed: 24 km/h, turn 24°", row.text());
        // led by a dot in the node's colour
        assertNotNull(row.icon(12));
        assertEquals("Speed: no limit, turn 2°", SpeedView.hoverRow(new NodeSpeed(2)).text());
        assertEquals("Speed: 3 km/h, turn 90°", SpeedView.hoverRow(new NodeSpeed(90)).text());
        assertNull(SpeedView.hoverRow(null));
    }

    @Test
    public void nodeImagesAreCachedPerColourAndSize() {
        Image a = SpeedView.nodeImage(Color.ORANGE, 9);
        assertSame(a, SpeedView.nodeImage(Color.ORANGE, 9));
        assertEquals(9, a.getWidth(null));
        assertNotSame(a, SpeedView.nodeImage(Color.ORANGE, 11));
    }

    // the edge pixel on the left of the disc's middle row
    private static int edgeLuma(Color fill) {
        java.awt.image.BufferedImage img = SpeedView.nodeImage(fill, 11);
        int rgb = img.getRGB(0, 5);
        return (int) (0.299 * ((rgb >> 16) & 255) + 0.587 * ((rgb >> 8) & 255) + 0.114 * (rgb & 255));
    }

    @Test
    public void aDarkNodeGetsALightEdgeSoItReadsOnDarkGround() {
        // 3 km/h dark red: a light edge; 60 km/h yellow: a dark one
        Color crawl = AutoDriveEditor.GUI.Speed.SpeedRamp.colourOf(3), fast = AutoDriveEditor.GUI.Speed.SpeedRamp.colourOf(60);
        assertTrue(edgeLuma(crawl) > 100);
        assertTrue(edgeLuma(fast) < 150);
    }
}
