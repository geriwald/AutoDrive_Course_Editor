package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.Links.LinkEnd;
import AutoDriveEditor.Classes.Manoeuvres.ManoeuvreVehicle;
import AutoDriveEditor.Classes.Manoeuvres.ReverseParkingPlan;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.ManoeuvreButton;
import AutoDriveEditor.GUI.Help.WrappedText;
import AutoDriveEditor.GUI.ToolPanel.ManoeuvreOptionsPage;
import AutoDriveEditor.GUI.ToolPanel.OptionRow;
import AutoDriveEditor.GUI.ToolPanel.ToolPanel;
import AutoDriveEditor.Listeners.MouseListener;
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
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static AutoDriveEditor.Locale.LocaleManager.getLocaleString;
import static org.junit.Assert.*;

/** The Manoeuvre tool with Reverse parking: picks, drags, merge, road, Apply / Cancel and the page (spec 4.3, 4.5, 16). */
public class ManoeuvreToolTest {

    private RoadMap savedMap;
    private boolean savedGrid, savedNodeSnap;
    private ManoeuvreVehicle savedVehicle;
    private MouseListener mouse;
    private List<MapNode> road;
    private int nextId;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedGrid = EditorXML.bGridSnapEnabled;
        savedNodeSnap = EditorXML.bNodeSnapEnabled;
        savedVehicle = ToolSettings.getManoeuvreVehicle();
        ToolSettings.setManoeuvreVehicle(ManoeuvreVehicle.TRACTOR);
        EditorXML.bGridSnapEnabled = false;
        EditorXML.bNodeSnapEnabled = false;
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.zoomLevel = 4;
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        mouse = new MouseListener();
        nextId = 1;
        road = new ArrayList<>();
        for (double z = -55; z <= 55.1; z += 10) road.add(node(30, z));
        for (int i = 0; i + 1 < road.size(); i++) LinkKinds.set(road.get(i), road.get(i + 1), LinkType.TWO_WAY);
        ManoeuvreButton tool = (ManoeuvreButton) SharedToolbar.byId("ManoeuvreButton");
        tool.getButton().setEnabled(true);
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
    }

    @After
    public void tearDown() {
        ManoeuvreButton.cancelPending();
        AutoDriveEditor.buttonManager.deSelectAll();
        SharedToolbar.reset();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        MapPanel.zoomLevel = 1;
        EditorXML.bGridSnapEnabled = savedGrid;
        EditorXML.bNodeSnapEnabled = savedNodeSnap;
        ToolSettings.setManoeuvreVehicle(savedVehicle);
    }

    private MapNode node(double x, double z) {
        MapNode n = new MapNode(nextId++, x, 0, z, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(n);
        return n;
    }

    private static Point at(double x, double z) { return MapPanel.worldPosToScreenPos(x, z); }

    private static Point at(Point2D w) { return at(w.getX(), w.getY()); }

    private static Point at(MapNode n) { return at(n.x, n.z); }

    private Component map() { return AutoDriveEditor.getMapPanel(); }

    private void move(Point p) {
        mouse.mouseMoved(new MouseEvent(map(), MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
    }

    private void press(Point p, int mods) {
        move(p);
        mouse.mousePressed(new MouseEvent(map(), MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK | mods, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    private void dragTo(Point p, int mods) {
        mouse.mouseDragged(new MouseEvent(map(), MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK | mods, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
    }

    private void release(Point p, int mods) {
        mouse.mouseReleased(new MouseEvent(map(), MouseEvent.MOUSE_RELEASED, 0, mods, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(map(), MouseEvent.MOUSE_CLICKED, 0, mods, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    private void click(Point p) {
        press(p, 0);
        release(p, 0);
    }

    private void drag(Point from, Point to, int mods) {
        press(from, mods);
        dragTo(new Point((from.x + to.x) / 2, (from.y + to.y) / 2), mods);
        dragTo(to, mods);
        release(to, mods);
    }

    private void pickDefault() {
        click(at(0, 0));
        click(at(50, 0));
        assertTrue(ManoeuvreButton.isPending());
    }

    @Test
    public void twoClicksPickTheGarageThenTheTurnaround() {
        assertEquals(ManoeuvreButton.STATE_IDLE, ManoeuvreButton.controlState());
        click(at(0, 0));
        assertEquals(ManoeuvreButton.STATE_GARAGE, ManoeuvreButton.controlState());
        click(at(50, 0));
        assertEquals(ManoeuvreButton.STATE_PENDING, ManoeuvreButton.controlState());
        ReverseParkingPlan plan = ManoeuvreButton.plan();
        assertTrue(plan.problems.toString(), plan.isValid());
        assertEquals(30, plan.crossing.getX(), 0.3);
    }

    @Test
    public void aTurnaroundOnALinkedNodeIsRefused() {
        click(at(0, 0));
        click(at(road.get(5)));
        assertFalse(ManoeuvreButton.isPending());
        assertEquals(ManoeuvreButton.STATE_GARAGE, ManoeuvreButton.controlState());
    }

    @Test
    public void applyWritesOneUndoStepAndEndsTheManoeuvre() {
        pickDefault();
        int before = RoadMap.networkNodesList.size();
        assertTrue(ManoeuvreButton.applyKey());
        assertFalse(ManoeuvreButton.isPending());
        assertTrue(RoadMap.networkNodesList.size() > before + 6);
        MapNode g = RoadMap.networkNodesList.get(before);
        assertTrue("the new garage carries the destination", g.hasMapMarker());
        AutoDriveEditor.changeManager.undo();
        assertEquals(before, RoadMap.networkNodesList.size());
    }

    @Test
    public void escapeDropsTheGarageThenCancelsThePendingManoeuvre() {
        click(at(0, 0));
        assertTrue(ManoeuvreButton.escape());
        assertFalse(ManoeuvreButton.hasWorkInProgress());
        int before = RoadMap.networkNodesList.size();
        pickDefault();
        assertTrue(ManoeuvreButton.escape());
        assertFalse(ManoeuvreButton.isPending());
        assertEquals(before, RoadMap.networkNodesList.size());
        assertFalse(ManoeuvreButton.escape());
    }

    @Test
    public void aRightClickKeepsThePendingManoeuvreAndDropsALoneGarage() {
        pickDefault();
        ManoeuvreButton tool = (ManoeuvreButton) SharedToolbar.byId("ManoeuvreButton");
        Point p = at(10, 40);
        tool.mousePressed(new MouseEvent(map(), MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON3_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON3));
        assertTrue(ManoeuvreButton.isPending());
        ManoeuvreButton.cancelPending();
        click(at(0, 0));
        tool.mousePressed(new MouseEvent(map(), MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON3_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON3));
        assertFalse(ManoeuvreButton.hasWorkInProgress());
    }

    @Test
    public void aRightClickOnAPendingManoeuvreLeavesTheToolPanelAsItWas() throws Exception {
        LookAndFeel savedLaf = UIManager.getLookAndFeel();
        try {
            com.formdev.flatlaf.FlatLightLaf.setup();
            pickDefault();
            ToolPanel panel = ToolPanelRender.panel();
            BufferedImage before = ToolPanelRender.render(panel);
            ManoeuvreButton tool = (ManoeuvreButton) SharedToolbar.byId("ManoeuvreButton");
            Point p = at(10, 40);
            tool.mousePressed(new MouseEvent(map(), MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON3_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON3));
            assertTrue(ManoeuvreButton.isPending());
            assertEquals("no highlight in the Tool panel", 0, ToolPanelRender.differingPixels(before, ToolPanelRender.render(panel)));
        } finally {
            UIManager.setLookAndFeel(savedLaf);
        }
    }

    @Test
    public void theDoorAndAlignSlideOnTheAxisWithinTheirRanges() {
        pickDefault();
        ReverseParkingPlan plan = ManoeuvreButton.plan();
        drag(at(plan.door), at(15, 6), 0);
        plan = ManoeuvreButton.plan();
        assertEquals(15, plan.door.getX(), 0.3);
        assertEquals(0, plan.door.getY(), 1e-9);
        drag(at(plan.door), at(29, 0), 0);
        assertEquals(27, ManoeuvreButton.plan().door.getX(), 1e-9);
        drag(at(ManoeuvreButton.plan().align), at(45, -4), 0);
        plan = ManoeuvreButton.plan();
        assertEquals(45, plan.align.getX(), 0.3);
        assertEquals(0, plan.align.getY(), 1e-9);
        assertEquals(ReverseParkingPlan.Measure.TOO_SHORT, plan.measure());
    }

    @Test
    public void alignDefaultsToTheVehicleLength() {
        pickDefault();
        assertEquals(42, ManoeuvreButton.plan().align.getX(), 1e-6);
        ToolSettings.setManoeuvreVehicle(ManoeuvreVehicle.TRACTOR_TRAILER);
        assertEquals(33, ManoeuvreButton.plan().align.getX(), 1e-6); // 50 - 18 = 32, clamped 3 m past the road
    }

    @Test
    public void droppingTheTurnaroundOnAFreeNodeMergesAndDetachPutsANewNodeBack() {
        MapNode free = node(55, 5);
        pickDefault();
        drag(at(50, 0), at(free), 0);
        assertTrue(ManoeuvreButton.getTurnaround().is(free));
        ManoeuvreButton.detach(ManoeuvreButton.Handle.TURNAROUND);
        LinkEnd t = ManoeuvreButton.getTurnaround();
        assertTrue(t.isNew());
        assertEquals(55, t.getX(), 1e-9);
    }

    @Test
    public void altNeverMerges() {
        MapNode free = node(55, 5);
        pickDefault();
        drag(at(50, 0), at(free), InputEvent.ALT_DOWN_MASK);
        assertTrue(ManoeuvreButton.getTurnaround().isNew());
    }

    @Test
    public void droppingTheTurnaroundOnALinkedNodeIsRefused() {
        MapNode a = node(60, 10), b = node(70, 10);
        LinkKinds.set(a, b, LinkType.ONE_WAY);
        pickDefault();
        drag(at(50, 0), at(a), 0);
        LinkEnd t = ManoeuvreButton.getTurnaround();
        assertTrue(t.isNew());
        assertEquals(50, t.getX(), 0.3);
    }

    @Test
    public void theGarageMergesIntoAnyNode() {
        MapNode a = node(-5, 5), b = node(-15, 5);
        LinkKinds.set(a, b, LinkType.TWO_WAY);
        pickDefault();
        drag(at(0, 0), at(a), 0);
        assertTrue(ManoeuvreButton.getGarage().is(a));
    }

    @Test
    public void aClickOnANodeOfAnotherCrossingRoadUsesThatRoad() {
        List<MapNode> second = new ArrayList<>();
        for (double z = -55; z <= 55.1; z += 10) second.add(node(40, z));
        for (int i = 0; i + 1 < second.size(); i++) LinkKinds.set(second.get(i), second.get(i + 1), LinkType.TWO_WAY);
        click(at(0, 0));
        click(at(60, 0));
        assertEquals(30, ManoeuvreButton.plan().crossing.getX(), 0.3);
        click(at(second.get(0)));
        assertEquals(40, ManoeuvreButton.plan().crossing.getX(), 0.3);
        MapNode a = node(100, 100), b = node(110, 100);
        LinkKinds.set(a, b, LinkType.TWO_WAY);
        assertFalse(ManoeuvreButton.pickRoad(a));
        assertEquals(40, ManoeuvreButton.plan().crossing.getX(), 0.3);
    }

    @Test
    public void anotherToolAppliesAValidManoeuvreAndDropsAnInvalidOne() {
        int before = RoadMap.networkNodesList.size();
        pickDefault();
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("MultiSelectButton").buttonNode);
        assertFalse(ManoeuvreButton.isPending());
        assertTrue(RoadMap.networkNodesList.size() > before);
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("ManoeuvreButton").buttonNode);
        int written = RoadMap.networkNodesList.size();
        click(at(0, 100));
        click(at(20, 100)); // no road there
        assertFalse(ManoeuvreButton.plan().isValid());
        AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("MultiSelectButton").buttonNode);
        assertFalse(ManoeuvreButton.isPending());
        assertEquals(written, RoadMap.networkNodesList.size());
    }

    @Test
    public void thePageStartsWithTheManoeuvreRowAndFollowsTheVehicle() {
        ManoeuvreOptionsPage page = new ManoeuvreOptionsPage();
        OptionRow first = (OptionRow) page.getComponent(0);
        assertEquals("toolpanel_manoeuvre_label", first.getLabelKey());
        WrappedText soon = (WrappedText) page.getClientProperty("moreSoon");
        assertEquals("wraps instead of being cut with an ellipsis", getLocaleString("toolpanel_manoeuvre_more_soon"), soon.getText());
        assertEquals(UIManager.getColor("Label.disabledForeground"), soon.getForeground());
        OptionRow vehicles = null;
        for (Component c : page.getComponents()) if (c instanceof OptionRow && "toolpanel_vehicle_label".equals(((OptionRow) c).getLabelKey())) vehicles = (OptionRow) c;
        assertNotNull(vehicles);
        assertEquals(4, vehicles.getCards().size());
        vehicles.getCards().get(3).doClick(0);
        assertEquals(ManoeuvreVehicle.TRUCK_TRAILER, ToolSettings.getManoeuvreVehicle());
        assertTrue(labels(page).toString(), labels(page).contains("radius 12 m + 1.8 m for the trailer, length 20 m"));
        vehicles.getCards().get(1).doClick(0);
        assertTrue(labels(page).contains("radius 8 m, length 8 m"));
    }

    // spec 16.9: the tool draws a trailer rig's forward curves at its radius plus the trailer offset
    @Test
    public void aTrailerRigDrawsItsForwardCurvesWider() {
        ToolSettings.setManoeuvreVehicle(ManoeuvreVehicle.TRACTOR_TRAILER);
        ManoeuvreButton.pick(LinkEnd.newAt(0, 0), LinkEnd.newAt(70, 0));
        ReverseParkingPlan plan = ManoeuvreButton.plan();
        assertTrue(plan.problems.toString(), plan.isValid());
        assertTrue("tightest " + plan.tightest, plan.tightest >= 11.8 * 0.99);
    }

    @Test
    public void aShortReverseLegWarnsAndApplyStaysEnabled() {
        ManoeuvreOptionsPage page = new ManoeuvreOptionsPage();
        JLabel line = (JLabel) page.getClientProperty("reverseLegLine");
        pickDefault();
        assertFalse(line.isVisible());
        ManoeuvreButton.pick(LinkEnd.newAt(20, 0), LinkEnd.newAt(36, 0)); // 16 m, a tractor needs 9 + 8
        assertTrue(ManoeuvreButton.plan().problems.toString(), ManoeuvreButton.plan().isValid());
        assertTrue(line.isVisible());
        assertEquals("Reverse leg too short for AutoDrive: 16 m, needs 17 m", line.getText());
        assertEquals(page.getClientProperty("warnColour"), line.getForeground());
        assertTrue(((JButton) page.getClientProperty("applyButton")).isEnabled());
    }

    @Test
    public void applyIsDisabledWhileARuleFails() {
        ManoeuvreOptionsPage page = new ManoeuvreOptionsPage();
        click(at(0, 100));
        click(at(20, 100));
        assertFalse(((JButton) page.getClientProperty("applyButton")).isEnabled());
        ManoeuvreButton.cancelPending();
        pickDefault();
        assertTrue(((JButton) page.getClientProperty("applyButton")).isEnabled());
    }

    private static List<String> labels(Container c) {
        List<String> out = new ArrayList<>();
        for (Component k : c.getComponents()) {
            if (k instanceof JLabel) out.add(((JLabel) k).getText());
            if (k instanceof Container) out.addAll(labels((Container) k));
        }
        return out;
    }

    private void paint() {
        BufferedImage img = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        SharedToolbar.byId("ManoeuvreButton").drawToScreen(g);
        g.dispose();
    }

    @Test
    public void theLivePreviewBeforeTheTurnaroundIsPickedPaintsAcrossARoad() {
        // Géraud's Les Alpes crash: garage picked, the pointer across a road, every repaint threw
        click(at(0, 0));
        move(at(50, 0));
        paint();
        move(at(55, 3));
        paint();
        assertEquals(ManoeuvreButton.STATE_GARAGE, ManoeuvreButton.controlState());
    }

    @Test
    public void thePlanIsReusedUntilSomethingChanges() {
        pickDefault();
        ReverseParkingPlan first = ManoeuvreButton.plan();
        paint();
        assertSame(first, ManoeuvreButton.plan());
        ManoeuvreButton.slide(ManoeuvreButton.Handle.DOOR, new Point2D.Double(14, 0));
        ReverseParkingPlan moved = ManoeuvreButton.plan();
        assertNotSame(first, moved);
        assertEquals(14, moved.door.getX(), 1e-9);
        // a road node moved by hand (no topology change) is seen too
        road.get(5).x = 31;
        assertNotSame(moved, ManoeuvreButton.plan());
    }

    @Test
    public void thePlanIsRebuiltWhenTheMaxLateralAccelerationChanges() {
        // the curves are spaced with the turn limit, the Target speed and the radius rule both
        double saved = ToolSettings.getLateralAcceleration();
        try {
            pickDefault();
            ReverseParkingPlan first = ManoeuvreButton.plan();
            assertSame(first, ManoeuvreButton.plan());
            ToolSettings.setLateralAcceleration(saved == 4.0 ? 2.0 : 4.0);
            assertNotSame(first, ManoeuvreButton.plan());
        } finally {
            ToolSettings.setLateralAcceleration(saved);
        }
    }

    @Test
    public void aRoadJointSlidesAlongTheRoadAndTakesARoadNodeItIsDroppedOn() {
        pickDefault();
        ReverseParkingPlan plan = ManoeuvreButton.plan();
        Point2D out = plan.joint(ReverseParkingPlan.Role.EXIT_AFTER).position;
        press(at(out), 0);
        dragTo(at(33, 22), 0);
        paint(); // the range is drawn while dragging
        release(at(33, 22), 0);
        ReverseParkingPlan.Joint j = ManoeuvreButton.plan().joint(ReverseParkingPlan.Role.EXIT_AFTER);
        assertEquals(30, j.position.getX(), 1e-6);
        assertEquals(22, j.position.getY(), 0.3);
        // dropped on the road node at z = 35: the joint is that node
        drag(at(j.position), at(road.get(9)), 0);
        j = ManoeuvreButton.plan().joint(ReverseParkingPlan.Role.EXIT_AFTER);
        assertTrue(j.end.is(road.get(9)));
        // the entry joint of that side was not moved
        assertEquals(plan.distances.get(ReverseParkingPlan.Role.ENTRY_AFTER), ManoeuvreButton.plan().distances.get(ReverseParkingPlan.Role.ENTRY_AFTER), 1e-9);
    }

    @Test
    public void entryAndExitJointsAreWrittenAsFourNodes() {
        pickDefault();
        int before = RoadMap.networkNodesList.size();
        assertTrue(ManoeuvreButton.applyPending());
        int joints = 0;
        for (MapNode n : RoadMap.networkNodesList.subList(before, RoadMap.networkNodesList.size())) if (Math.abs(n.x - 30) < 1e-6) joints++;
        assertEquals(4, joints);
    }

    // spec 16.8: main roads first, Shift for secondary roads

    private List<MapNode> secondaryRoad(double x, double z0) {
        List<MapNode> nodes = new ArrayList<>();
        for (double z = z0 - 55; z <= z0 + 55.1; z += 10) {
            MapNode n = node(x, z);
            n.flag = MapNode.NODE_FLAG_SUBPRIO;
            nodes.add(n);
        }
        for (int i = 0; i + 1 < nodes.size(); i++) LinkKinds.set(nodes.get(i), nodes.get(i + 1), LinkType.TWO_WAY);
        return nodes;
    }

    private void click(Point p, int mods) {
        press(p, mods);
        release(p, mods);
    }

    @Test
    public void aSecondaryOnlyRoadNeedsShiftAndTheTextPanelSaysSoOnce() {
        secondaryRoad(30, 200);
        click(at(0, 200));
        click(at(50, 200));
        ReverseParkingPlan plan = ManoeuvreButton.plan();
        assertTrue(plan.problems.contains(ReverseParkingPlan.Problem.NO_ROAD));
        paint();
        assertEquals(getLocaleString("toolbar_manoeuvre_secondary_road_hint"), TextPanel.getMessage());
        TextPanel.showInTextArea("", true, false);
        paint();
        assertEquals("once", "", TextPanel.getMessage());
        ManoeuvreButton.cancelPending();
        click(at(0, 200));
        click(at(50, 200), InputEvent.SHIFT_DOWN_MASK);
        plan = ManoeuvreButton.plan();
        assertTrue(plan.problems.toString(), plan.isValid());
        assertEquals(30, plan.crossing.getX(), 0.3);
    }

    @Test
    public void aClickOnASecondaryRoadNodeUsesItOnlyWithShift() {
        List<MapNode> track = secondaryRoad(40, 0);
        click(at(0, 0));
        click(at(60, 0));
        assertEquals(30, ManoeuvreButton.plan().crossing.getX(), 0.3);
        click(at(track.get(0)));
        assertEquals(30, ManoeuvreButton.plan().crossing.getX(), 0.3);
        assertEquals(getLocaleString("toolbar_manoeuvre_secondary_road_hint"), TextPanel.getMessage());
        click(at(track.get(0)), InputEvent.SHIFT_DOWN_MASK);
        assertEquals(40, ManoeuvreButton.plan().crossing.getX(), 0.3);
    }

    @Test
    public void aJointDroppedOnASecondaryRoadNodeWithShiftTakesIt() {
        List<MapNode> track = secondaryRoad(30, 200);
        click(at(0, 200));
        click(at(50, 200), InputEvent.SHIFT_DOWN_MASK);
        ReverseParkingPlan.Joint j = ManoeuvreButton.plan().joint(ReverseParkingPlan.Role.EXIT_AFTER);
        MapNode target = null;
        // the road node of the joint's side nearest 20 m from the crossing
        double best = Double.POSITIVE_INFINITY;
        for (MapNode n : track) {
            double d = ManoeuvreButton.plan().roadLine.distanceOfNode(n, false);
            if (!Double.isNaN(d) && Math.abs(d - 20) < best) {
                best = Math.abs(d - 20);
                target = n;
            }
        }
        assertNotNull(target);
        drag(at(j.position), at(target), InputEvent.SHIFT_DOWN_MASK);
        assertTrue(ManoeuvreButton.plan().joint(ReverseParkingPlan.Role.EXIT_AFTER).end.is(target));
        assertTrue("the secondary road is kept", ManoeuvreButton.plan().isValid());
    }

    @Test
    public void aSecondGarageBesideAWrittenManoeuvreTakesTheMainRoad() {
        ToolSettings.NodeType type = ToolSettings.getManoeuvreNodeType();
        ToolSettings.setManoeuvreNodeType(ToolSettings.NodeType.SECONDARY);
        pickDefault();
        assertTrue(ManoeuvreButton.applyPending());
        ToolSettings.setManoeuvreNodeType(type);
        click(at(0, -6));
        click(at(50, -6));
        ReverseParkingPlan plan = ManoeuvreButton.plan();
        assertTrue(plan.problems.toString(), plan.isValid());
        assertEquals(30, plan.crossing.getX(), 1e-6);
        for (ReverseParkingPlan.Joint j : plan.joints) assertEquals(30, j.position.getX(), 1e-6);
    }
}
