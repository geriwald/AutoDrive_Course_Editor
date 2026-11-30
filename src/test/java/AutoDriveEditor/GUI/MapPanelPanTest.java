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
    public void thePanEndsWithTheButtonThatStartedItEvenIfThePanButtonChangedMeanwhile() {
        SharedToolbar.get();
        boolean savedMiddle = EditorXML.bMiddleMouseMove;
        try {
            EditorXML.bMiddleMouseMove = false;
            MapPanel panel = AutoDriveEditor.getMapPanel();
            panel.mouseButtonPressed(mouse(MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON3));
            assertTrue(MapPanel.isDraggingMap);
            // the middle-button setting changed before the release reached the map
            EditorXML.bMiddleMouseMove = true;
            panel.mouseButtonReleased(mouse(MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON3));
            assertFalse("the map must stop following the mouse", MapPanel.isDraggingMap);
        } finally {
            EditorXML.bMiddleMouseMove = savedMiddle;
        }
    }
}
