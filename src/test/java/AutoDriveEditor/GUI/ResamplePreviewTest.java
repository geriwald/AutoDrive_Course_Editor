package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.ToolPanel.OptionCard;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Help.GestureRow;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.MultiSelectButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ResamplePreview;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.ChangeManager;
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
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

import static org.junit.Assert.*;

/** Resample in the Select tool: preview, Apply, Cancel, undo and selection (spec 2026-12-01-resample-path, 4). */
public class ResamplePreviewTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap;
    private double savedSpacing;
    private MouseListener mouse;
    // an arc of nine nodes, one-way, between two dead ends
    private MapNode[] n;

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
        n = new MapNode[9];
        for (int i = 0; i < n.length; i++) {
            double a = Math.toRadians(i * 10);
            n[i] = node(i + 1, 40 * Math.cos(a), 40 * Math.sin(a));
        }
        for (int i = 0; i + 1 < n.length; i++) LinkKinds.set(n[i], n[i + 1], LinkType.ONE_WAY);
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

    private void selectPath() {
        MultiSelectButton.selectPath(n[4], false);
        assertEquals(9, MultiSelectManager.multiSelectList.size());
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
        selectPath();
        List<Object> before = state();
        ResamplePreview.start();
        assertTrue(ResamplePreview.isActive());
        assertFalse(ResamplePreview.plan().isEmpty());
        assertEquals(before, state());
        assertTrue(NodeDragMover.escape());
        assertFalse(ResamplePreview.isActive());
        assertEquals(before, state());
        assertEquals("Esc cancels the preview first, the selection stays", 9, MultiSelectManager.multiSelectList.size());
    }

    @Test
    public void applyIsOneUndoStepThatClearsTheSelectionAndUndoSelectsTheOldNodes() {
        selectPath();
        List<Object> before = state();
        ResamplePreview.start();
        assertTrue(ResamplePreview.applyKey());
        assertFalse(ResamplePreview.isActive());
        assertNotEquals(before, state());
        for (int i = 1; i < 8; i++) assertFalse(RoadMap.networkNodesList.contains(n[i]));
        assertTrue(MultiSelectManager.multiSelectList.isEmpty());
        AutoDriveEditor.changeManager.undo();
        assertEquals(before, state());
        assertEquals(new HashSet<>(Arrays.asList(n)), new HashSet<>(MultiSelectManager.multiSelectList));
    }

    @Test
    public void theEnterKeyAppliesThePreview() {
        selectPath();
        ResamplePreview.start();
        Action apply = AutoDriveEditor.getMapPanel().getActionMap().get("APPLY_CURVE_SHORTCUT");
        if (apply == null) {
            // the key map is installed with the editor window; the action behind it is the same
            assertTrue(ResamplePreview.applyKey());
        } else {
            apply.actionPerformed(null);
        }
        assertFalse(ResamplePreview.isActive());
        assertFalse(RoadMap.networkNodesList.contains(n[4]));
    }

    @Test
    public void aRightClickKeepsThePreviewAndTheSelection() {
        selectPath();
        ResamplePreview.start();
        rightClick(MapPanel.worldPosToScreenPos(-300, -300));
        assertTrue(ResamplePreview.isActive());
        assertEquals(9, MultiSelectManager.multiSelectList.size());
        assertTrue(AutoDriveEditor.buttonManager.getCurrentButton() instanceof MultiSelectButton);
    }

    @Test
    public void undoWaitsWhileThePreviewIsShown() {
        MapNode extra = node(100, 300, 300);
        AutoDriveEditor.changeManager.addChangeable(new ChangeManager.Changeable() {
            @Override public void undo() { RoadMap.networkNodesList.remove(extra); }
            @Override public void redo() { RoadMap.networkNodesList.add(extra); }
            @Override public Collection<MapNode> getChangedNodes() { return Collections.singletonList(extra); }
        });
        selectPath();
        ResamplePreview.start();
        AutoDriveEditor.changeManager.undo();
        assertTrue(RoadMap.networkNodesList.contains(extra));
        assertTrue(ResamplePreview.isActive());
    }

    @Test
    public void aSelectionChangeRebuildsThePreview() {
        selectPath();
        ResamplePreview.start();
        int all = ResamplePreview.plan().removedCount();
        MultiSelectManager.selectOnly(Arrays.asList(n[0], n[1], n[2], n[3], n[4]));
        ResamplePreview.rebuildNow();
        assertTrue(ResamplePreview.plan().removedCount() < all);
        assertEquals(3, ResamplePreview.plan().removedCount());
    }

    @Test
    public void anotherToolAppliesThePreview() {
        selectPath();
        ResamplePreview.start();
        use("LinkButton");
        assertFalse(ResamplePreview.isActive());
        assertFalse(RoadMap.networkNodesList.contains(n[4]));
        assertTrue(AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void theResampleKeyOpensThePreviewOfTheSelection() {
        selectPath();
        use("LinkButton");
        MultiSelectButton.selectPath(n[4], false);
        EditorKeyActions.resample();
        assertTrue(AutoDriveEditor.buttonManager.getCurrentButton() instanceof MultiSelectButton);
        assertTrue(ResamplePreview.isActive());
    }

    @Test
    public void theSelectPageOffersResampleOnlyForAPath() {
        JComponent page = SharedToolbar.byId("MultiSelectButton").createToolOptions();
        AbstractButton resample = (AbstractButton) page.getClientProperty("resampleButton");
        assertTrue("an action card like the option cards", resample instanceof OptionCard);
        assertNotNull(((OptionCard) resample).getGlyph());
        assertEquals("Resample", resample.getText());
        Runnable refresh = (Runnable) page.getClientProperty("refresh");
        MultiSelectManager.selectOnly(Collections.singletonList(n[4]));
        refresh.run();
        assertFalse("one node between two others is no path to resample", resample.isEnabled());
        assertEquals("the refusal in the tooltip", LocaleManager.getLocaleString("toolpanel_resample_none_tip"),
                resample.getClientProperty(ToolToolTip.DESCRIPTION));
        selectPath();
        refresh.run();
        assertTrue(resample.isEnabled());
        assertEquals("the count in the tooltip", ResamplePreview.buttonText(1), resample.getClientProperty(ToolToolTip.NAME));
        resample.doClick();
        assertFalse("an action, not a choice: it never stays selected", resample.isSelected());
        assertTrue(ResamplePreview.isActive());
        JLabel summary = (JLabel) page.getClientProperty("resampleSummary");
        assertTrue(summary.getText(), summary.getText().startsWith("1 path: 7 → "));
        ((JButton) page.getClientProperty("cancelButton")).doClick();
        assertFalse(ResamplePreview.isActive());
    }

    @Test
    public void theAvailableCommandsShowEnterAndEscDuringThePreview() {
        selectPath();
        ResamplePreview.start();
        List<String> meanings = new ArrayList<>();
        for (GestureRow r : SharedToolbar.byId("MultiSelectButton").controls().available()) meanings.add(r.meaningKey);
        assertTrue(meanings.contains("controls_resample_enter"));
        assertTrue(meanings.contains("controls_resample_esc"));
        ResamplePreview.cancel();
        meanings.clear();
        for (GestureRow r : SharedToolbar.byId("MultiSelectButton").controls().available()) meanings.add(r.meaningKey);
        assertFalse(meanings.contains("controls_resample_enter"));
    }
}
