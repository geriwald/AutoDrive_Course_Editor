package AutoDriveEditor.GUI.View;

import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.*;

import static org.junit.Assert.*;

public class ViewStateTest {

    private boolean text, undo, copy, help, legend;

    @Before
    public void save() {
        text = EditorXML.bTextPanelVisible;
        undo = EditorXML.bUndoRedoVisible;
        copy = EditorXML.bCopyPasteVisible;
        help = EditorXML.helpPanelState.visible;
        legend = EditorXML.legendPanelState.visible;
        ViewState.clearForTests();
    }

    @After
    public void restore() {
        EditorXML.bTextPanelVisible = text;
        EditorXML.bUndoRedoVisible = undo;
        EditorXML.bCopyPasteVisible = copy;
        EditorXML.helpPanelState.visible = help;
        EditorXML.legendPanelState.visible = legend;
        ViewState.clearForTests();
    }

    @Test
    public void theMenuListsThePanelsFirstThenTheBars() {
        assertEquals(Arrays.asList(ViewItem.HELP_PANEL, ViewItem.LEGEND_PANEL, ViewItem.TEXT_PANEL,
                ViewItem.UNDO_REDO, ViewItem.COPY_PASTE), Arrays.asList(ViewItem.values()));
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
        ViewState.setApplier(ViewItem.HELP_PANEL, applied::add);
        ViewState.addListener(() -> heard.add("changed"));
        ViewState.setShown(ViewItem.HELP_PANEL, true);
        ViewState.toggle(ViewItem.HELP_PANEL);
        assertEquals(Arrays.asList(true, false), applied);
        assertEquals(2, heard.size());
    }

    @Test
    public void everyItemHasAnEnglishLabel() {
        ResourceBundle en = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
        assertTrue(en.containsKey("menu_view"));
        for (ViewItem item : ViewItem.values()) assertTrue(item.localeKey, en.containsKey(item.localeKey));
    }
}
