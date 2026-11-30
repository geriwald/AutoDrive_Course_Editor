package AutoDriveEditor.GUI.Config;

import org.junit.Test;

import java.awt.Dimension;
import java.awt.Rectangle;

import static org.junit.Assert.*;

public class ConfigGUISizeTest {
    private final Dimension big = new Dimension(2560, 1440);

    @Test
    public void smallContentGetsMinimum() {
        assertEquals(new Dimension(900, 650), ConfigGUI.computeSize(new Dimension(500, 400), big));
    }

    @Test
    public void largeContentIsKept() {
        assertEquals(new Dimension(1000, 800), ConfigGUI.computeSize(new Dimension(1000, 800), big));
    }

    @Test
    public void clampedToScreen() {
        assertEquals(new Dimension(760, 608), ConfigGUI.computeSize(new Dimension(500, 400), new Dimension(800, 640)));
    }

    @Test
    public void restoreRejectsUnsetOrOffscreen() {
        assertNull(ConfigGUI.restoreBounds(-1, -1, -1, -1, big));
        assertNull(ConfigGUI.restoreBounds(3000, 10, 900, 650, big));
        assertEquals(new Rectangle(10, 20, 900, 650), ConfigGUI.restoreBounds(10, 20, 900, 650, big));
    }
}
