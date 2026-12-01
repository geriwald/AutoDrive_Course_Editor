package AutoDriveEditor.GUI.View;

import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

public class ViewStateTest {

    private boolean text, undo, copy, help, legend, checks, actionBar, toolBar, tool;

    @Before
    public void save() {
        text = EditorXML.bTextPanelVisible;
        undo = EditorXML.bUndoRedoVisible;
        copy = EditorXML.bCopyPasteVisible;
        help = EditorXML.helpPanelState.visible;
        tool = EditorXML.toolPanelState.visible;
        legend = EditorXML.legendPanelState.visible;
        checks = EditorXML.checksPanelState.visible;
        actionBar = EditorXML.bActionBarVisible;
        toolBar = EditorXML.bToolBarVisible;
        ViewState.clearForTests();
    }

    @After
    public void restore() {
        EditorXML.bTextPanelVisible = text;
        EditorXML.bUndoRedoVisible = undo;
        EditorXML.bCopyPasteVisible = copy;
        EditorXML.helpPanelState.visible = help;
        EditorXML.toolPanelState.visible = tool;
        EditorXML.legendPanelState.visible = legend;
        EditorXML.checksPanelState.visible = checks;
        EditorXML.bActionBarVisible = actionBar;
        EditorXML.bToolBarVisible = toolBar;
        ViewState.clearForTests();
    }

    @Test
    public void theMenuListsThePanelsFirstThenTheBars() {
        assertEquals(Arrays.asList(ViewItem.TOOL_PANEL, ViewItem.HELP_PANEL, ViewItem.LEGEND_PANEL, ViewItem.CHECKS_PANEL, ViewItem.CHECK_BADGES, ViewItem.SPEED_VIEW, ViewItem.ACTION_BAR, ViewItem.TOOL_BAR,
                ViewItem.TEXT_PANEL, ViewItem.UNDO_REDO, ViewItem.COPY_PASTE), Arrays.asList(ViewItem.values()));
    }

    @Test
    public void itemsKeepTheirConfigFlags() {
        EditorXML.bTextPanelVisible = true;
        assertTrue(ViewState.isShown(ViewItem.TEXT_PANEL));
        ViewState.setShown(ViewItem.TEXT_PANEL, false);
        assertFalse(EditorXML.bTextPanelVisible);
        ViewState.setShown(ViewItem.UNDO_REDO, false);
        assertFalse(EditorXML.bUndoRedoVisible);
        ViewState.setShown(ViewItem.COPY_PASTE, true);
        assertTrue(EditorXML.bCopyPasteVisible);
        ViewState.setShown(ViewItem.HELP_PANEL, true);
        assertTrue(EditorXML.helpPanelState.visible);
        ViewState.setShown(ViewItem.LEGEND_PANEL, true);
        assertTrue(EditorXML.legendPanelState.visible);
    }

    @Test
    public void settingAnItemAppliesItAndTellsTheListeners() {
        List<Boolean> applied = new ArrayList<>();
        List<String> heard = new ArrayList<>();
        ViewState.setConfigLoaded(true);
        ViewState.setApplier(ViewItem.HELP_PANEL, applied::add);
        ViewState.addListener(() -> heard.add("changed"));
        ViewState.setShown(ViewItem.HELP_PANEL, true);
        ViewState.toggle(ViewItem.HELP_PANEL);
        assertEquals(Arrays.asList(true, false), applied);
        assertEquals(2, heard.size());
    }

    @Test
    public void panelsStayHiddenOnTheStartPageWithoutLosingTheirSetting() {
        List<Boolean> help = new ArrayList<>();
        List<Boolean> legend = new ArrayList<>();
        ViewState.setApplier(ViewItem.HELP_PANEL, help::add);
        ViewState.setApplier(ViewItem.LEGEND_PANEL, legend::add);
        ViewState.setConfigLoaded(false);
        ViewState.setShown(ViewItem.HELP_PANEL, true);
        assertTrue(ViewState.isShown(ViewItem.HELP_PANEL));
        assertTrue(EditorXML.helpPanelState.visible);
        assertFalse(ViewState.isDisplayed(ViewItem.HELP_PANEL));
        assertEquals(Boolean.FALSE, help.get(help.size() - 1));

        ViewState.setConfigLoaded(true);
        assertTrue(ViewState.isDisplayed(ViewItem.HELP_PANEL));
        assertEquals(Boolean.TRUE, help.get(help.size() - 1));
        assertTrue(EditorXML.helpPanelState.visible);

        EditorXML.legendPanelState.visible = false;
        ViewState.setConfigLoaded(true);
        assertEquals(Boolean.FALSE, legend.get(legend.size() - 1));

        // back to the start page: hidden again, setting kept
        ViewState.setConfigLoaded(false);
        assertEquals(Boolean.FALSE, help.get(help.size() - 1));
        assertTrue(EditorXML.helpPanelState.visible);
    }

    @Test
    public void theChecksPanelKeepsItsStateAndHidesOnTheStartPage() {
        List<Boolean> applied = new ArrayList<>();
        ViewState.setApplier(ViewItem.CHECKS_PANEL, applied::add);
        ViewState.setConfigLoaded(false);
        ViewState.setShown(ViewItem.CHECKS_PANEL, true);
        assertTrue(EditorXML.checksPanelState.visible);
        assertFalse(ViewState.isDisplayed(ViewItem.CHECKS_PANEL));
        ViewState.setConfigLoaded(true);
        assertTrue(ViewState.isDisplayed(ViewItem.CHECKS_PANEL));
        ViewState.setShown(ViewItem.CHECKS_PANEL, false);
        assertFalse(EditorXML.checksPanelState.visible);
        // start page, still hidden once shown, config loaded, closed
        assertEquals(Arrays.asList(false, false, true, false), applied);
    }

    @Test
    public void theToolPanelIsShownByDefaultKeepsItsFlagAndHidesOnTheStartPage() {
        assertTrue(EditorXML.DEFAULT_TOOL_PANEL_VISIBLE);
        assertEquals("ToolPanel", EditorXML.toolPanelState.prefix);
        List<Boolean> applied = new ArrayList<>();
        ViewState.setApplier(ViewItem.TOOL_PANEL, applied::add);
        ViewState.setConfigLoaded(false);
        ViewState.setShown(ViewItem.TOOL_PANEL, true);
        assertTrue(EditorXML.toolPanelState.visible);
        assertFalse(ViewState.isDisplayed(ViewItem.TOOL_PANEL));
        ViewState.setConfigLoaded(true);
        assertTrue(ViewState.isDisplayed(ViewItem.TOOL_PANEL));
        ViewState.setShown(ViewItem.TOOL_PANEL, false);
        assertFalse(EditorXML.toolPanelState.visible);
        assertEquals(Arrays.asList(false, false, true, false), applied);
    }

    @Test
    public void theChecksPanelIsShownByDefaultAndSavedUnderItsOwnKeys() {
        assertTrue(EditorXML.DEFAULT_CHECKS_PANEL_VISIBLE);
        assertEquals("ChecksPanel", EditorXML.checksPanelState.prefix);
    }

    @Test
    public void theCheckBadgesAreShownByDefaultAndKeepTheirFlag() {
        boolean saved = EditorXML.bShowCheckBadges;
        try {
            assertTrue(EditorXML.DEFAULT_SHOW_CHECK_BADGES);
            ViewState.setShown(ViewItem.CHECK_BADGES, false);
            assertFalse(EditorXML.bShowCheckBadges);
            ViewState.toggle(ViewItem.CHECK_BADGES);
            assertTrue(EditorXML.bShowCheckBadges);
        } finally {
            EditorXML.bShowCheckBadges = saved;
        }
    }

    @Test
    public void theBarsAndTheTextPanelIgnoreTheStartPage() {
        ViewState.setConfigLoaded(false);
        EditorXML.bTextPanelVisible = true;
        EditorXML.bUndoRedoVisible = true;
        assertTrue(ViewState.isDisplayed(ViewItem.TEXT_PANEL));
        assertTrue(ViewState.isDisplayed(ViewItem.UNDO_REDO));
    }

    @Test
    public void theBarsAreShownByDefault() {
        assertTrue(new EditorXMLDefaults().actionBar);
        assertTrue(new EditorXMLDefaults().toolBar);
    }

    @Test
    public void theBarsKeepTheirConfigFlagsAndIgnoreTheStartPage() {
        List<Boolean> applied = new ArrayList<>();
        ViewState.setApplier(ViewItem.TOOL_BAR, applied::add);
        ViewState.setConfigLoaded(false);
        ViewState.setShown(ViewItem.ACTION_BAR, false);
        assertFalse(EditorXML.bActionBarVisible);
        ViewState.setShown(ViewItem.TOOL_BAR, false);
        assertFalse(EditorXML.bToolBarVisible);
        ViewState.setShown(ViewItem.TOOL_BAR, true);
        assertTrue(EditorXML.bToolBarVisible);
        assertTrue(ViewState.isDisplayed(ViewItem.TOOL_BAR));
        assertEquals(Arrays.asList(false, true), applied);
    }

    /** The values EditorXML starts with, before any config file is read. */
    private static class EditorXMLDefaults {
        final boolean actionBar = EditorXML.DEFAULT_ACTION_BAR_VISIBLE;
        final boolean toolBar = EditorXML.DEFAULT_TOOL_BAR_VISIBLE;
    }

    @Test
    public void everyItemHasAnEnglishLabel() {
        ResourceBundle en = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
        assertTrue(en.containsKey("menu_view"));
        for (ViewItem item : ViewItem.values()) assertTrue(item.localeKey, en.containsKey(item.localeKey));
    }
}
