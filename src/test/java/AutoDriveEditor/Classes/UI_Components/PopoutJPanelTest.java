package AutoDriveEditor.Classes.UI_Components;

import AutoDriveEditor.Locale.LocaleManager;
import com.formdev.flatlaf.FlatClientProperties;
import org.junit.BeforeClass;
import org.junit.Test;

import javax.swing.*;
import java.awt.*;

import static org.junit.Assert.*;

/** The dropdowns of the Action Bar open in their own window, above the docked and floating panels. */
public class PopoutJPanelTest {

    @BeforeClass
    public static void setUp() {
        System.setProperty("java.awt.headless", "true");
        LocaleManager.setLocale();
    }

    @Test
    public void dropdownsAskForAHeavyWeightPopup() {
        PopoutJPanel panel = new PopoutJPanel(new FlowLayout(), "", PopoutJPanel.Justification.LEFT, false);
        assertEquals(Boolean.TRUE, panel.getClientProperty(FlatClientProperties.POPUP_FORCE_HEAVY_WEIGHT));
    }

    @Test
    public void theDropdownOpensUnderItsButtonOnScreen() {
        PopoutJPanel panel = new PopoutJPanel(new FlowLayout(), "", PopoutJPanel.Justification.LEFT, false);
        Point p = panel.screenLocationUnder(new Point(500, 40), 30, 60, 120);
        assertEquals(new Point(500, 42 + 30), p);
        PopoutJPanel right = new PopoutJPanel(new FlowLayout(), "", PopoutJPanel.Justification.RIGHT, false);
        assertEquals(new Point(500 + 60 - 120, 72), right.screenLocationUnder(new Point(500, 40), 30, 60, 120));
    }
}
