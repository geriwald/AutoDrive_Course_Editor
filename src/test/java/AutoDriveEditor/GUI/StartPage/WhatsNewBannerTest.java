package AutoDriveEditor.GUI.StartPage;

import AutoDriveEditor.GUI.Menus.FileMenu.RecentFilesMenu;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.swing.*;
import java.awt.*;
import java.util.List;

import static AutoDriveEditor.GUI.MapPanel.CONFIG_SAVEGAME;
import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static org.junit.Assert.*;

/** The start page banner that presents what this edition adds: four cards, a Hide button that is remembered. */
public class WhatsNewBannerTest {

    private boolean savedShow;

    @Before
    public void setUp() {
        LocaleManager.setLocale();
        // the saved config holds the key bindings, run alone this test has none yet
        if (ShortcutManager.getAllShortcuts() == null) {
            new ShortcutManager();
            ShortcutManager.addAllDefaultShortcuts();
        }
        savedShow = EditorXML.bShowWhatsNew;
        EditorXML.bShowWhatsNew = true;
        RecentFilesMenu.recentFilesList.clear();
        RecentFilesMenu.recentFilesList.add(new RecentFilesMenu.RecentEntry("/nowhere/a/AutoDrive_config.xml", CONFIG_SAVEGAME, 1L));
        RecentFilesMenu.recentFilesList.add(new RecentFilesMenu.RecentEntry("/nowhere/b/AutoDrive_config.xml", CONFIG_SAVEGAME, 2L));
    }

    @After
    public void tearDown() {
        EditorXML.bShowWhatsNew = savedShow;
        RecentFilesMenu.recentFilesList.clear();
    }

    private static StartPage page(int w, int h) {
        StartPage page = new StartPage("/nowhere/");
        page.setSize(w, h);
        page.doLayout();
        WhatsNewBanner banner = banner(page);
        if (banner != null) banner.doLayout();
        return page;
    }

    private static WhatsNewBanner banner(StartPage page) {
        for (Component c : page.getComponents()) if (c instanceof WhatsNewBanner) return (WhatsNewBanner) c;
        return null;
    }

    @Test
    public void theBannerShowsFourCardsWithTheirTitles() {
        WhatsNewBanner banner = banner(page(1280, 800));
        assertNotNull("banner on the start page", banner);
        List<WhatsNewBanner.FeatureCard> cards = banner.getCards();
        assertEquals(4, cards.size());
        assertEquals(getLocaleString("whatsnew_controls_title"), cards.get(0).getTitle());
        assertEquals(getLocaleString("whatsnew_paths_title"), cards.get(1).getTitle());
        assertEquals(getLocaleString("whatsnew_autodrive_title"), cards.get(2).getTitle());
        assertEquals(getLocaleString("whatsnew_checks_title"), cards.get(3).getTitle());
        for (WhatsNewBanner.FeatureCard card : cards) {
            assertFalse(card.getTitle().startsWith("whatsnew_"));
            assertFalse(card.getText().isEmpty());
        }
    }

    @Test
    public void theBannerSitsBelowTheRecentCardsSoTheyStayInView() {
        StartPage page = page(1280, 800);
        WhatsNewBanner banner = banner(page);
        int cardsBottom = 0;
        for (Component c : page.getComponents()) {
            if (c instanceof JLabel || c == banner) continue;
            cardsBottom = Math.max(cardsBottom, c.getY() + c.getHeight());
        }
        assertTrue("recent cards in the first screen", cardsBottom < 800);
        assertTrue("banner below the cards", banner.getY() >= cardsBottom + 16);
        assertTrue("banner fits the page width", banner.getX() >= 0 && banner.getX() + banner.getWidth() <= 1280);
    }

    @Test
    public void fourCardsSideBySideWhenWideTwoByTwoWhenNarrow() {
        List<WhatsNewBanner.FeatureCard> wide = banner(page(1280, 800)).getCards();
        for (WhatsNewBanner.FeatureCard c : wide) assertEquals(wide.get(0).getY(), c.getY());
        assertTrue(wide.get(0).getX() < wide.get(1).getX() && wide.get(2).getX() < wide.get(3).getX());

        List<WhatsNewBanner.FeatureCard> narrow = banner(page(760, 700)).getCards();
        assertEquals(narrow.get(0).getY(), narrow.get(1).getY());
        assertEquals(narrow.get(2).getY(), narrow.get(3).getY());
        assertTrue(narrow.get(2).getY() > narrow.get(0).getY());
        assertEquals(narrow.get(0).getX(), narrow.get(2).getX());
        for (WhatsNewBanner.FeatureCard c : narrow) assertTrue(c.getX() + c.getWidth() <= narrow.get(0).getParent().getWidth());
    }

    @Test
    public void cardsOfARowAreAsTallAsTheirText() {
        for (int width : new int[]{1280, 760, 420}) {
            for (WhatsNewBanner.FeatureCard c : banner(page(width, 800)).getCards()) {
                assertTrue("card tall enough for its text at " + width, c.getHeight() >= c.getPreferredHeight(c.getWidth()));
            }
        }
    }

    @Test
    public void hideRemovesTheBannerAndIsRemembered() throws Exception {
        StartPage page = page(1280, 800);
        banner(page).hide.doClick();
        assertFalse(EditorXML.bShowWhatsNew);
        assertNull(banner(page));
        assertNull("still hidden on a new start page", banner(page(1280, 800)));

        Document doc = EditorXML.buildConfigDocument();
        Element root = doc.getDocumentElement();
        assertEquals("false", root.getElementsByTagName("StartPageWhatsNew").item(0).getTextContent());
        assertFalse(EditorXML.readShowWhatsNew(root));
        EditorXML.bShowWhatsNew = true;
        assertTrue(EditorXML.readShowWhatsNew(EditorXML.buildConfigDocument().getDocumentElement()));
    }

    @Test
    public void shownByDefaultForAnOldConfigWithoutTheKey() throws Exception {
        Document doc = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element root = doc.createElement("EditorConfig");
        doc.appendChild(root);
        assertTrue(EditorXML.readShowWhatsNew(root));
    }
}
