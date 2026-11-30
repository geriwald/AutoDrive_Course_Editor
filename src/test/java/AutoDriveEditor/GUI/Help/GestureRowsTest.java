package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Locale.LocaleManager;
import org.junit.BeforeClass;
import org.junit.Test;

import java.awt.Dimension;

import static org.junit.Assert.*;

/** Every Mouse row keeps its glyph and its text on one line. */
public class GestureRowsTest {

    @BeforeClass
    public static void setUp() {
        System.setProperty("java.awt.headless", "true");
        LocaleManager.setLocale();
    }

    @Test
    public void theWidestMouseComboFitsTheGlyphColumn() {
        GestureGlyph shiftDrag = new GestureGlyph(new GestureRow(GestureRow.Mouse.LEFT_DRAG, "help_mouse_pan", "L-Shift"));
        int width = shiftDrag.getPreferredSize().width;
        assertTrue("L-Shift + drag is " + width + " px", width <= GuidePanel.GLYPH_COLUMN_MAX);
        // and the column stays narrow enough to leave the text room at 300 px
        assertTrue(GuidePanel.GLYPH_COLUMN_MAX <= 100);
    }

    @Test
    public void everyMouseRowFits() {
        for (boolean middle : new boolean[]{false, true}) for (boolean game : new boolean[]{false, true}) {
            for (GestureRow r : MouseControls.rows(middle, game)) {
                int width = new GestureGlyph(r).getPreferredSize().width;
                assertTrue(r + " is " + width + " px", width <= GuidePanel.GLYPH_COLUMN_MAX);
            }
        }
    }

    @Test
    public void everyGameRowFitsWithItsKeysUnderTheMouse() {
        for (GestureRow r : GameControlRows.rows(true)) {
            GestureGlyph glyph = new GestureGlyph(r);
            int width = glyph.getPreferredSize().width;
            assertTrue(r + " is " + width + " px", width <= GuidePanel.GLYPH_COLUMN_MAX);
        }
    }

    @Test
    public void theKeysStackLeftOfTheMouseCentredOnIt() {
        GestureGlyph three = new GestureGlyph(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_mouse_pan", "L-Shift", "L-Ctrl", "L-Alt"));
        GestureGlyph one = new GestureGlyph(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_mouse_pan", "L-Shift"));
        // stacked: three keys are taller than one, and no wider
        assertTrue(three.getPreferredSize().height > one.getPreferredSize().height);
        assertEquals(one.getPreferredSize().width, three.getPreferredSize().width);
        Dimension d = three.getPreferredSize();
        three.setSize(d);
        three.doLayout();
        java.awt.Component keys = three.keys(), mouse = three.mouse();
        assertTrue("keys left of the mouse", keys.getX() + keys.getWidth() <= mouse.getX());
        int keysMid = keys.getY() + keys.getHeight() / 2, mouseMid = mouse.getY() + mouse.getHeight() / 2;
        assertTrue("stack centred on the mouse: " + keysMid + " vs " + mouseMid, Math.abs(keysMid - mouseMid) <= 1);
    }

    @Test
    public void miceLineUpInTheGlyphColumn() {
        java.util.List<GestureRow> rows = new java.util.ArrayList<>(MouseControls.rows(false, true));
        rows.addAll(GameControlRows.rows(true));
        javax.swing.JComponent grid = GuidePanel.gestureRows(rows);
        grid.setSize(300, 2000);
        for (int i = 0; i < 3; i++) { grid.doLayout(); for (java.awt.Component c : grid.getComponents()) c.doLayout(); }
        Integer centre = null;
        int checked = 0, withKeys = 0;
        for (java.awt.Component c : grid.getComponents()) {
            if (!(c instanceof GestureGlyph)) continue;
            GestureGlyph g = (GestureGlyph) c;
            int x = g.getX() + g.mouse().getX() + g.mouse().getWidth() / 2;
            if (centre == null) centre = x;
            assertTrue("mouse centre " + x + " vs " + centre, Math.abs(x - centre) <= 1);
            checked++;
            if (!g.isMouseOnly()) withKeys++;
        }
        assertTrue(checked >= 6 && withKeys >= 2);
    }

    @Test
    public void stackedCapsAreTight() {
        LegendSymbols.KeyCaps normal = new LegendSymbols.KeyCaps(java.util.Collections.singletonList("L-Ctrl"));
        LegendSymbols.KeyCaps compact = new LegendSymbols.KeyCaps(java.util.Collections.singletonList("L-Ctrl")).compact();
        int cap = compact.getPreferredSize().height;
        assertTrue("compact " + cap + " vs normal " + normal.getPreferredSize().height, cap <= normal.getPreferredSize().height - 5);
        GestureGlyph three = new GestureGlyph(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_mouse_pan", "L-Shift", "L-Ctrl", "L-Alt"));
        // three caps one under the other with a 1 px gap, nothing more
        assertEquals(3 * cap + 2, three.keys().getPreferredSize().height);
    }

    @Test
    public void compactCapsHaveThreePixelsAboveAndTwoBelow() {
        LegendSymbols.KeyCaps cap = new LegendSymbols.KeyCaps(java.util.Collections.singletonList("L-Shift")).compact();
        java.awt.Font f = cap.getFont();
        java.awt.FontMetrics fm = cap.getFontMetrics(f);
        int ascender = (int) Math.ceil(f.createGlyphVector(fm.getFontRenderContext(), "ShiftdlC").getVisualBounds().getHeight());
        assertEquals(3 + ascender + 2, cap.getPreferredSize().height);
        assertEquals(13, cap.getPreferredSize().height);
    }
}
