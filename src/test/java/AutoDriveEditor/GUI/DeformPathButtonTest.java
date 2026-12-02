package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Classes.KeyBinds.Shortcut;
import AutoDriveEditor.Classes.Util_Classes.NodeSpacing;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.DeformPathButton;
import AutoDriveEditor.GUI.Buttons.Toolbar.Nodes.LinkButton;
import AutoDriveEditor.GUI.Help.ToolControls;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.ChangeManager;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.Managers.NodeDragMover;
import AutoDriveEditor.Managers.ShortcutManager;
import AutoDriveEditor.RoadNetwork.*;
import AutoDriveEditor.XMLConfig.EditorXML;
import AutoDriveEditor.XMLConfig.ToolSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

import static org.junit.Assert.*;

/** The Deform tool in the editor: gestures, cancel, wheel, undo and selection (spec 2026-12-01-path-deform-tool, 3.1, 3.8, 4). */
public class DeformPathButtonTest {

    private RoadMap savedMap;
    private double savedSpacing, savedRadius;
    private boolean savedResample;
    private Falloff savedFalloff;
    private MouseListener mouse;
    // a straight two-way road of 41 nodes, one every 2 m along x, from (0, 100)
    private MapNode[] n;

    @Before
    public void setUp() {
        SharedToolbar.get();
        savedMap = MapPanel.roadMap;
        savedSpacing = ToolSettings.getSpacing();
        savedRadius = ToolSettings.getDeformRadius();
        savedResample = ToolSettings.isDeformResample();
        savedFalloff = ToolSettings.getDeformFalloff();
        ToolSettings.setSpacing(NodeSpacing.MAX);
        ToolSettings.setDeformRadius(20);
        ToolSettings.setDeformFalloff(Falloff.SMOOTH);
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.zoomLevel = 2;
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        MultiSelectManager.clearMultiSelection();
        if (AutoDriveEditor.nodeDragMover == null) AutoDriveEditor.nodeDragMover = new NodeDragMover();
        mouse = new MouseListener();
        n = new MapNode[41];
        for (int i = 0; i < n.length; i++) {
            n[i] = new MapNode(i + 1, 2 * i, 0, 100, MapNode.NODE_FLAG_REGULAR, false);
            RoadMap.networkNodesList.add(n[i]);
        }
        for (int i = 0; i + 1 < n.length; i++) LinkKinds.set(n[i], n[i + 1], LinkType.TWO_WAY);
        use("DeformPathButton");
    }

    @After
    public void tearDown() throws Exception {
        stopZoomAnimation();
        DeformPathButton.cancelDrag();
        LinkButton.cancelPending();
        MultiSelectManager.clearMultiSelection();
        AutoDriveEditor.buttonManager.deSelectAll();
        SharedToolbar.reset();
        AutoDriveEditor.changeManager.clear();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
        MapPanel.zoomLevel = 1;
        ToolSettings.setSpacing(savedSpacing);
        ToolSettings.setDeformRadius(savedRadius);
        ToolSettings.setDeformResample(savedResample);
        ToolSettings.setDeformFalloff(savedFalloff);
    }

    private static void use(String id) {
        BaseButton tool = SharedToolbar.byId(id);
        tool.getButton().setEnabled(true);
        AutoDriveEditor.buttonManager.makeCurrent(tool.buttonNode);
    }

    private static Point screen(double x, double z) {
        Point p = MapPanel.worldPosToScreenPos(x, z);
        return new Point(p.x, p.y);
    }

    private static Component map() { return AutoDriveEditor.getMapPanel(); }

    private void press(Point p, int button) {
        int mask = button == MouseEvent.BUTTON1 ? InputEvent.BUTTON1_DOWN_MASK : InputEvent.BUTTON3_DOWN_MASK;
        mouse.mousePressed(new MouseEvent(map(), MouseEvent.MOUSE_PRESSED, 0, mask, p.x, p.y, 1, false, button));
    }

    private void drag(Point p) {
        mouse.mouseDragged(new MouseEvent(map(), MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 0, false, MouseEvent.NOBUTTON));
    }

    private void release(Point p, int button) {
        mouse.mouseReleased(new MouseEvent(map(), MouseEvent.MOUSE_RELEASED, 0, 0, p.x, p.y, 1, false, button));
    }

    private void wheel(Point p, int rotation) {
        mouse.mouseWheelMoved(new MouseWheelEvent(map(), MouseEvent.MOUSE_WHEEL, 0, 0, p.x, p.y, 0, false,
                MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, rotation));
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

    private void startDragOnMiddle() {
        press(screen(n[20].x, n[20].z), MouseEvent.BUTTON1);
        drag(screen(n[20].x, n[20].z + 10));
        assertTrue(DeformPathButton.isDragging());
    }

    @Test
    public void deformSitsRightAfterPathAndItsKeyIsShiftP() {
        List<BaseButton> buttons = SharedToolbar.get().getToolbarButtons();
        int path = buttons.indexOf(SharedToolbar.byId("LinkButton"));
        assertSame(SharedToolbar.byId("DeformPathButton"), buttons.get(path + 1));
        assertEquals(java.awt.event.KeyEvent.VK_P, ShortcutManager.getUserShortcutByID(ShortcutManager.ShortcutID.DEFORM_PATH_SHORTCUT).getKeyCode());
    }

    @Test
    public void aLeftDragBendsThePathAndTheReleaseIsOneUndoStepThatSelectsNothing() {
        ToolSettings.setDeformResample(false);
        MultiSelectManager.selectOnly(Arrays.asList(n[0], n[1]));
        List<Object> before = state();
        startDragOnMiddle();
        assertTrue("the node moves during the drag", n[20].z > 105);
        assertTrue(n[25].z > 100);
        assertEquals(100, n[35].z, 0);
        release(screen(n[20].x, n[20].z), MouseEvent.BUTTON1);
        assertFalse(DeformPathButton.isDragging());
        assertTrue(MultiSelectManager.multiSelectList.isEmpty());
        assertNotEquals(before, state());
        AutoDriveEditor.changeManager.undo();
        assertEquals(before, state());
        assertTrue("undo selects the restored nodes", MultiSelectManager.multiSelectList.contains(n[20]));
        assertTrue("and the ends of the span", MultiSelectManager.multiSelectList.contains(n[30]));
        AutoDriveEditor.changeManager.redo();
        assertTrue(n[20].z > 105);
    }

    @Test
    public void withResampleOnTheReleaseReplacesTheBentSpan() {
        ToolSettings.setDeformResample(true);
        startDragOnMiddle();
        assertNotNull("the live resample preview", DeformPathButton.preview());
        release(screen(n[20].x, n[20].z), MouseEvent.BUTTON1);
        assertFalse(RoadMap.networkNodesList.contains(n[20]));
        assertTrue(RoadMap.networkNodesList.contains(n[10]));
        assertTrue(RoadMap.networkNodesList.contains(n[30]));
        assertNull(DeformPathButton.preview());
    }

    @Test
    public void escCancelsTheDragAndLeavesNoUndoStep() {
        List<Object> before = state();
        startDragOnMiddle();
        assertTrue(NodeDragMover.escape());
        assertFalse(DeformPathButton.isDragging());
        assertEquals(before, state());
        release(screen(n[20].x, n[20].z + 10), MouseEvent.BUTTON1);
        assertEquals(before, state());
        assertFalse(AutoDriveEditor.changeManager.canUndo());
        assertTrue("Esc did not leave the tool", AutoDriveEditor.buttonManager.getCurrentButton() instanceof DeformPathButton);
    }

    @Test
    public void aRightPressDuringTheDragCancelsItAndNothingElse() {
        List<Object> before = state();
        startDragOnMiddle();
        Point here = screen(n[20].x, n[20].z);
        press(here, MouseEvent.BUTTON3);
        assertFalse(DeformPathButton.isDragging());
        assertEquals(before, state());
        release(here, MouseEvent.BUTTON3);
        mouse.mouseClicked(new MouseEvent(map(), MouseEvent.MOUSE_CLICKED, 0, 0, here.x, here.y, 1, false, MouseEvent.BUTTON3));
        assertFalse(AutoDriveEditor.nodeDragMover.isCapturing());
        assertTrue("the right click did not go back to Select", AutoDriveEditor.buttonManager.getCurrentButton() instanceof DeformPathButton);
        release(here, MouseEvent.BUTTON1);
        assertEquals(before, state());
    }

    // a wheel step starts a 120 ms animation on a Swing timer; left running, it rewrites the zoom of the next test
    private static void stopZoomAnimation() throws Exception {
        java.lang.reflect.Field f = MapPanel.class.getDeclaredField("smoothZoom");
        f.setAccessible(true);
        MapPanel map = AutoDriveEditor.getMapPanel();
        // on the event thread, where the timer fires, so no animation frame is half way through
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            try {
                ((SmoothZoom) f.get(map)).stop();
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException(ex);
            }
            if (map.zoomTimer != null) {
                map.zoomTimer.stop();
                map.zoomTimer = null;
            }
        });
    }

    // where the map's zoom is going: the zoom itself animates towards it
    private static double zoomTarget() throws Exception {
        java.lang.reflect.Field f = MapPanel.class.getDeclaredField("smoothZoom");
        f.setAccessible(true);
        Object smooth = f.get(AutoDriveEditor.getMapPanel());
        java.lang.reflect.Method m = smooth.getClass().getDeclaredMethod("targetOr", double.class);
        m.setAccessible(true);
        return (double) m.invoke(smooth, MapPanel.zoomLevel);
    }

    @Test
    public void theWheelDuringTheDragChangesTheRadiusAndNotTheZoom() throws Exception {
        startDragOnMiddle();
        double zoom = zoomTarget();
        wheel(screen(n[20].x, n[20].z), -1);
        assertEquals(zoom, zoomTarget(), 0);
        assertEquals(20 * PathDeform.WHEEL_FACTOR, DeformPathButton.session().radius(), 1e-9);
        assertEquals("kept as the setting", 20 * PathDeform.WHEEL_FACTOR, ToolSettings.getDeformRadius(), 1e-3);
    }

    @Test
    public void theWheelWithoutADragZooms() throws Exception {
        double zoom = zoomTarget();
        wheel(screen(n[20].x, n[20].z), -1);
        assertNotEquals(zoom, zoomTarget(), 0);
        assertEquals(20, ToolSettings.getDeformRadius(), 1e-9);
    }

    @Test
    public void aClickWithoutADragRecordsNothing() {
        List<Object> before = state();
        press(screen(n[20].x, n[20].z), MouseEvent.BUTTON1);
        release(screen(n[20].x, n[20].z), MouseEvent.BUTTON1);
        assertEquals(before, state());
        assertFalse(AutoDriveEditor.changeManager.canUndo());
    }

    @Test
    public void shortcutsAndUndoWaitDuringTheDrag() {
        AutoDriveEditor.changeManager.addChangeable(new ChangeManager.Changeable() {
            @Override public void undo() { fail("undo ran during the drag"); }
            @Override public void redo() {}
            @Override public Collection<MapNode> getChangedNodes() { return Collections.singletonList(n[0]); }
        });
        startDragOnMiddle();
        AutoDriveEditor.changeManager.undo();
        boolean[] ran = {false};
        javax.swing.JPanel panel = new javax.swing.JPanel();
        Shortcut select = new Shortcut(
                ShortcutManager.ShortcutID.SELECT_SHORTCUT, "panel_config_tab_keybinds_shortcut_select", java.awt.event.KeyEvent.VK_F12, 0);
        ShortcutManager.registerShortcut(null, select, new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { ran[0] = true; }
        }, panel);
        panel.getActionMap().get(select.getId()).actionPerformed(null);
        assertFalse("a shortcut does nothing during the drag", ran[0]);
        DeformPathButton.cancelDrag();
        panel.getActionMap().get(select.getId()).actionPerformed(null);
        assertTrue(ran[0]);
    }

    @Test
    public void leavingTheToolCancelsTheDrag() {
        List<Object> before = state();
        startDragOnMiddle();
        use("MultiSelectButton");
        assertFalse(DeformPathButton.isDragging());
        assertEquals(before, state());
    }

    @Test
    public void theControlsHaveAnIdleAndADraggingState() {
        ToolControls c = SharedToolbar.byId("DeformPathButton").controls();
        assertEquals(DeformPathButton.STATE_IDLE, c.currentState());
        startDragOnMiddle();
        assertEquals(DeformPathButton.STATE_DRAGGING, c.currentState());
        assertNotNull(c.row("controls_deform_wheel"));
    }
}
