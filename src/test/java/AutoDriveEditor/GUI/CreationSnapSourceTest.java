package AutoDriveEditor.GUI;

import AutoDriveEditor.GUI.Buttons.AddNodeBaseButton;
import AutoDriveEditor.GUI.Buttons.BaseButton;
import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;

import static org.junit.Assert.*;

/** The action bar's Snap to the grid toggle alone decides whether a new node snaps to the grid. */
public class CreationSnapSourceTest {

    private boolean saved;

    @Before
    public void setUp() {
        SharedToolbar.get();
        saved = EditorXML.bGridSnapEnabled;
    }

    @After
    public void tearDown() {
        EditorXML.bGridSnapEnabled = saved;
        grid().refreshState();
    }

    private static BaseButton grid() {
        for (BaseButton b : ActionBar.barButtons()) if (b.getButtonID().equals("GridSnapSelectButton")) return b;
        throw new AssertionError("no grid snap button");
    }

    @Test
    public void shiftNoLongerSwapsGridSnapping() {
        assertTrue(AddNodeBaseButton.snapsToGrid(true, true));
        assertFalse(AddNodeBaseButton.snapsToGrid(false, true));
    }

    @Test
    public void everyWayOfSwitchingTheButtonSwitchesTheSetting() {
        AbstractButton b = grid().getButton();
        b.setEnabled(true);
        EditorXML.bGridSnapEnabled = true;
        grid().refreshState();
        assertTrue(b.isSelected());
        b.doClick();
        assertFalse("doClick", EditorXML.bGridSnapEnabled);
        b.setSize(40, 24);
        int x = 8, y = 12;
        b.dispatchEvent(new MouseEvent(b, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
        b.dispatchEvent(new MouseEvent(b, MouseEvent.MOUSE_RELEASED, 0, 0, x, y, 1, false, MouseEvent.BUTTON1));
        assertEquals("mouse click", b.isSelected(), EditorXML.bGridSnapEnabled);
        assertTrue(EditorXML.bGridSnapEnabled);
    }
}
