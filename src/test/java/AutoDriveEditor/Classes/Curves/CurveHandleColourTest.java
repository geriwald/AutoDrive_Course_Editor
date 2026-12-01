package AutoDriveEditor.Classes.Curves;

import AutoDriveEditor.XMLConfig.EditorXML;
import org.junit.Test;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import static org.junit.Assert.*;

/** Colours of curve handles: the line between them, the points, the point under the mouse. */
public class CurveHandleColourTest {

    private static final Color MID_GREY = new Color(128, 128, 128);
    private static final Color ACCENT = new Color(38, 117, 191);

    // colour decisions

    @Test
    public void theHandleLineIsOpaqueWhite() {
        assertEquals(Color.WHITE, CurveHandleDisplay.HANDLE_LINE);
        assertEquals(255, CurveHandleDisplay.HANDLE_LINE.getAlpha());
    }

    @Test
    public void theOutlineIsSixtyPercentBlack() {
        Color o = CurveHandleDisplay.HANDLE_OUTLINE;
        assertEquals(0, o.getRed());
        assertEquals(0, o.getGreen());
        assertEquals(0, o.getBlue());
        assertEquals(153, o.getAlpha());
    }

    @Test
    public void theControlPointDefaultsToWhiteLikeTheLine() {
        assertEquals(Color.WHITE, EditorXML.DEFAULT_COLOUR_NODE_CONTROL);
        assertEquals(CurveHandleDisplay.HANDLE_LINE, EditorXML.DEFAULT_COLOUR_NODE_CONTROL);
    }

    @Test
    public void anIdlePointUsesTheControlPointColourSetting() {
        Color userChoice = new Color(10, 200, 30);
        assertEquals(userChoice, CurveHandleDisplay.pointFill(false, userChoice, ACCENT));
    }

    @Test
    public void aHoveredOrDraggedPointUsesTheAccent() {
        assertEquals(ACCENT, CurveHandleDisplay.pointFill(true, Color.WHITE, ACCENT));
    }

    @Test
    public void withoutALookAndFeelAccentTheAppBlueIsUsed() {
        assertEquals(ACCENT, CurveHandleDisplay.pointFill(true, Color.WHITE, null));
    }

    // which point is active

    @Test
    public void theHoveredPointIsActive() {
        Object a = new Object(), b = new Object();
        assertTrue(CurveHandleDisplay.isActive(a, a, null));
        assertFalse(CurveHandleDisplay.isActive(b, a, null));
    }

    @Test
    public void theDraggedPointStaysActiveWhateverIsUnderTheMouse() {
        Object dragged = new Object(), other = new Object();
        assertTrue(CurveHandleDisplay.isActive(dragged, other, dragged));
        assertFalse(CurveHandleDisplay.isActive(other, other, dragged));
    }

    @Test
    public void nothingIsActiveWithoutHoverOrDrag() {
        assertFalse(CurveHandleDisplay.isActive(new Object(), null, null));
    }

    // rendering

    @Test
    public void theLineIsWhiteWithADarkEdgeOnEachSide() {
        BufferedImage img = canvas(MID_GREY, 60, 21);
        Graphics2D g = img.createGraphics();
        CurveHandleDisplay.drawHandleLine(g, Arrays.asList(new Point2D.Double(5, 10), new Point2D.Double(55, 10)));
        g.dispose();
        assertTrue("line centre is white", brightness(img, 7, 10) > 240);
        assertTrue("edge above is darker than the ground", brightness(img, 7, 9) < 128 - 40);
        assertTrue("edge below is darker than the ground", brightness(img, 7, 11) < 128 - 40);
        assertEquals("ground untouched", 128, brightness(img, 7, 5));
    }

    @Test
    public void anOutlinedIconGetsAOnePixelDarkRing() {
        BufferedImage icon = canvas(new Color(0, 0, 0, 0), 9, 9);
        Graphics2D g = icon.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(2, 2, 5, 5);
        g.dispose();

        BufferedImage out = CurveHandleDisplay.outlined(icon);
        assertEquals(11, out.getWidth());
        assertEquals(11, out.getHeight());
        // the icon moved by one pixel: its square now spans 3..7
        assertEquals(Color.WHITE.getRGB(), out.getRGB(5, 5));
        Color ring = new Color(out.getRGB(2, 5), true);
        assertEquals(153, ring.getAlpha());
        assertEquals(0, ring.getRed());
        assertEquals(0, new Color(out.getRGB(0, 0), true).getAlpha());

        // on a light ground the white square is still bounded by a dark ring
        BufferedImage light = canvas(new Color(235, 235, 235), 11, 11);
        Graphics2D lg = light.createGraphics();
        lg.drawImage(out, 0, 0, null);
        lg.dispose();
        assertTrue(brightness(light, 2, 5) < 120);
    }

    private static BufferedImage canvas(Color ground, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.setColor(ground);
        g.fillRect(0, 0, w, h);
        g.dispose();
        return img;
    }

    private static int brightness(BufferedImage img, int x, int y) {
        Color c = new Color(img.getRGB(x, y));
        return (c.getRed() + c.getGreen() + c.getBlue()) / 3;
    }
}
