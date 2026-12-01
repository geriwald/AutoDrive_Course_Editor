package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Checks.ChecksPanel;
import AutoDriveEditor.GUI.Checks.NodeSpeed;
import AutoDriveEditor.GUI.Help.GestureGlyph;
import AutoDriveEditor.GUI.Help.GuidePanel;
import AutoDriveEditor.GUI.Help.KeyIcon;
import AutoDriveEditor.GUI.Help.LegendSymbols;
import AutoDriveEditor.GUI.Help.LegendPanel;
import AutoDriveEditor.GUI.ToolPanel.OptionCard;
import AutoDriveEditor.GUI.ToolPanel.OptionRow;
import AutoDriveEditor.GUI.ToolPanel.SpeedRow;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.GUI.View.DockablePanel;
import AutoDriveEditor.GUI.View.ViewItem;
import AutoDriveEditor.GUI.View.ViewState;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import net.miginfocom.swing.MigLayout;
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

import static org.junit.Assert.*;

/** Tool panel, third pass (Géraud, 2026-12-01): order, plain pending line, Actions and Speed rows, key caps, margins. */
public class ToolPanelV3Test {

    private static final double SCALE = 0.2;
    private RoadMap savedMap;
    private ToolSettings.Shape savedShape;
    private boolean savedSpeedView, savedGrid, savedNodeSnap;
    private MouseListener mouse;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedShape = ToolSettings.getShape();
        savedSpeedView = EditorXML.bSpeedView;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bNodeSnapEnabled = false;
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.zoomLevel = 4 / SCALE;
        MapPanel.nodeSizeScaledHalf = 4;
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        mouse = new MouseListener();
        AutoDriveEditor.changeManager.clear();
    }

    @After
    public void tearDown() {
        LinkButton.cancelPending();
        MultiSelectManager.clearMultiSelection();
        AutoDriveEditor.buttonManager.deSelectAll();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        MapPanel.zoomLevel = 1;
        ToolSettings.setShape(savedShape);
        ViewState.setShown(ViewItem.SPEED_VIEW, savedSpeedView);
        // the shared toolbar's button may have lost its View listener to another test
        SharedToolbar.byId("SpeedViewButton").getButton().setSelected(savedSpeedView);
        EditorXML.bGridSnapEnabled = savedGrid;
        EditorXML.bNodeSnapEnabled = savedNodeSnap;
    }

    private static MapNode node(int id, double x, double z) {
        MapNode n = new MapNode(id, x * SCALE, 0, z * SCALE, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    private void click(MapNode n) {
        Point p = MapPanel.worldPosToScreenPos(n.x, n.z);
        Component c = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    private ToolPanel linkPanelWithTwoPendingPaths() {
        ToolSettings.setShape(ToolSettings.Shape.CURVE);
        BaseButton tool = SharedToolbar.byId("LinkButton");
        tool.getButton().setEnabled(true);
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
        MapNode a = node(1, -20, 0), b = node(2, 20, 0), c = node(3, 40, 30);
        click(a);
        click(b);
        click(c);
        LinkButton.escape();
        assertEquals(2, LinkButton.pendingCount());
        ToolPanel p = new ToolPanel();
        p.refresh(true);
        return p;
    }

    private static ToolPanel panelFor(String id) {
        ToolPanel p = new ToolPanel();
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId(id).buttonNode);
        p.refresh(true);
        return p;
    }

    private static <T> List<T> all(Container c, Class<T> type) {
        List<T> into = new ArrayList<>();
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) into.addAll(all((Container) ch, type));
        }
        return into;
    }

    private static List<String> visibleRowKeys(Container c) {
        List<String> keys = new ArrayList<>();
        for (OptionRow r : all(c, OptionRow.class)) if (shown(r, c)) keys.add(r.getLabelKey());
        return keys;
    }

    // visible, and every parent up to the panel too
    private static boolean shown(Component c, Container root) {
        for (Component p = c; p != null && p != root; p = p.getParent()) if (!p.isVisible()) return false;
        return true;
    }

    private static OptionRow row(Container c, String key) {
        for (OptionRow r : all(c, OptionRow.class)) if (r.getLabelKey().equals(key)) return r;
        return null;
    }

    // --- 1. order, no separator ---

    @Test
    public void theLinkPageStartsWithShapeAndItsControlPointsThenTheTypesWithoutARule() {
        ToolPanel p = linkPanelWithTwoPendingPaths();
        assertEquals("Shape, its control points, then the types", Arrays.asList("toolpanel_shape_label", "panel_curve_label_control_points",
                "toolpanel_node_type_label", "toolpanel_link_type_label", "toolpanel_actions_label", "toolpanel_speed_label"), visibleRowKeys(p));
        for (Component ch : p.getComponents()) assertFalse("no rule between the rows", ch instanceof JSeparator);
        assertTrue(all(p.getOptionsPage(), JSeparator.class).isEmpty());
        assertEquals(Collections.singletonList("toolpanel_node_type_label"), visibleRowKeys(panelFor("NodeButton")));
    }

    // --- 2. a plain pending line ---

    @Test
    public void thePendingCountIsAPlainLineNotAHeading() {
        ToolPanel p = linkPanelWithTwoPendingPaths();
        JLabel pending = (JLabel) p.getOptionsPage().getClientProperty("pendingLabel");
        assertEquals("2 pending paths", pending.getText());
        assertEquals("the page's plain text, not a heading", ToolPanel.textFont(), pending.getFont());
    }

    @Test
    public void thePendingCountSitsOnTheRowOfCancelAndApplyCentredOnThem() {
        ToolPanel p = linkPanelWithTwoPendingPaths();
        JComponent page = p.getOptionsPage();
        JLabel pending = (JLabel) page.getClientProperty("pendingLabel");
        JButton cancel = (JButton) page.getClientProperty("cancelButton");
        assertSame("same row as the buttons", cancel.getParent(), pending.getParent());
        p.setSize(DockablePanel.DOCK_WIDTH, 2000);
        layoutAll(p);
        Rectangle lr = SwingUtilities.convertRectangle(pending.getParent(), pending.getBounds(), p);
        Rectangle br = SwingUtilities.convertRectangle(cancel.getParent(), cancel.getBounds(), p);
        assertEquals("vertically centred on the buttons", br.getCenterY(), lr.getCenterY(), 1.5);
        assertTrue("left of the buttons", lr.x + lr.width <= br.x);
    }

    // --- 3. Actions row ---

    @Test
    public void flipAndResetSitOnAnActionsRowInTheCardsColumn() {
        ToolPanel p = linkPanelWithTwoPendingPaths();
        JComponent page = p.getOptionsPage();
        OptionRow actions = row(p, "toolpanel_actions_label");
        assertNotNull(actions);
        assertEquals("Actions", actions.getLabel().getText());
        List<JButton> buttons = all(actions, JButton.class);
        assertTrue(buttons.contains((JButton) page.getClientProperty("reverseButton")));
        assertTrue(buttons.contains((JButton) page.getClientProperty("resetButton")));
        LinkButton.cancelPending();
        assertFalse("only with paths pending", shown(actions, p));
    }

    // --- 4. Speed row ---

    @Test
    public void theSpeedRowShowsTheSlowestTurnAndSwitchesTheSpeedView() {
        ToolPanel p = linkPanelWithTwoPendingPaths();
        SpeedRow speed = all(p, SpeedRow.class).get(0);
        assertEquals("Speed", speed.getLabel().getText());
        assertTrue(speed.getValueText(), speed.getValueText().endsWith("°") || speed.getValueText().equals("No slow-down"));
        OptionCard toggle = speed.getCards().get(0);
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        toggle.doClick();
        assertTrue("the same switch as View › Speed View", EditorXML.bSpeedView);
        ViewState.setShown(ViewItem.SPEED_VIEW, false);
        p.refresh(false);
        assertFalse("follows the menu and the toolbar", toggle.isSelected());
    }

    @Test
    public void theSlowestValueReadsAsGeraudAskedAndPicksTheSlowestKnownNode() {
        assertEquals("Slowest 3 km/h (turn 58°)", SpeedRow.slowestText(new NodeSpeed(58)));
        assertEquals("No slow-down", SpeedRow.slowestText(null));
        assertEquals("short, so it never truncates", "3 km/h · 58°", SpeedRow.shortText(new NodeSpeed(58)));
        assertEquals("No slow-down", SpeedRow.shortText(null));
        SpeedRow row = new SpeedRow();
        row.setSpeed(new NodeSpeed(58));
        assertEquals("3 km/h · 58°", row.getValueText());
        assertEquals("the full text in the tooltip", "Slowest 3 km/h (turn 58°)", row.getValueToolTip());
        assertEquals("No slow-down", SpeedRow.slowestText(new NodeSpeed(2)));
        MapNode a = new MapNode(1, 0, 0, 0, 0, false), b = new MapNode(2, 0, 0, 0, 0, false), c = new MapNode(3, 0, 0, 0, 0, false);
        Map<MapNode, NodeSpeed> speeds = new HashMap<>();
        speeds.put(a, new NodeSpeed(10));
        speeds.put(b, new NodeSpeed(40));
        NodeSpeed slowest = SpeedRow.slowestOf(Arrays.asList(a, b, c), speeds::get);
        assertEquals(40, slowest.turnDegrees, 1e-9);
    }

    @Test
    public void theSelectPageShowsTheSpeedRowFromTwoSelectedNodes() {
        ToolPanel p = panelFor("MultiSelectButton");
        Runnable refresh = (Runnable) p.getOptionsPage().getClientProperty("refresh");
        SpeedRow speed = all(p, SpeedRow.class).get(0);
        MultiSelectManager.addToMultiSelectList(node(11, 0, 0));
        refresh.run();
        assertFalse(shown(speed, p));
        MultiSelectManager.addToMultiSelectList(node(12, 5, 0));
        refresh.run();
        assertTrue(shown(speed, p));
    }

    @Test
    public void theSelectPageSmartToolsAreActionCardsThatFit() {
        ToolPanel p = panelFor("MultiSelectButton");
        Runnable refresh = (Runnable) p.getOptionsPage().getClientProperty("refresh");
        MultiSelectManager.addToMultiSelectList(node(31, 0, 0));
        refresh.run();
        OptionRow path = row(p, "toolpanel_smart_tools_label");
        assertNotNull(path);
        assertEquals("Smart tools", path.getLabel().getText());
        List<OptionCard> cards = all(path, OptionCard.class);
        assertTrue(cards.contains(p.getOptionsPage().getClientProperty("resampleButton")));
        assertTrue(cards.contains(p.getOptionsPage().getClientProperty("mergeButton")));
        p.setSize(DockablePanel.DOCK_WIDTH, 2000);
        layoutAll(p);
        for (OptionCard c : cards) {
            FontMetrics fm = c.getFontMetrics(c.labelFont());
            for (String line : c.getText().split("\n"))
                assertTrue("\"" + line + "\" fits: " + fm.stringWidth(line) + " in " + c.getWidth(), fm.stringWidth(line) <= c.getWidth() - 6);
        }
        assertTrue("no heading rule", all(p.getOptionsPage(), JSeparator.class).isEmpty());
        assertTrue(shown(path, p));
    }

    // --- 5. Cancel and Apply, without key caps ---

    @Test
    public void cancelAndApplyAreBiggerAndShowNoKeyCaps() {
        ToolPanel p = linkPanelWithTwoPendingPaths();
        JComponent page = p.getOptionsPage();
        JButton cancel = (JButton) page.getClientProperty("cancelButton"), apply = (JButton) page.getClientProperty("applyButton");
        JButton plain = new JButton("Cancel");
        plain.setFont(ToolPanel.textFont());
        for (JButton b : new JButton[]{cancel, apply}) {
            assertNull("no icon on the button", b.getIcon());
            assertTrue("bigger than a plain button", b.getPreferredSize().height > plain.getPreferredSize().height + 4);
        }
        assertSame(cancel.getParent(), apply.getParent());
        for (JLabel l : all(apply.getParent(), JLabel.class))
            assertFalse("no key cap in the row", l.getIcon() instanceof KeyIcon);
        assertTrue(all(apply.getParent(), LegendSymbols.KeyCaps.class).isEmpty());
        assertEquals("Cancel", cancel.getText());
        assertEquals("Apply", apply.getText());
        assertFalse("no hint line under the row: " + p.getStateText(), p.getStateLine().isVisible());
        for (GestureGlyph g : all(p.getGesturesBar(), GestureGlyph.class))
            assertFalse("no Enter or Esc in the commands strip: " + g.getRow(),
                    g.getRow().isKeysOnly() && (g.getRow().keys.contains("Enter") || g.getRow().keys.contains("Esc")));
    }

    private static void layoutAll(Container c) {
        c.doLayout();
        for (Component ch : c.getComponents()) if (ch instanceof Container) layoutAll((Container) ch);
    }

    // --- 6. right margin of the docked panels ---

    @Test
    public void everyDockedPanelKeepsAWiderRightMargin() {
        GuidePanel guide = new GuidePanel();
        for (JComponent c : new JComponent[]{new ToolPanel(), guide, new LegendPanel(), new ChecksPanel()}) {
            String insets = String.valueOf(((MigLayout) c.getLayout()).getLayoutConstraints());
            assertTrue(c.getClass().getSimpleName() + ": " + insets, insets.contains("insets " + DockablePanel.CONTENT_INSETS));
        }
        assertTrue(DockablePanel.CONTENT_INSETS.endsWith(" 14"));
        assertEquals("a wider dock column (Géraud, 2026-12-01)", 400, DockablePanel.DOCK_WIDTH);
    }

    // --- 7. toolbar group title ---

    @Test
    public void theToolbarGroupIsPathsAndTheToolIsPathInOneKey() {
        ResourceBundle en = ResourceBundle.getBundle("locale.AutoDriveEditor", new Locale("en", "US"));
        assertEquals("Paths", en.getString("toolbar_links"));
        assertEquals("the tool draws paths (Géraud, 2026-12-01)", "Path", en.getString("toolbar_label_LinkButton"));
        assertFalse(en.containsKey("toolpanel_name_LinkButton"));
        assertEquals(en.getString("toolbar_label_LinkButton"), ToolPanel.toolName(SharedToolbar.byId("LinkButton")));
    }
}
