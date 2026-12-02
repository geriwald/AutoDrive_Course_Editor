package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SmartTools;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.EditorKeyActions;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Merge into two-way in the Select tool, applied at once (spec 2026-12-01-merge-parallel-one-ways,
 * revised 2026-12-02): one undo step, Undo is the cancel, the outcome in the text panel, no preview.
 */
public class MergeLanesApplyTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap;
    private double savedSpacing;
    // two opposite one-way lanes 5 m apart between two junctions
    private MapNode[] a, b;
    private MapNode j1, j2;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedSpacing = ToolSettings.getSpacing();
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bNodeSnapEnabled = false;
        ToolSettings.setSpacing(NodeSpacing.MAX);
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.zoomLevel = 2;
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        j1 = node(100, -10, 0);
        j2 = node(101, 110, 0);
        MapNode w = node(102, -30, 0), e = node(103, 130, 0);
        LinkKinds.set(j1, w, LinkType.TWO_WAY);
        LinkKinds.set(j2, e, LinkType.TWO_WAY);
        a = new MapNode[11];
        b = new MapNode[11];
        for (int i = 0; i < 11; i++) {
            a[i] = node(i + 1, i * 10, 2.5);
            b[i] = node(i + 20, 100 - i * 10, -2.5);
        }
        LinkKinds.set(j1, a[0], LinkType.ONE_WAY);
        LinkKinds.set(a[10], j2, LinkType.ONE_WAY);
        LinkKinds.set(j2, b[0], LinkType.ONE_WAY);
        LinkKinds.set(b[10], j1, LinkType.ONE_WAY);
        for (int i = 0; i < 10; i++) {
            LinkKinds.set(a[i], a[i + 1], LinkType.ONE_WAY);
            LinkKinds.set(b[i], b[i + 1], LinkType.ONE_WAY);
        }
        use("MultiSelectButton");
    }

    @After
    public void tearDown() {
        LinkButton.cancelPending();
        MultiSelectManager.clearMultiSelection();
        AutoDriveEditor.buttonManager.deSelectAll();
        SharedToolbar.reset();
        AutoDriveEditor.changeManager.clear();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        MapPanel.zoomLevel = 1;
        EditorXML.bGridSnapEnabled = savedGrid;
        EditorXML.bNodeSnapEnabled = savedNodeSnap;
        ToolSettings.setSpacing(savedSpacing);
    }

    private static MapNode node(int id, double x, double z) {
        MapNode m = new MapNode(id, x, 0, z, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(m);
        return m;
    }

    private static void use(String id) {
        BaseButton tool = SharedToolbar.byId(id);
        tool.getButton().setEnabled(true);
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
    }

    private void selectLanes() {
        MultiSelectButton.selectPath(a[4], false);
        MultiSelectButton.selectPath(b[4], true);
        assertEquals(22, MultiSelectManager.multiSelectList.size());
    }

    // everything a save keeps, by node identity
    private static List<Object> state() {
        List<Object> s = new ArrayList<>();
        for (MapNode m : RoadMap.networkNodesList) {
            s.add(m);
            s.add(Arrays.asList(m.id, m.x, m.y, m.z, m.flag));
            s.add(new ArrayList<>(m.incoming));
            s.add(new ArrayList<>(m.outgoing));
        }
        return s;
    }

    @Test
    public void theCardAppliesAtOnceAsOneUndoStepThatUndoRestoresExactly() {
        JComponent page = SharedToolbar.byId("MultiSelectButton").createToolOptions();
        AbstractButton merge = (AbstractButton) page.getClientProperty("mergeButton");
        Runnable refresh = (Runnable) page.getClientProperty("refresh");
        selectLanes();
        refresh.run();
        List<Object> before = state();
        merge.doClick();
        for (MapNode n : a) assertFalse(RoadMap.networkNodesList.contains(n));
        for (MapNode n : b) assertFalse(RoadMap.networkNodesList.contains(n));
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(j1, j1.outgoing.get(j1.outgoing.size() - 1)));
        assertTrue("no selection kept after the action", MultiSelectManager.multiSelectList.isEmpty());
        AutoDriveEditor.changeManager.undo();
        assertEquals(before, state());
        assertFalse("one undo step", AutoDriveEditor.changeManager.canUndo());
        assertTrue("undo selects the lanes", MultiSelectManager.multiSelectList.containsAll(Arrays.asList(a)));
        assertTrue(MultiSelectManager.multiSelectList.containsAll(Arrays.asList(b)));
    }

    @Test
    public void theOutcomeWithTheSlowestCornerIsSaidOnceInTheTextPanel() {
        selectLanes();
        SmartTools.mergeLanes();
        String text = TextPanel.getMessage();
        assertTrue(text, text.startsWith("Merged 2 lanes: 22 → "));
        assertTrue(text, text.contains(" nodes"));
        assertTrue("the slowest corner, or none: " + text, text.contains(", slowest ") || text.contains(", no slow-down"));
        assertFalse("one line", text.contains("\n"));
    }

    @Test
    public void aRefusedSelectionAppliesNothingAndSaysWhy() {
        MultiSelectButton.selectPath(a[4], false);
        List<Object> before = state();
        SmartTools.mergeLanes();
        assertEquals(before, state());
        assertFalse(AutoDriveEditor.changeManager.canUndo());
        assertTrue(TextPanel.getMessage(), TextPanel.getMessage().startsWith("Select two one-way lanes"));
    }

    @Test
    public void escCancelsNothingAfterTheMerge() {
        selectLanes();
        SmartTools.mergeLanes();
        List<Object> after = state();
        NodeDragMover.escape();
        assertEquals(after, state());
        assertTrue(AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void theMergeKeyAppliesToTheSelection() {
        selectLanes();
        use("LinkButton");
        selectLanes();
        EditorKeyActions.mergeLanes();
        assertTrue(AutoDriveEditor.buttonManager.getCurrentButton() instanceof MultiSelectButton);
        assertFalse(RoadMap.networkNodesList.contains(a[4]));
        assertTrue(AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void theSelectPageOffersMergeOnlyForTwoLanesAndSaysWhyOtherwise() {
        JComponent page = SharedToolbar.byId("MultiSelectButton").createToolOptions();
        AbstractButton merge = (AbstractButton) page.getClientProperty("mergeButton");
        AbstractButton resample = (AbstractButton) page.getClientProperty("resampleButton");
        assertSame("Merge sits in the row of Resample", resample.getParent(), merge.getParent());
        assertEquals("Merge to\ntwo-way", merge.getText());
        Runnable refresh = (Runnable) page.getClientProperty("refresh");
        MultiSelectButton.selectPath(a[4], false);
        refresh.run();
        assertFalse(merge.isEnabled());
        String why = (String) merge.getClientProperty(ToolToolTip.DESCRIPTION);
        assertTrue(why, why.startsWith("Select two one-way lanes"));
        selectLanes();
        refresh.run();
        assertTrue(merge.isEnabled());
        assertEquals(LocaleManager.getLocaleString("help_action_MergeLanes_what"), merge.getClientProperty(ToolToolTip.DESCRIPTION));
    }

    @Test
    public void theAvailableCommandsHaveNoEnterNorEscForMerge() {
        selectLanes();
        SmartTools.mergeLanes();
        List<String> meanings = new ArrayList<>();
        for (GestureRow r : SharedToolbar.byId("MultiSelectButton").controls().rows()) meanings.add(r.meaningKey);
        assertFalse(meanings.contains("controls_merge_enter"));
        assertFalse(meanings.contains("controls_merge_esc"));
    }
}
