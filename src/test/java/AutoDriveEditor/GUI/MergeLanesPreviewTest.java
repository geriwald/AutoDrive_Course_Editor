package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.Speed.SpeedView;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.RoadNetwork.LaneMergePlan;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ResamplePreview;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.Managers.EditorKeyActions;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.GUI.Help.KeyIcon;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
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
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

import static org.junit.Assert.*;

/** Merge into two-way in the Select tool: preview, Apply, Cancel, undo, selection, page (spec 2026-12-01-merge-parallel-one-ways, 4). */
public class MergeLanesPreviewTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap;
    private double savedSpacing;
    private MouseListener mouse;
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
        mouse = new MouseListener();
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
        ResamplePreview.cancel();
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

    private void rightClick(Point p) {
        Component comp = AutoDriveEditor.getMapPanel();
        mouse.mousePressed(new MouseEvent(comp, MouseEvent.MOUSE_PRESSED, 0, java.awt.event.InputEvent.BUTTON3_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON3));
        mouse.mouseReleased(new MouseEvent(comp, MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON3));
        mouse.mouseClicked(new MouseEvent(comp, MouseEvent.MOUSE_CLICKED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON3));
    }

    @Test
    public void thePreviewChangesNothingAndCancelLeavesTheNetworkAsItWas() {
        selectLanes();
        List<Object> before = state();
        ResamplePreview.startMerge();
        assertTrue(ResamplePreview.isMerging());
        assertNull(ResamplePreview.plan());
        assertFalse(ResamplePreview.mergePlan().isRefused());
        assertEquals(before, state());
        assertTrue(ResamplePreview.hidesNode(a[3]) && ResamplePreview.hidesLink(a[3], a[4]));
        assertTrue(NodeDragMover.escape());
        assertFalse(ResamplePreview.isActive());
        assertEquals(before, state());
        assertEquals(22, MultiSelectManager.multiSelectList.size());
        assertFalse(ResamplePreview.hidesNode(a[3]));
    }

    @Test
    public void applyIsOneUndoStepThatClearsTheSelectionAndUndoSelectsTheLanes() {
        selectLanes();
        List<Object> before = state();
        ResamplePreview.startMerge();
        assertTrue(ResamplePreview.applyKey());
        assertFalse(ResamplePreview.isActive());
        for (MapNode n : a) assertFalse(RoadMap.networkNodesList.contains(n));
        for (MapNode n : b) assertFalse(RoadMap.networkNodesList.contains(n));
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(j1, j1.outgoing.get(j1.outgoing.size() - 1)));
        assertTrue(MultiSelectManager.multiSelectList.isEmpty());
        AutoDriveEditor.changeManager.undo();
        assertEquals(before, state());
        assertTrue(MultiSelectManager.multiSelectList.containsAll(Arrays.asList(a)));
        assertTrue(MultiSelectManager.multiSelectList.containsAll(Arrays.asList(b)));
    }

    @Test
    public void aRefusedSelectionAppliesNothing() {
        MultiSelectButton.selectPath(a[4], false);
        List<Object> before = state();
        ResamplePreview.startMerge();
        assertTrue(ResamplePreview.mergePlan().isRefused());
        assertTrue(ResamplePreview.apply());
        assertEquals(before, state());
        assertFalse(AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void startingAResampleAppliesTheMergeFirst() {
        selectLanes();
        ResamplePreview.startMerge();
        ResamplePreview.start();
        assertFalse(ResamplePreview.isMerging());
        assertFalse(RoadMap.networkNodesList.contains(a[4]));
        assertTrue(AutoDriveEditor.changeManager.canUndo());
        ResamplePreview.cancel();
    }

    @Test
    public void anotherToolAppliesThePreview() {
        selectLanes();
        ResamplePreview.startMerge();
        use("LinkButton");
        assertFalse(ResamplePreview.isActive());
        assertFalse(RoadMap.networkNodesList.contains(a[4]));
    }

    @Test
    public void theMergeKeyOpensThePreviewOfTheSelection() {
        selectLanes();
        use("LinkButton");
        selectLanes();
        EditorKeyActions.mergeLanes();
        assertTrue(AutoDriveEditor.buttonManager.getCurrentButton() instanceof MultiSelectButton);
        assertTrue(ResamplePreview.isMerging());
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
        merge.doClick();
        assertTrue(ResamplePreview.isMerging());
        JLabel summary = (JLabel) page.getClientProperty("resampleSummary");
        assertTrue(summary.getText(), summary.getText().startsWith("2 lanes: 22 → "));
        ((JButton) page.getClientProperty("cancelButton")).doClick();
        assertFalse(ResamplePreview.isActive());
    }

    @Test
    public void neitherPreviewAddsAHintLineNorKeyCapsUnderApplyAndCancel() {
        ToolPanel panel = new ToolPanel();
        panel.refresh(true);
        selectLanes();
        for (Runnable start : new Runnable[]{ResamplePreview::startMerge, ResamplePreview::start}) {
            start.run();
            assertTrue(ResamplePreview.isActive());
            assertFalse("no hint line: " + panel.getStateText(), panel.getStateLine().isVisible());
            assertEquals("", panel.getStateText());
            JButton apply = (JButton) panel.getOptionsPage().getClientProperty("applyButton");
            for (JLabel l : labels(apply.getParent()))
                assertFalse("no key cap under the buttons", l.getIcon() instanceof KeyIcon);
            ResamplePreview.cancel();
        }
    }

    private static List<JLabel> labels(Container c) {
        List<JLabel> into = new ArrayList<>();
        for (Component ch : c.getComponents()) {
            if (ch instanceof JLabel) into.add((JLabel) ch);
            if (ch instanceof Container) into.addAll(labels((Container) ch));
        }
        return into;
    }

    @Test
    public void theLayoutDrawsTheLanesDimmedAndTheMergedPath() {
        selectLanes();
        ResamplePreview.startMerge();
        ResamplePreview.MergeLayout layout = ResamplePreview.mergeLayout(ResamplePreview.mergePlan());
        assertEquals(2, layout.oldPaths.size());
        assertEquals(22, layout.oldDots.size());
        assertEquals(1, layout.newPaths.size());
        assertEquals(ResamplePreview.mergePlan().createdCount(), layout.ticks.size());
        assertNotNull(layout.label);
        BufferedImage img = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        ResamplePreview.draw(g);
        g.dispose();
    }

    @Test
    public void theAvailableCommandsSayMergeDuringAMergePreview() {
        selectLanes();
        ResamplePreview.startMerge();
        List<String> meanings = new ArrayList<>();
        for (GestureRow r : SharedToolbar.byId("MultiSelectButton").controls().available()) meanings.add(r.meaningKey);
        assertTrue(meanings.contains("controls_merge_enter"));
        assertTrue(meanings.contains("controls_merge_esc"));
        assertFalse(meanings.contains("controls_resample_enter"));
        assertEquals("Apply the merge", LocaleManager.getLocaleString("controls_merge_enter"));
        assertEquals("Cancel the merge", LocaleManager.getLocaleString("controls_merge_esc"));
        ResamplePreview.cancel();
        ResamplePreview.start();
        meanings.clear();
        for (GestureRow r : SharedToolbar.byId("MultiSelectButton").controls().available()) meanings.add(r.meaningKey);
        assertTrue(meanings.contains("controls_resample_enter"));
        assertFalse(meanings.contains("controls_merge_enter"));
    }

    @Test
    public void inTheSpeedViewTheMergedNodesTakeTheirSpeedColour() {
        boolean saved = EditorXML.bSpeedView;
        EditorXML.bSpeedView = true;
        try {
            selectLanes();
            ResamplePreview.startMerge();
            LaneMergePlan plan = ResamplePreview.mergePlan();
            LaneMergePlan.Span s = plan.spans.get(0);
            double[] turns = ResamplePreview.speedTurns(plan, 0);
            assertEquals(s.created.size() + 2, turns.length);
            BufferedImage img = new BufferedImage(4000, 4000, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.translate(2000, 2000);
            ResamplePreview.draw(g);
            g.dispose();
            int checked = 0;
            for (int i = 0; i < s.created.size(); i++) {
                double[] q = s.created.get(i);
                Point at = MapPanel.worldPosToScreenPos(q[0], q[2]);
                int x = at.x + 2000, y = at.y + 2000;
                if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) continue;
                assertEquals("new node " + i, SpeedView.colourOf(new NodeSpeed(turns[i + 1])), new Color(img.getRGB(x, y)));
                checked++;
            }
            assertTrue(checked > 0);
        } finally {
            EditorXML.bSpeedView = saved;
        }
    }

    @Test
    public void theSpeedAtAnEndNodeCountsTheRoadsItKeeps() {
        // j1 joins a road west, straight on: the merged path arrives in line, no slow-down there
        selectLanes();
        ResamplePreview.startMerge();
        double[] turns = ResamplePreview.speedTurns(ResamplePreview.mergePlan(), 0);
        assertTrue("turn at j1 " + turns[0], turns[0] < 30);
    }
}
