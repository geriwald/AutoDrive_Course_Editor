package AutoDriveEditor.GUI;

import org.junit.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

import static org.junit.Assert.*;

public class ToolCursorTest {

    private static final Cursor MOVE = Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR);
    private static final Cursor TOOL = Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR);

    // a plain red square, standing in for a tool icon
    private static final Icon SQUARE = new Icon() {
        public void paintIcon(Component c, Graphics g, int x, int y) { g.setColor(Color.RED); g.fillRect(x, y, 20, 20); }
        public int getIconWidth() { return 20; }
        public int getIconHeight() { return 20; }
    };

    @Test
    public void aSpecialCursorWins() {
        assertSame(MOVE, ToolCursor.choose(MOVE, TOOL));
    }

    @Test
    public void theToolCursorShowsWithoutASpecialOne() {
        assertSame(TOOL, ToolCursor.choose(null, TOOL));
    }

    @Test
    public void noToolGivesTheDefaultArrow() {
        assertSame(Cursor.getDefaultCursor(), ToolCursor.choose(null, null));
    }

    @Test
    public void theImageIsAnArrowAtTheTopLeftAndTheIconAtTheBottomRight() {
        BufferedImage img = ToolCursor.compose(SQUARE, null, new Dimension(32, 32));
        assertEquals(32, img.getWidth());
        assertEquals(32, img.getHeight());
        assertTrue("arrow tip", (img.getRGB(1, 3) >>> 24) > 0);
        assertEquals("icon", Color.RED.getRGB(), img.getRGB(26, 26));
        assertEquals("transparent elsewhere", 0, img.getRGB(30, 2) >>> 24);
    }

    @Test
    public void noCursorWhenTheSystemGivesNoUsableSize() {
        assertNull(ToolCursor.compose(SQUARE, null, new Dimension(0, 0)));
    }
}
