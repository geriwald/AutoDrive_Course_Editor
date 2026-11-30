package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.Listeners.MouseListener;
import AutoDriveEditor.Managers.GameControlsManager;
import AutoDriveEditor.Managers.MultiSelectManager;
import AutoDriveEditor.RoadNetwork.MapNode;
import AutoDriveEditor.RoadNetwork.RoadMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

import static org.junit.Assert.*;

/** Through the real mouse listener: left Shift + click on a node during a chain is a selection click that ends it. */
public class ChainShiftClickTest {

    private RoadMap savedMap;
    private MouseListener mouse;
    private MapNode a, b;

    @Before
    public void setUp() {
        SharedToolbar.get();
        if (AutoDriveEditor.gameControlsManager == null) AutoDriveEditor.gameControlsManager = new GameControlsManager();
        savedMap = MapPanel.roadMap;
        MapImage.pdaImage = new BufferedImage(2048, 2048, BufferedImage.TYPE_INT_RGB);
        MapPanel.roadMap = new RoadMap();
        MapPanel.nodeSizeScaledHalf = 4;
        MapPanel.stale = true;
        AutoDriveEditor.changeManager.clear();
        GameControlsManager.setGameControls(true);
        MultiSelectManager.clearMultiSelection();
        a = new MapNode(1, -100, 0, -100, MapNode.NODE_FLAG_REGULAR, false);
        b = new MapNode(2, 100, 0, 100, MapNode.NODE_FLAG_REGULAR, false);
        RoadMap.networkNodesList.add(a);
        RoadMap.networkNodesList.add(b);
        mouse = new MouseListener();
    }

    @After
    public void tearDown() {
        MultiSelectManager.clearMultiSelection();
        SharedToolbar.reset();
        AutoDriveEditor.buttonManager.deSelectAll();
        MapPanel.roadMap = savedMap;
        MapImage.pdaImage = null;
    }

    private void click(MapNode n, int modifiers) {
        Point p = MapPanel.worldPosToScreenPos(n.x, n.z);
        Component c = AutoDriveEditor.getMapPanel();
        mouse.mousePressed(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, modifiers | InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseReleased(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, modifiers, p.x, p.y, 1, false, MouseEvent.BUTTON1));
        mouse.mouseClicked(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, modifiers, p.x, p.y, 1, false, MouseEvent.BUTTON1));
    }

    @Test
    public void leftShiftClickDuringAChainSelectsTheClickedNodeAndEndsTheChain() {
        click(a, InputEvent.CTRL_DOWN_MASK);
        assertTrue("Ctrl + click on a node starts a chain", AutoDriveEditor.gameControlsManager.isChainActive());
        assertTrue(MultiSelectManager.multiSelectList.isEmpty());

        click(b, InputEvent.SHIFT_DOWN_MASK);

        assertFalse(AutoDriveEditor.gameControlsManager.isChainActive());
        assertFalse("the chain's node is not added", MultiSelectManager.multiSelectList.contains(a));
        assertTrue(MultiSelectManager.multiSelectList.contains(b));
    }
}
