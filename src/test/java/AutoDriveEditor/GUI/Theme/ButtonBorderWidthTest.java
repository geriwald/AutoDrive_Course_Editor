package AutoDriveEditor.GUI.Theme;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.*;

import static org.junit.Assert.*;

/** Buttons use FlatLaf's thin 1 px border; focus stays visible through the focused border colour. */
public class ButtonBorderWidthTest {

    private static LookAndFeel saved;

    @BeforeClass
    public static void setUp() {
        System.setProperty("java.awt.headless", "true");
        saved = UIManager.getLookAndFeel();
        FlatLaf.registerCustomDefaultsSource("themes");
    }

    @AfterClass
    public static void tearDown() throws Exception {
        FlatLaf.unregisterCustomDefaultsSource("themes");
        UIManager.setLookAndFeel(saved);
    }

    private static void assertThinBorders(LookAndFeel laf) throws Exception {
        UIManager.setLookAndFeel(laf);
        // the editor's custom theme file is actually loaded (sanity check against a vacuous pass)
        assertEquals(15, UIManager.getInt("Button.arc"));
        assertEquals(1, UIManager.getInt("Button.borderWidth"));
        // with a thin border, focus still shows through its own border colour
        assertNotNull(UIManager.getColor("Button.focusedBorderColor"));
        assertNotEquals(UIManager.getColor("Button.borderColor"), UIManager.getColor("Button.focusedBorderColor"));
    }

    @Test
    public void lightThemeButtonsHaveAOnePixelBorder() throws Exception {
        assertThinBorders(new FlatLightLaf());
    }

    @Test
    public void darkThemeButtonsHaveAOnePixelBorder() throws Exception {
        assertThinBorders(new FlatDarkLaf());
    }
}
