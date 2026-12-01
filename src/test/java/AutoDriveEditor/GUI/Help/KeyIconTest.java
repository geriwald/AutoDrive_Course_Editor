package AutoDriveEditor.GUI.Help;

import org.junit.Test;

import java.awt.*;
import java.awt.image.BufferedImage;

import static org.junit.Assert.*;

/** Key caps are SVG icons built from one template, the same in every view. */
public class KeyIconTest {

    @Test
    public void sideVariantsKeepTheKeyNameAndTheSide() {
        KeyIcon left = KeyIcon.of("L-Ctrl", 16);
        assertEquals("Ctrl", left.label());
        assertEquals("L", left.side());
        KeyIcon right = KeyIcon.of("R-Shift", 16);
        assertEquals("Shift", right.label());
        assertEquals("R", right.side());
        assertNull(KeyIcon.of("Alt", 16).side());
    }

    @Test
    public void namedKeysUseTheirKeyboardLabel() {
        assertEquals("Esc", KeyIcon.of("Escape", 16).label());
        assertEquals("Del", KeyIcon.of("Delete", 16).label());
        assertTrue("Backspace is an arrow symbol", KeyIcon.of("Backspace", 16).hasSymbol());
        assertTrue("Enter carries its return symbol", KeyIcon.of("Enter", 16).hasSymbol());
        assertFalse(KeyIcon.of("N", 16).hasSymbol());
    }

    @Test
    public void heightIsTheRequestedOneAndWidthFollowsTheLabel() {
        KeyIcon n = KeyIcon.of("N", 14), shift = KeyIcon.of("Shift", 14), big = KeyIcon.of("Shift", 20);
        assertEquals(14, n.getIconHeight());
        assertEquals(20, big.getIconHeight());
        assertTrue(shift.getIconWidth() > n.getIconWidth());
        assertTrue("a letter cap is at least square", n.getIconWidth() >= n.getIconHeight());
        assertTrue(big.getIconWidth() > shift.getIconWidth());
    }

    @Test
    public void theSvgLoadsAndPaints() {
        KeyIcon icon = KeyIcon.of("L-Ctrl", 16);
        assertTrue("the SVG parses", icon.svg().hasFound());
        BufferedImage img = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        icon.paintIcon(null, g, 0, 0);
        g.dispose();
        int opaque = 0;
        for (int x = 0; x < img.getWidth(); x++)
            for (int y = 0; y < img.getHeight(); y++) if ((img.getRGB(x, y) >>> 24) > 0) opaque++;
        assertTrue("the cap is painted", opaque > img.getWidth() * img.getHeight() / 2);
    }

    @Test
    public void labelsAreEscapedForXml() {
        KeyIcon icon = KeyIcon.of("<", 16);
        assertTrue(icon.svg().hasFound());
    }
}
