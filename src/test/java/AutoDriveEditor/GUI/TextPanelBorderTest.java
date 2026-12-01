package AutoDriveEditor.GUI;

import AutoDriveEditor.Locale.LocaleManager;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.ui.FlatBorder;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;

import static org.junit.Assert.*;

/** The message area at the bottom of the window has a flat edge, not FlatLaf's rounded field border. */
public class TextPanelBorderTest {

    private static LookAndFeel saved;

    @BeforeClass
    public static void setUp() throws Exception {
        System.setProperty("java.awt.headless", "true");
        LocaleManager.setLocale();
        saved = UIManager.getLookAndFeel();
        UIManager.setLookAndFeel(new FlatLightLaf());
    }

    @AfterClass
    public static void tearDown() throws Exception {
        UIManager.setLookAndFeel(saved);
    }

    private static JScrollPane scroll(TextPanel panel) {
        for (Component c : panel.getComponents()) if (c instanceof JScrollPane) return (JScrollPane) c;
        fail("no scroll pane in the text panel");
        return null;
    }

    @Test
    public void theBorderIsNotRounded() {
        Border border = scroll(new TextPanel()).getBorder();
        assertNotNull(border);
        assertFalse(border.getClass().getName(), border instanceof FlatBorder);
    }

    @Test
    public void aThemeChangeKeepsTheFlatBorder() {
        TextPanel panel = new TextPanel();
        SwingUtilities.updateComponentTreeUI(panel);
        assertFalse(scroll(panel).getBorder() instanceof FlatBorder);
    }

    @Test
    public void theTextKeepsASmallInset() {
        JScrollPane s = scroll(new TextPanel());
        Insets in = s.getBorder().getBorderInsets(s);
        assertTrue(in.left >= 2 && in.right >= 2 && in.top >= 1 && in.bottom >= 1);
        assertTrue(in.left <= 8 && in.top <= 6);
    }
}
