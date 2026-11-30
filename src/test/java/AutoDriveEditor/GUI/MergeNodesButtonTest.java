package AutoDriveEditor.GUI;

import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedList;

import static org.junit.Assert.*;

public class MergeNodesButtonTest {

    private final MapNode a = new MapNode(1, 0, 50, 0, 0, false), b = new MapNode(2, 5, 50, 0, 0, false);

    @Before
    public void setUp() {
        SharedToolbar.reset();
        RoadMap.networkNodesList = new LinkedList<>(Arrays.asList(a, b));
        AutoDriveEditor.AutoDriveEditor.buttonManager.enableAllButtons();
    }

    @After
    public void tearDown() {
        MultiSelectManager.clearMultiSelection();
        RoadMap.networkNodesList = null;
    }

    private static AbstractButton button() {
        return SharedToolbar.byId("MergeNodesButton").getButton();
    }

    @Test
    public void theButtonNeedsTwoSelectedNodes() {
        MultiSelectManager.clearMultiSelection();
        assertFalse(button().isEnabled());
        MultiSelectManager.selectOnly(Collections.singletonList(a));
        assertFalse(button().isEnabled());
        MultiSelectManager.selectOnly(Arrays.asList(a, b));
        assertTrue(button().isEnabled());
        MultiSelectManager.clearMultiSelection();
        assertFalse(button().isEnabled());
    }

    @Test
    public void clickingItLeavesTheCurrentToolOn() {
        AutoDriveEditor.GUI.Buttons.BaseButton select = SharedToolbar.byId("MultiSelectButton");
        select.getButton().doClick();
        MultiSelectManager.selectOnly(Collections.singletonList(a));
        button().doClick();   // greyed: nothing happens
        assertSame(select, AutoDriveEditor.AutoDriveEditor.buttonManager.getCurrentButton());
        AutoDriveEditor.AutoDriveEditor.buttonManager.deSelectAll();
    }

    @Test
    public void mergingClearsTheSelection() {
        boolean wasStale = MapPanel.stale;
        // no editor window: an already changed config keeps setStale() from retitling it
        MapPanel.stale = true;
        AutoDriveEditor.AutoDriveEditor.changeManager.clear();
        MultiSelectManager.selectOnly(Arrays.asList(a, b));
        button().doClick();
        MapPanel.stale = wasStale;
        assertEquals(Collections.singletonList(a), RoadMap.networkNodesList);
        assertTrue(MultiSelectManager.multiSelectList.isEmpty());
    }

    @Test
    public void theTooltipNamesTheShortcut() {
        String tip = button().getToolTipText();
        assertTrue(tip, tip.contains("Shift") && tip.contains(">M<"));
    }
}
