package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.ToolPanel.OptionCard;
import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.GUI.Buttons.ConnectionSelectBaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.IconManager;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.ShortcutManager.ShortcutID;
import AutoDriveEditor.RoadNetwork.Connection;
import AutoDriveEditor.RoadNetwork.LinkKinds;
import AutoDriveEditor.RoadNetwork.LinkType;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import AutoDriveEditor.GUI.Help.WrappedText;
import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;

import static org.junit.Assert.*;

/** The Link tool (spec 3.3, AC4, AC5): links are drawn as pending, written on Apply; idle clicks retype links. */
public class LinkToolTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap;
    private LinkType savedType;
    private double savedSpacing;
    private LinkButton tool;
    private MouseListener mouse;
    private MapNode a, b;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedType = ToolSettings.getLinkType();
        savedSpacing = ToolSettings.getSpacing();
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bNodeSnapEnabled = false;
        ToolSettings.setSpacing(NodeSpacing.MAX);
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        // node spacing is at most 12 m: the scene is drawn small (world = test units x SCALE) and seen
        // closer, so a link between two test nodes stays shorter than the spacing and the screen is as before
        MapPanel.zoomLevel = 4 / SCALE;
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        mouse = new MouseListener();
        a = node(1, -20, 0);
        b = node(2, 20, 0);
        tool = (LinkButton) SharedToolbar.byId("LinkButton");
        tool.getButton().setEnabled(true);
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
    }

    @After
    public void tearDown() {
        LinkButton.cancelPending();
        AutoDriveEditor.buttonManager.deSelectAll();
        SharedToolbar.reset();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        MapPanel.zoomLevel = 1;
        EditorXML.bGridSnapEnabled = savedGrid;
        EditorXML.bNodeSnapEnabled = savedNodeSnap;
        ToolSettings.setLinkType(savedType);
        ToolSettings.setSpacing(savedSpacing);
        ConnectionSelectBaseButton.connectionsList.clear();
    }

    static final double SCALE = 0.2;

    private static MapNode node(int id, double x, double z) {
        MapNode n = new MapNode(id, x * SCALE, 0, z * SCALE, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    private void click(Point p, int button, int mask) {
        Component c = AutoDriveEditor.getMapPanel();
        mouse.mouseMoved(new MouseEvent(c, MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, mask, p.x, p.y, 1, false, button));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, button));
        mouse.mouseClicked(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, p.x, p.y, 1, false, button));
    }

    private void leftClick(MapNode n) { leftClickAt(n.x / SCALE, n.z / SCALE); }

    private void leftClickAt(double x, double z) {
        click(MapPanel.worldPosToScreenPos(x * SCALE, z * SCALE), MouseEvent.BUTTON1, InputEvent.BUTTON1_DOWN_MASK);
    }

    private void rightClickAt(double x, double z) {
        click(MapPanel.worldPosToScreenPos(x * SCALE, z * SCALE), MouseEvent.BUTTON3, InputEvent.BUTTON3_DOWN_MASK);
    }

    @Test
    public void continuousIsNoLongerASetting() {
        for (java.lang.reflect.Field f : EditorXML.class.getDeclaredFields()) assertNotEquals("bContinuousConnections", f.getName());
        for (ShortcutManager.ShortcutID id : ShortcutManager.ShortcutID.values()) {
            assertFalse(id.name(), id.name().contains("CONTINUOUS"));
        }
        for (Component c : allComponents(tool.createToolOptions())) {
            if (c instanceof javax.swing.AbstractButton) assertNotEquals("Continuous", ((javax.swing.AbstractButton) c).getText());
        }
    }

    private static java.util.List<Component> allComponents(Container root) {
        java.util.List<Component> list = new ArrayList<>();
        for (Component c : root.getComponents()) {
            list.add(c);
            if (c instanceof Container) list.addAll(allComponents((Container) c));
        }
        return list;
    }

    @Test
    public void theStateLineSaysDrawingAPathAndNothingElse() {
        ToolPanel panel = new ToolPanel();
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
        assertEquals("idle: nothing", "", panel.getStateText());
        leftClick(a);
        assertEquals("Drawing a path", panel.getStateText());
        leftClick(b);
        assertEquals("the next path starts at once", "Drawing a path", panel.getStateText());
    }

    @Test
    public void aLinkBetweenTwoNodesIsPendingUntilApplyThenOneUndoStep() {
        ToolSettings.setLinkType(LinkType.REVERSE_PLUS_ONE_WAY);
        leftClick(a);
        assertTrue(LinkButton.isDrawing());
        leftClick(b);
        assertTrue("always continuous: the next link starts at the end", LinkButton.isDrawing());
        assertEquals(1, LinkButton.pendingCount());
        assertTrue("nothing written yet", a.outgoing.isEmpty());

        LinkButton.applyPending();
        assertEquals(LinkType.REVERSE_PLUS_ONE_WAY, LinkKinds.kindOf(a, b));
        assertEquals(0, LinkButton.pendingCount());
        AutoDriveEditor.changeManager.undo();
        assertTrue(a.outgoing.isEmpty() && b.outgoing.isEmpty());
    }

    @Test
    public void aNodeIsNeverLinkedToItself() {
        leftClick(a);
        leftClick(a);
        assertFalse("a second click on the start ends the path", LinkButton.isDrawing());
        assertEquals(0, LinkButton.pendingCount());
        LinkButton.applyPending();
        assertTrue(a.outgoing.isEmpty() && a.incoming.isEmpty());
        assertFalse("the editor's own link call refuses it too", MapPanel.createConnectionBetween(a, a, Connection.ConnectionType.REGULAR));
        assertTrue(a.outgoing.isEmpty() && a.incoming.isEmpty());
    }

    @Test
    public void aPlainClickOffTheNodesEndsTheLinkWithANewNode() {
        leftClick(a);
        leftClickAt(-20, 30);
        assertEquals(2, RoadMap.networkNodesList.size());
        LinkButton.applyPending();
        assertEquals(3, RoadMap.networkNodesList.size());
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, RoadMap.networkNodesList.getLast()));
    }

    @Test
    public void aClickOnTheEmptyMapStartsALinkFromANewNode() {
        leftClickAt(0, 30);
        assertTrue(LinkButton.isDrawing());
        assertEquals("the start node waits for the link", 2, RoadMap.networkNodesList.size());
        leftClick(b);
        LinkButton.applyPending();
        assertEquals(3, RoadMap.networkNodesList.size());
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(RoadMap.networkNodesList.getLast(), b));
    }

    @Test
    public void aClickOnTheStartNodeDropsTheLinkBeingDrawn() {
        leftClick(a);
        leftClick(a);
        assertFalse(LinkButton.isDrawing());
        assertEquals(0, LinkButton.pendingCount());
    }

    @Test
    public void theNextLinkAlwaysStartsAtTheEndAndAlsoEndsUpPending() {
        leftClick(a);
        leftClickAt(0, 30);
        assertTrue(LinkButton.isDrawing());
        leftClick(b);
        assertEquals(2, LinkButton.pendingCount());
        LinkButton.applyPending();
        MapNode middle = RoadMap.networkNodesList.getLast();
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, middle));
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(middle, b));
    }

    @Test
    public void anIdleClickOnALinkGivesItThePanelsTypeAsOneUndoStep() {
        LinkKinds.set(a, b, LinkType.TWO_WAY);
        ToolSettings.setLinkType(LinkType.ONE_WAY);
        leftClickAt(15, 0);
        assertFalse("no link is started", LinkButton.isDrawing());
        assertEquals("towards the end nearer the click", LinkType.ONE_WAY, LinkKinds.kindOf(a, b));
        AutoDriveEditor.changeManager.undo();
        assertEquals(LinkType.TWO_WAY, LinkKinds.kindOf(a, b));
    }

    @Test
    public void anAreaGivesEveryLinkItCrossesThePanelsTypeAsOneUndoStep() {
        MapNode c = node(3, 20, 40);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, c, LinkType.ONE_WAY);
        ToolSettings.setLinkType(LinkType.REVERSE);
        tool.retype(new ArrayList<>(Arrays.asList(new Connection(a, b, Connection.ConnectionType.REGULAR), new Connection(b, c, Connection.ConnectionType.REGULAR))), 0, 0);
        assertEquals(LinkType.REVERSE, LinkKinds.kindOf(a, b));
        assertEquals(LinkType.REVERSE, LinkKinds.kindOf(b, c));
        AutoDriveEditor.changeManager.undo();
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, b));
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(b, c));
    }

    @Test
    public void rightClickLadderDropsTheLinkBeingDrawnThenKeepsThePendingPaths() {
        leftClick(a);
        leftClick(b);
        assertTrue(LinkButton.isDrawing());
        rightClickAt(0, 40);
        assertFalse("the path being drawn is dropped", LinkButton.isDrawing());
        assertEquals(1, LinkButton.pendingCount());
        rightClickAt(0, 40);
        assertEquals("a right click never loses pending paths", 1, LinkButton.pendingCount());
        assertSame(tool, AutoDriveEditor.buttonManager.getCurrentButton());
        assertTrue(TextPanel.getMessage(), TextPanel.getMessage().contains("pending"));
    }

    @Test
    public void thePendingPathsHintGoesToTheTextPanelOnlyAndLeavesTheToolPanelAsItWas() throws Exception {
        LookAndFeel savedLaf = UIManager.getLookAndFeel();
        try {
            com.formdev.flatlaf.FlatLightLaf.setup();
            leftClick(a);
            leftClick(b);
            rightClickAt(0, 40);
            assertEquals(1, LinkButton.pendingCount());
            ToolPanel panel = ToolPanelRender.panel();
            BufferedImage before = ToolPanelRender.render(panel);
            rightClickAt(0, 40);
            BufferedImage after = ToolPanelRender.render(panel);
            ToolPanelRender.saveIfAsked("rightclick.png", after);
            assertEquals("1 path pending: Apply (Enter) or Cancel (Esc)", TextPanel.getMessage());
            assertFalse("not in the Tool panel: " + panel.getStateText(), panel.getStateText().contains("Apply (Enter)"));
            assertEquals("no highlight in the Tool panel", 0, ToolPanelRender.differingPixels(before, after));
        } finally {
            UIManager.setLookAndFeel(savedLaf);
        }
    }

    @Test
    public void countsUseTheRightPlural() {
        assertEquals("1 path pending: Apply (Enter) or Cancel (Esc)", LinkButton.pendingHint(1));
        assertEquals("2 paths pending: Apply (Enter) or Cancel (Esc)", LinkButton.pendingHint(2));
        java.util.ResourceBundle en = java.util.ResourceBundle.getBundle("locale.AutoDriveEditor", new java.util.Locale("en", "US"));
        for (String key : en.keySet()) {
            String v = en.getString(key);
            assertFalse(key + ": " + v, v.matches("(?s).*\\b1 \\w+s pending.*") || (v.contains("{n}") && key.endsWith("_one")));
        }
    }

    @Test
    public void theDroppedCountUsesTheRightPluralAndSaysNothingForNone() {
        assertNull(LinkButton.droppedMessage(0));
        assertEquals("Dropped 1 intermediate node too close to other nodes.", LinkButton.droppedMessage(1));
        assertEquals("Dropped 3 intermediate nodes too close to other nodes.", LinkButton.droppedMessage(3));
    }

    @Test
    public void applyDropsAnIntermediateNodeOnTopOfAnotherAndSaysSo() {
        double savedDistance = EditorXML.overlapScanDistance;
        try {
            EditorXML.overlapScanDistance = 0.10;
            ToolSettings.setSpacing(2);
            // 2 cm off the middle of a -> b, where the middle intermediate node would land
            MapNode c = node(3, 0, 0.1);
            leftClick(a);
            leftClick(b);
            LinkButton.applyPending();
            assertEquals("a, b, c and two of the three intermediate nodes", 5, RoadMap.networkNodesList.size());
            assertTrue(c.incoming.isEmpty() && c.outgoing.isEmpty());
            assertTrue(TextPanel.getMessage(), TextPanel.getMessage().endsWith("Dropped 1 intermediate node too close to other nodes."));
        } finally {
            EditorXML.overlapScanDistance = savedDistance;
        }
    }

    @Test
    public void thePendingSectionHasNoHintLineUnderItsButtons() {
        leftClick(a);
        leftClick(b);
        assertTrue(LinkButton.escape());
        JComponent page = tool.createToolOptions();
        java.util.List<Component> all = allComponents(page);
        for (Component c : all) {
            String text = c instanceof JLabel ? ((JLabel) c).getText() : c instanceof WrappedText ? ((WrappedText) c).getText() : null;
            if (text != null) assertFalse(text, text.contains("Apply (Enter) or Cancel"));
        }
    }

    @Test
    public void escDropsTheLinkBeingDrawnThenCancelsThePendingPaths() {
        leftClick(a);
        leftClick(b);
        assertTrue(LinkButton.escape());
        assertFalse(LinkButton.isDrawing());
        assertEquals(1, LinkButton.pendingCount());
        assertTrue(LinkButton.escape());
        assertEquals(0, LinkButton.pendingCount());
        assertTrue(a.outgoing.isEmpty());
    }

    @Test
    public void pickingAnotherToolAppliesThePendingPaths() {
        leftClick(a);
        leftClick(b);
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("CutLinkButton").buttonNode);
        assertEquals(LinkType.ONE_WAY, LinkKinds.kindOf(a, b));
    }

    @Test
    public void lTurnsTheToolOnThenCyclesTheFourLinkTypes() {
        AutoDriveEditor.buttonManager.deSelectAll();
        ToolSettings.setLinkType(LinkType.ONE_WAY);
        Action l = AutoDriveEditor.getMapPanel().getActionMap().get(ShortcutID.NEW_LINEAR_LINE_SHORTCUT);
        l.actionPerformed(null);
        assertSame(tool, AutoDriveEditor.buttonManager.getCurrentButton());
        assertEquals(LinkType.ONE_WAY, ToolSettings.getLinkType());
        for (LinkType next : new LinkType[]{LinkType.TWO_WAY, LinkType.REVERSE, LinkType.REVERSE_PLUS_ONE_WAY, LinkType.ONE_WAY}) {
            l.actionPerformed(null);
            assertEquals(next, ToolSettings.getLinkType());
        }
    }

    @Test
    public void theToolPanelPageChoosesTheTypeAndShowsThePendingPaths() {
        ToolPanel panel = new ToolPanel();
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
        panel.refresh(true);
        JComponent page = panel.getOptionsPage();
        java.util.List<OptionCard> radios = new ArrayList<>();
        collect(panel, OptionCard.class, radios);
        OptionCard rpow = null;
        for (OptionCard r : radios) if (r.getText().equals("Reverse +\none-way")) rpow = r;
        assertNotNull(rpow);
        rpow.doClick();
        assertEquals(LinkType.REVERSE_PLUS_ONE_WAY, ToolSettings.getLinkType());
        assertNotNull(page.getClientProperty("pendingLabel"));
    }

    @Test
    public void thePendingSectionFlipsDirectionWithTheFlipToolIcon() {
        JComponent page = tool.createToolOptions();
        JButton flip = (JButton) page.getClientProperty("reverseButton");
        assertEquals("Flip direction", flip.getText());
        assertNotNull(flip.getIcon());
        assertEquals(IconManager.getSVGIcon(IconManager.BUTTON_FLIP_CONNECTION_ICON).getName(),
                ((com.formdev.flatlaf.extras.FlatSVGIcon) flip.getIcon()).getName());
    }

    private static <T> void collect(Container c, Class<T> type, java.util.List<T> into) {
        for (Component ch : c.getComponents()) {
            if (type.isInstance(ch)) into.add(type.cast(ch));
            if (ch instanceof Container) collect((Container) ch, type, into);
        }
    }

    @Test
    public void nearANodeTheNodeIsHoveredNotOneOfItsLinks() {
        MapNode a = node(1, -60, 0), b = node(2, 0, 0), c = node(3, 60, 0);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        LinkKinds.set(b, c, LinkType.ONE_WAY);
        Point at = MapPanel.worldPosToScreenPos(b.x, b.z);
        // 3 px beyond the node's edge, on its link to c: the tool still picks the node
        Point near = new Point(at.x + (int) MapPanel.nodeSizeScaledHalf + 3, at.y);
        mouse.mouseMoved(new MouseEvent(AutoDriveEditor.getMapPanel(), MouseEvent.MOUSE_MOVED, 0, 0, near.x, near.y, 0, false, MouseEvent.NOBUTTON));
        assertNull("no hovered link", AutoDriveEditor.getMapPanel().hoveredLink);
        assertSame(b, AutoDriveEditor.getMapPanel().hoveredNode);
    }
}
