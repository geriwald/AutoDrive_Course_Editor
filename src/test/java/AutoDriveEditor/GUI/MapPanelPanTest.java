package AutoDriveEditor.GUI;

import AutoDriveEditor.AutoDriveEditor;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Test;

import java.awt.event.MouseEvent;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MapPanelPanTest {

    @After
    public void tearDown() {
        SharedToolbar.reset();
        AutoDriveEditor.buttonManager.deSelectAll();
        MapPanel.isDraggingMap = false;
    }

    private static MouseEvent mouse(int id, int button) {
        MapPanel panel = AutoDriveEditor.getMapPanel();
        return new MouseEvent(panel, id, 0, 0, 10, 10, 1, false, button);
    }

    @Test
    public void thePanEndsWithTheButtonThatStartedItEvenIfAToolWasPickedMeanwhile() {
        SharedToolbar.get();
        boolean savedMiddle = EditorXML.bMiddleMouseMove;
        try {
            EditorXML.bMiddleMouseMove = false;
            EditorXML.bGameControls = true;
            AutoDriveEditor.buttonManager.deSelectAll();
            MapPanel panel = AutoDriveEditor.getMapPanel();
            // with no tool, the left button pans in game-controls mode
            panel.mouseButtonPressed(mouse(MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1));
            assertTrue(MapPanel.isDraggingMap);
            // left Shift + click opened the Select tool before the release reached the map
            AutoDriveEditor.buttonManager.makeCurrent(SharedToolbar.byId("MultiSelectButton").buttonNode);
            panel.mouseButtonReleased(mouse(MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1));
            assertFalse("the map must stop following the mouse", MapPanel.isDraggingMap);
        } finally {
            EditorXML.bMiddleMouseMove = savedMiddle;
        }
    }
}
