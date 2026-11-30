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
    public void theKeysSitOnOneLineUnderTheMouse() {
        GestureGlyph three = new GestureGlyph(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_mouse_pan", "L-Shift", "L-Ctrl", "L-Alt"));
        Dimension d = three.getPreferredSize();
        GestureGlyph one = new GestureGlyph(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_mouse_pan", "L-Ctrl"));
        // three keys take no more height than one: they are side by side
        assertEquals(one.getPreferredSize().height, d.height);
        assertTrue(d.height > new GestureGlyph(new GestureRow(GestureRow.Mouse.LEFT_CLICK, "help_mouse_pan")).getPreferredSize().height);
    }

    @Test
    public void miceAreCentredInTheGlyphColumn() {
        java.util.List<GestureRow> rows = MouseControls.rows(false, true);
        javax.swing.JComponent grid = GuidePanel.gestureRows(rows);
        grid.setSize(300, 600);
        for (int i = 0; i < 3; i++) { grid.doLayout(); for (java.awt.Component c : grid.getComponents()) c.doLayout(); }
        int column = 0;
        for (java.awt.Component c : grid.getComponents()) if (c instanceof GestureGlyph) column = Math.max(column, c.getX() + c.getWidth());
        int checked = 0;
        for (java.awt.Component c : grid.getComponents()) {
            if (c instanceof GestureGlyph && ((GestureGlyph) c).isMouseOnly()) {
                int centre = c.getX() + c.getWidth() / 2;
                assertTrue("centre " + centre + " vs column " + column, Math.abs(centre - column / 2) <= 2);
                checked++;
            }
        }
        assertTrue(checked >= 3);
    }
}
