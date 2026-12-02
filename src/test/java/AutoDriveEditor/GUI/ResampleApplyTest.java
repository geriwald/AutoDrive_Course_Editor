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
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SmartTools;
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
 * Resample in the Select tool, applied at once (spec 2026-12-01-resample-path, revised 2026-12-02):
 * one undo step, Undo is the cancel, the outcome in the text panel, no preview and no Apply or Cancel.
 */
public class ResampleApplyTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap;
    private double savedSpacing;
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

    private static List<AbstractButton> buttons(Container c) {
        List<AbstractButton> into = new ArrayList<>();
        for (Component ch : c.getComponents()) {
            if (ch instanceof AbstractButton) into.add((AbstractButton) ch);
            if (ch instanceof Container) into.addAll(buttons((Container) ch));
        }
        return into;
    }

    @Test
    public void theCardAppliesAtOnceAsOneUndoStepThatUndoRestoresExactly() {
        JComponent page = SharedToolbar.byId("MultiSelectButton").createToolOptions();
        AbstractButton resample = (AbstractButton) page.getClientProperty("resampleButton");
        Runnable refresh = (Runnable) page.getClientProperty("refresh");
        selectPath();
        refresh.run();
        List<Object> before = state();
        resample.doClick();
        assertNotEquals("applied at the click, no preview first", before, state());
        for (int i = 1; i < 8; i++) assertFalse(RoadMap.networkNodesList.contains(n[i]));
        assertTrue("no selection kept after the action", MultiSelectManager.multiSelectList.isEmpty());
        assertTrue(AutoDriveEditor.changeManager.canUndo());
        AutoDriveEditor.changeManager.undo();
        assertEquals(before, state());
        assertFalse("one undo step", AutoDriveEditor.changeManager.canUndo());
        assertEquals("undo selects the old nodes", new HashSet<>(Arrays.asList(n)), new HashSet<>(MultiSelectManager.multiSelectList));
    }

    @Test
    public void theOutcomeIsSaidOnceInTheTextPanel() {
        selectPath();
        SmartTools.resample();
        String text = TextPanel.getMessage();
        assertTrue(text, text.startsWith("Resampled 1 path: 7 → "));
        assertTrue(text, text.contains(" nodes"));
        assertFalse("one line", text.contains("\n"));
    }

    @Test
    public void thePageShowsNoApplyNorCancel() {
        JComponent page = SharedToolbar.byId("MultiSelectButton").createToolOptions();
        Runnable refresh = (Runnable) page.getClientProperty("refresh");
        selectPath();
        refresh.run();
        ((AbstractButton) page.getClientProperty("resampleButton")).doClick();
        assertNull(page.getClientProperty("applyButton"));
        assertNull(page.getClientProperty("cancelButton"));
        assertNull(page.getClientProperty("resampleSummary"));
        String apply = LocaleManager.getLocaleString("toolpanel_pending_apply"), cancel = LocaleManager.getLocaleString("toolpanel_pending_cancel");
        for (AbstractButton b : buttons(page)) {
            assertNotEquals(apply, b.getText());
            assertNotEquals(cancel, b.getText());
        }
    }

    @Test
    public void escAndEnterHaveNothingLeftToDoAfterTheResample() {
        selectPath();
        SmartTools.resample();
        List<Object> after = state();
        NodeDragMover.escape();
        assertEquals("Esc cancels nothing: Undo is the cancel", after, state());
        assertTrue(AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void theResampleKeyAppliesToTheSelection() {
        selectPath();
        use("LinkButton");
        MultiSelectButton.selectPath(n[4], false);
        EditorKeyActions.resample();
        assertTrue(AutoDriveEditor.buttonManager.getCurrentButton() instanceof MultiSelectButton);
        assertFalse(RoadMap.networkNodesList.contains(n[4]));
        assertTrue(AutoDriveEditor.changeManager.canUndo());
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
        assertEquals("the count in the tooltip", SmartTools.buttonText(1), resample.getClientProperty(ToolToolTip.NAME));
        resample.doClick();
        assertFalse("an action, not a choice: it never stays selected", resample.isSelected());
    }

    @Test
    public void theAvailableCommandsHaveNoEnterNorEscForResample() {
        selectPath();
        SmartTools.resample();
        List<String> meanings = new ArrayList<>();
        for (GestureRow r : SharedToolbar.byId("MultiSelectButton").controls().rows()) meanings.add(r.meaningKey);
        assertFalse(meanings.contains("controls_resample_enter"));
        assertFalse(meanings.contains("controls_resample_esc"));
    }
}
