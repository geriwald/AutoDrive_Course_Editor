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
    public void theBannerShowsFiveCardsWithTheirTitles() {
        WhatsNewBanner banner = banner(page(1280, 800));
        assertNotNull("banner on the start page", banner);
        List<WhatsNewBanner.FeatureCard> cards = banner.getCards();
        String[] keys = {"controls", "paths", "autodrive", "checks", "tools"};
        assertEquals(keys.length, cards.size());
        for (int i = 0; i < keys.length; i++) {
            assertEquals(getLocaleString("whatsnew_" + keys[i] + "_title"), cards.get(i).getTitle());
            assertFalse(cards.get(i).getTitle().startsWith("whatsnew_"));
        }
        assertEquals("Optimised for AutoDrive", cards.get(2).getTitle());
        assertEquals("the reserved card comes last", "Smart tools", cards.get(4).getTitle());
    }

    @Test
    public void oneSentencePerParagraphWithOneOrTwoHighlights() {
        List<WhatsNewBanner.FeatureCard> cards = banner(page(1280, 800)).getCards();
        for (WhatsNewBanner.FeatureCard card : cards) {
            if (card == cards.get(4)) continue;
            String text = card.getText();
            assertFalse("no markup left in " + text, text.contains("*"));
            List<Integer> highlights = card.highlightsPerParagraph();
            assertTrue(card.getTitle() + " has several paragraphs", highlights.size() >= 2);
            assertEquals(highlights.size(), text.split("\n").length);
            for (String sentence : text.split("\n")) assertTrue("one sentence: " + sentence, sentence.endsWith(".") && !sentence.substring(0, sentence.length() - 1).contains(". "));
            for (int n : highlights) assertTrue(card.getTitle() + ": 1 or 2 highlights per sentence, got " + n, n >= 1 && n <= 2);
        }
    }

    @Test
    public void checksNameFixHeightAndSmartToolsIsKeptEmpty() {
        List<WhatsNewBanner.FeatureCard> cards = banner(page(1280, 800)).getCards();
        assertEquals("Smart tools", cards.get(4).getTitle());
        assertEquals("", cards.get(4).getText());
        assertTrue(cards.get(4).highlightsPerParagraph().isEmpty());
        assertTrue(cards.get(1).getText().contains("Resample"));
        assertTrue(cards.get(2).getText().contains("Speed view"));
        assertTrue(cards.get(3).getText().contains("Fix height"));
        assertFalse(cards.get(3).getText().contains("Subdivide"));
        for (WhatsNewBanner.FeatureCard c : cards) assertFalse(c.getText().toLowerCase().contains("parking"));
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

    private static List<Integer> rowSizes(List<WhatsNewBanner.FeatureCard> cards) {
        java.util.List<Integer> rows = new java.util.ArrayList<>();
        int y = Integer.MIN_VALUE;
        for (WhatsNewBanner.FeatureCard c : cards) {
            if (c.getY() != y) { rows.add(0); y = c.getY(); }
            rows.set(rows.size() - 1, rows.get(rows.size() - 1) + 1);
        }
        return rows;
    }

    @Test
    public void fiveInARowWhenWideThreeAndTwoInBetweenTwoColumnsWhenNarrow() {
        assertEquals(java.util.Arrays.asList(5), rowSizes(banner(page(1280, 800)).getCards()));
        assertEquals(java.util.Arrays.asList(3, 2), rowSizes(banner(page(1100, 800)).getCards()));
        assertEquals(java.util.Arrays.asList(2, 2, 1), rowSizes(banner(page(860, 800)).getCards()));
        assertEquals(java.util.Arrays.asList(1, 1, 1, 1, 1), rowSizes(banner(page(420, 800)).getCards()));
        for (int width : new int[]{1280, 1100, 860, 420}) {
            WhatsNewBanner banner = banner(page(width, 800));
            for (WhatsNewBanner.FeatureCard c : banner.getCards()) {
                assertTrue(c.getX() >= 0 && c.getX() + c.getWidth() <= banner.getWidth());
                assertTrue("readable width at " + width, c.getWidth() >= 190 || width < 500);
            }
        }
    }

    @Test
    public void cardsOfARowAreAsTallAsTheirText() {
        for (int width : new int[]{1280, 1100, 860, 420}) {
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
