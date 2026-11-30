package AutoDriveEditor.GUI.Help;

import AutoDriveEditor.Locale.LocaleManager;
import org.junit.BeforeClass;
import org.junit.Test;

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
}
