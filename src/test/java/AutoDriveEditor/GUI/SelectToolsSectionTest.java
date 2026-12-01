package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.ToolToolTip;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.SelectionTools;
import AutoDriveEditor.GUI.ToolPanel.ActionCard;
import AutoDriveEditor.GUI.ToolPanel.OptionCard;
import AutoDriveEditor.GUI.ToolPanel.OptionRow;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.GUI.View.DockablePanel;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Locale.LocaleManager;
import AutoDriveEditor.Managers.EditorKeyActions;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static org.junit.Assert.*;

/**
 * Align, Spread and Fix height left the toolbar for a Tools section of the Select tool's page,
 * before Smart tools; Edit position moved to the Nodes group as Edit (request of 2026-12-02).
 */
public class SelectToolsSectionTest {

    private RoadMap savedMap;
    private boolean savedLegacy, savedGrid, savedNodeSnap;
    private MouseListener mouse;
    private MapNode a, b, c, d;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedLegacy = EditorXML.bLegacyAlignmentTools;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bNodeSnapEnabled = false;
        SelectionTools.setLegacyShown(false);
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapImage.heightMapImage = null;
        MapPanel.roadMap = new RoadMap();
        MapPanel.zoomLevel = 2;
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        mouse = new MouseListener();
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        a = node(1, 0, 0);
        b = node(2, 10, 4);
        c = node(3, 30, -3);
        d = node(4, 40, 0);
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("MultiSelectButton").buttonNode);
    }

    @After
    public void tearDown() {
        SelectionTools.cancelReference();
        MultiSelectManager.clearMultiSelection();
        AutoDriveEditor.buttonManager.deSelectAll();
        SelectionTools.setLegacyShown(savedLegacy);
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        MapImage.heightMapImage = null;
        EditorXML.bGridSnapEnabled = savedGrid;
        EditorXML.bNodeSnapEnabled = savedNodeSnap;
    }

    private static MapNode node(int id, double x, double z) {
        MapNode n = new MapNode(id, x, 50, z, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    private static <T> List<T> all(Container c, Class<T> type) {
        List<T> into = new ArrayList<>();
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) into.addAll(all((Container) ch, type));
        }
        return into;
    }

    private static boolean shown(Component c, Container root) {
        for (Component p = c; p != null && p != root; p = p.getParent()) if (!p.isVisible()) return false;
        return true;
    }

    private JComponent page;

    private JComponent selectPage() {
        if (page == null) page = SharedToolbar.byId("MultiSelectButton").createToolOptions();
        ((Runnable) page.getClientProperty("refresh")).run();
        return page;
    }

    private OptionRow toolsRow() {
        for (OptionRow r : all(selectPage(), OptionRow.class)) if (r.getLabelKey().equals("toolpanel_tools_label")) return r;
        throw new AssertionError("no Tools row");
    }

    private List<String> visibleCardLabels() {
        OptionRow row = toolsRow();
        List<String> labels = new ArrayList<>();
        for (ActionCard card : all(row, ActionCard.class)) if (shown(card, row)) labels.add(card.getText());
        return labels;
    }

    private ActionCard card(String label) {
        OptionRow row = toolsRow();
        for (ActionCard card : all(row, ActionCard.class)) if (card.getText().equals(label) && shown(card, row)) return card;
        throw new AssertionError("no card " + label + " in " + visibleCardLabels());
    }

    private static void select(MapNode... nodes) {
        MultiSelectManager.selectOnly(new ArrayList<>(Arrays.asList(nodes)));
    }

    // --- the toolbar ---

    @Test
    public void theToolbarNoLongerHasAlignSpreadOrFixHeight() {
        Set<String> ids = new HashSet<>();
        for (BaseButton button : SharedToolbar.get().getToolbarButtons()) ids.add(button.getButtonID());
        for (String gone : new String[]{"HorizontalAlignButton", "VerticalAlignButton", "DepthAlignButton",
                "LineAlignButton", "DistributeEvenlyButton", "FixHeightButton"}) {
            assertFalse(gone, ids.contains(gone));
        }
        for (BaseButton button : SharedToolbar.get().getToolbarButtons()) {
            assertNotEquals(button.getButtonID(), "Alignment", button.getButtonPanel());
        }
    }

    @Test
    public void theAlignmentGroupIsGone() {
        for (JLabel label : all(SharedToolbar.get(), JLabel.class)) assertNotEquals("no Alignment header", "Alignment", label.getText());
        assertNull("its title is gone", LocaleManager.getLocaleStringOrEnglish("toolbar_align"));
    }

    @Test
    public void editSitsInTheNodesGroupAndIsCalledEdit() {
        BaseButton edit = SharedToolbar.byId("EditLocationButton");
        assertEquals("Nodes", edit.getButtonPanel());
        assertEquals("Edit", edit.getToolbarLabel());
        assertEquals("Edit", ToolPanel.toolName(edit));
        List<BaseButton> buttons = SharedToolbar.get().getToolbarButtons();
        int rotate = buttons.indexOf(SharedToolbar.byId("RotateButton"));
        assertSame("after Rotate, before Merge", edit, buttons.get(rotate + 1));
        assertTrue(edit.getToolTip(), edit.getToolTip().contains("Edit"));
        assertFalse(edit.getToolTip(), edit.getToolTip().contains("Edit location"));
    }

    // --- the Select page ---

    @Test
    public void theSelectPageHasAToolsSectionJustBeforeSmartTools() {
        select(a, b, c);
        List<String> keys = new ArrayList<>();
        for (OptionRow r : all(selectPage(), OptionRow.class)) keys.add(r.getLabelKey());
        int tools = keys.indexOf("toolpanel_tools_label"), smart = keys.indexOf("toolpanel_smart_tools_label");
        assertTrue(keys.toString(), tools >= 0);
        assertEquals(keys.toString(), smart - 1, tools);
        assertEquals("Tools", toolsRow().getLabel().getText());
        assertTrue(shown(toolsRow(), page));
    }

    @Test
    public void theToolsSectionHasOneCardPerToolWithTheToolbarIconAndLabel() {
        select(a, b, c);
        assertEquals(Arrays.asList("Align", "Spread", "Fix height"), visibleCardLabels());
        for (ActionCard card : all(toolsRow(), ActionCard.class)) assertNotNull(card.getText(), card.getGlyph());
        SelectionTools.setLegacyShown(true);
        assertEquals(Arrays.asList("Align line", "Spread", "Fix height", "Align H", "Align V", "Align Z"), visibleCardLabels());
    }

    @Test
    public void theCardsFitTheDockedPanel() {
        SelectionTools.setLegacyShown(true);
        select(a, b, c);
        ToolPanel p = new ToolPanel();
        p.refresh(true);
        ((Runnable) p.getOptionsPage().getClientProperty("refresh")).run();
        p.setSize(DockablePanel.DOCK_WIDTH, 2000);
        layoutAll(p);
        for (ActionCard card : all(p.getOptionsPage(), ActionCard.class)) {
            FontMetrics fm = card.getFontMetrics(card.labelFont());
            for (String line : card.getText().split("\n"))
                assertTrue("\"" + line + "\" fits in " + card.getWidth(), fm.stringWidth(line) <= card.getWidth() - 6);
        }
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component ch : c.getComponents()) if (ch instanceof Container) layoutAll((Container) ch);
    }

    @Test
    public void alignLinesTheSelectionUpAndUndoesInOneStep() {
        select(a, b, c, d);
        card("Align").doClick();
        assertEquals("on the line between the ends", 0, b.z, 1e-9);
        assertEquals(0, c.z, 1e-9);
        assertEquals("the selection stays", 4, MultiSelectManager.multiSelectList.size());
        assertFalse("an action, never selected", card("Align").isSelected());
        AutoDriveEditor.changeManager.undo();
        assertEquals(4, b.z, 1e-9);
        assertEquals(-3, c.z, 1e-9);
    }

    @Test
    public void spreadSpacesTheSelectionEvenlyAndUndoesInOneStep() {
        select(a, b, c, d);
        card("Spread").doClick();
        double gap1 = Math.hypot(b.x - a.x, b.z - a.z), gap2 = Math.hypot(c.x - b.x, c.z - b.z), gap3 = Math.hypot(d.x - c.x, d.z - c.z);
        // positions are rounded to the millimetre
        assertEquals(gap1, gap2, 2e-3);
        assertEquals(gap2, gap3, 2e-3);
        AutoDriveEditor.changeManager.undo();
        assertEquals(10, b.x, 1e-9);
        assertEquals(30, c.x, 1e-9);
    }

    @Test
    public void fixHeightPutsTheSelectionOnTheTerrainAndUndoesInOneStep() {
        BufferedImage heightmap = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = heightmap.createGraphics();
        g.setColor(new Color(10, 0, 0));
        g.fillRect(0, 0, 4, 4);
        g.dispose();
        MapImage.heightMapImage = heightmap;
        select(a, b);
        assertTrue(card("Fix height").isEnabled());
        card("Fix height").doClick();
        assertNotEquals(50, a.y, 1e-9);
        assertEquals(a.y, b.y, 1e-9);
        AutoDriveEditor.changeManager.undo();
        assertEquals(50, a.y, 1e-9);
        assertEquals(50, b.y, 1e-9);
    }

    @Test
    public void aCardIsGreyedWithItsReasonWhenTheSelectionDoesNotSuitIt() {
        select(a, b);
        assertFalse("align needs three nodes", card("Align").isEnabled());
        assertFalse(card("Spread").isEnabled());
        String why = String.valueOf(card("Align").getClientProperty(ToolToolTip.DESCRIPTION));
        assertTrue(why, why.contains("3"));
        assertFalse("no heightmap", card("Fix height").isEnabled());
        why = String.valueOf(card("Fix height").getClientProperty(ToolToolTip.DESCRIPTION));
        assertTrue(why, why.toLowerCase().contains("heightmap"));
        select(a, b, c);
        assertTrue(card("Align").isEnabled());
        assertTrue(card("Spread").isEnabled());
        assertEquals(getLocaleString("toolpanel_name_AlignLine"), card("Align").getClientProperty(ToolToolTip.NAME));
    }

    @Test
    public void theShortcutsActOnTheSelection() {
        select(a, b, c, d);
        EditorKeyActions.alignOnLine();
        assertEquals(0, b.z, 1e-9);
        AutoDriveEditor.changeManager.undo();
        assertEquals(4, b.z, 1e-9);
    }

    // --- the legacy axis tools: the card asks for the reference node, as the toolbar tool did ---

    private void clickOnMap(MapNode n) {
        Point p = MapPanel.worldPosToScreenPos(n.x, n.z);
        Component comp = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(comp, MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(comp, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseReleased(new MouseEvent(comp, MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(comp, MouseEvent.MOUSE_CLICKED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    @Test
    public void alignHWaitsForTheReferenceNodeThenAlignsOnItsZ() {
        SelectionTools.setLegacyShown(true);
        select(a, b, c);
        card("Align H").doClick();
        assertTrue("the card shows it waits for the reference", card("Align H").isSelected());
        assertEquals(4, b.z, 1e-9);
        clickOnMap(d);
        assertEquals(0, a.z, 1e-9);
        assertEquals(0, b.z, 1e-9);
        assertEquals(0, c.z, 1e-9);
        assertEquals("the reference click leaves the selection as it was", 3, MultiSelectManager.multiSelectList.size());
        assertFalse(d.isSelected());
        assertFalse("one shot", card("Align H").isSelected());
        AutoDriveEditor.changeManager.undo();
        assertEquals(4, b.z, 1e-9);
        assertEquals(-3, c.z, 1e-9);
    }

    @Test
    public void alignZGivesTheReferenceHeight() {
        SelectionTools.setLegacyShown(true);
        d.y = 12;
        select(a, b);
        card("Align Z").doClick();
        clickOnMap(d);
        assertEquals(12, a.y, 1e-9);
        assertEquals(12, b.y, 1e-9);
    }

    @Test
    public void escStopsWaitingForTheReference() {
        SelectionTools.setLegacyShown(true);
        select(a, b);
        card("Align V").doClick();
        assertNotNull(SelectionTools.armed());
        assertTrue(NodeDragMover.escape());
        assertNull(SelectionTools.armed());
        assertEquals("Esc first stops the pick, the selection stays", 2, MultiSelectManager.multiSelectList.size());
    }

    @Test
    public void theAxisCardsHideWithTheLegacySetting() {
        select(a, b);
        assertFalse(visibleCardLabels().contains("Align H"));
        SelectionTools.setLegacyShown(true);
        assertTrue(EditorXML.bLegacyAlignmentTools);
        assertTrue(visibleCardLabels().contains("Align H"));
        assertTrue("one node is enough for an axis tool", card("Align H").isEnabled());
    }
}
